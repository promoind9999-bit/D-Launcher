package com.dlauncher.tv.adb

import android.content.Context
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AdbState(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting"),
    CONNECTED("Connected"),
    UNAUTHORIZED("Unauthorized")
}

data class ShellResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val success: Boolean = exitCode == 0
) {
    val combined: String
        get() = buildString {
            if (stdout.isNotBlank()) append(stdout.trimEnd())
            if (stderr.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(stderr.trimEnd())
            }
        }
}

class AdbManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val keyDir = File(context.filesDir, "adb").apply { mkdirs() }
    private val privateKeyFile = File(keyDir, "adbkey")
    private val publicKeyFile = File(keyDir, "adbkey.pub")

    private val mutex = Mutex()
    private var dadb: Dadb? = null
    private var reconnectJob: Job? = null

    @Volatile
    private var targetHost: String = "127.0.0.1"

    @Volatile
    private var targetPort: Int = 5555

    private val _state = MutableStateFlow(AdbState.DISCONNECTED)
    val state: StateFlow<AdbState> = _state.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    private fun log(message: String) {
        val line = "[${timeFmt.format(Date())}] $message"
        val current = _logs.value
        _logs.value = if (current.size >= 120) current.drop(current.size - 119) + line else current + line
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    private fun getOrCreateKeyPair(): AdbKeyPair {
        if (!privateKeyFile.exists() || !publicKeyFile.exists()) {
            log("Generating RSA ADB keypair...")
            AdbKeyPair.generate(privateKeyFile, publicKeyFile)
            log("RSA keypair saved to internal storage.")
        }
        return AdbKeyPair.read(privateKeyFile, publicKeyFile)
    }

    fun configureEndpoint(host: String, port: Int) {
        targetHost = host.ifBlank { "127.0.0.1" }
        targetPort = port.coerceIn(1, 65535)
    }

    fun startAutoReconnect() {
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch(Dispatchers.IO) {
            var backoffMs = 2000L
            while (isActive) {
                if (_state.value == AdbState.DISCONNECTED) {
                    val ok = connect()
                    backoffMs = if (ok) {
                        5000L
                    } else {
                        (backoffMs * 1.5).toLong().coerceAtMost(30_000L)
                    }
                } else if (_state.value == AdbState.CONNECTED) {
                    // Lightweight health probe every 12 seconds
                    delay(12_000L)
                    val ping = probeConnection()
                    if (!ping) {
                        log("ADB heartbeat lost — scheduling reconnect.")
                        disconnectInternal(AdbState.DISCONNECTED)
                        backoffMs = 2000L
                    }
                    continue
                } else {
                    backoffMs = 10_000L
                }
                delay(backoffMs)
            }
        }
    }

    suspend fun connect(host: String = targetHost, port: Int = targetPort): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                targetHost = host
                targetPort = port
                try {
                    dadb?.close()
                } catch (_: Exception) {
                }
                dadb = null

                _state.value = AdbState.CONNECTING
                _lastError.value = null
                log("Connecting to $host:$port...")

                return@withLock try {
                    val keyPair = getOrCreateKeyPair()
                    val client = Dadb.create(host, port, keyPair)
                    // Run a fast command to force handshake & detect authorization dialog
                    val probe = client.shell("echo DLAUNCHER_OK")
                    if (probe.exitCode == 0 && probe.output.contains("DLAUNCHER_OK")) {
                        dadb = client
                        _state.value = AdbState.CONNECTED
                        _lastError.value = null
                        log("Connected to $host:$port")
                        true
                    } else {
                        client.close()
                        _state.value = AdbState.DISCONNECTED
                        _lastError.value = "Handshake returned unexpected response"
                        log("Handshake failed: ${probe.allOutput}")
                        false
                    }
                } catch (e: Exception) {
                    val msg = e.message.orEmpty()
                    val isAuth = msg.contains("auth", ignoreCase = true) ||
                        msg.contains("unauthorized", ignoreCase = true) ||
                        msg.contains("rejected", ignoreCase = true) ||
                        msg.contains("signature", ignoreCase = true)
                    _state.value = if (isAuth) AdbState.UNAUTHORIZED else AdbState.DISCONNECTED
                    _lastError.value = if (isAuth) {
                        "Accept the USB/ADB debugging authorization prompt on your TV screen."
                    } else {
                        msg.ifBlank { "Unable to reach $host:$port. Enable adb tcpip 5555." }
                    }
                    log("Connect error: ${_lastError.value}")
                    false
                }
            }
        }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        mutex.withLock {
            disconnectInternal(AdbState.DISCONNECTED)
            log("Disconnected manually.")
        }
    }

    private fun disconnectInternal(nextState: AdbState) {
        try {
            dadb?.close()
        } catch (_: Exception) {
        }
        dadb = null
        _state.value = nextState
    }

    private suspend fun probeConnection(): Boolean = withContext(Dispatchers.IO) {
        val client = dadb ?: return@withContext false
        return@withContext try {
            val res = client.shell("id")
            res.exitCode == 0
        } catch (_: Exception) {
            false
        }
    }

    suspend fun shell(command: String): ShellResult = withContext(Dispatchers.IO) {
        if (dadb == null && _state.value != AdbState.CONNECTED) {
            val connected = connect()
            if (!connected) {
                return@withContext ShellResult(
                    stdout = "",
                    stderr = _lastError.value ?: "ADB is not connected",
                    exitCode = -1,
                    success = false
                )
            }
        }

        val client = dadb ?: return@withContext ShellResult("", "ADB not connected", -1, false)
        return@withContext try {
            log("$ $command")
            val response = client.shell(command)
            val result = ShellResult(
                stdout = response.output,
                stderr = response.errorOutput,
                exitCode = response.exitCode,
                success = response.exitCode == 0
            )
            if (result.combined.isNotBlank()) {
                val preview = result.combined.take(260)
                log(preview)
            } else {
                log("exit=${result.exitCode}")
            }
            result
        } catch (e: IOException) {
            log("Shell IO error: ${e.message}")
            mutex.withLock {
                disconnectInternal(AdbState.DISCONNECTED)
            }
            _lastError.value = e.message ?: "ADB connection dropped"
            ShellResult("", _lastError.value ?: "IO error", -1, false)
        } catch (e: Exception) {
            log("Shell error: ${e.message}")
            ShellResult("", e.message ?: "Unknown ADB error", -1, false)
        }
    }

    suspend fun pullFile(remotePath: String, localFile: File): Boolean = withContext(Dispatchers.IO) {
        val client = dadb ?: if (connect()) dadb else null
        client ?: return@withContext false
        return@withContext try {
            localFile.parentFile?.mkdirs()
            client.pull(localFile, remotePath)
            localFile.exists() && localFile.length() > 0
        } catch (e: Exception) {
            log("Pull error ($remotePath): ${e.message}")
            false
        }
    }

    suspend fun pushFile(localFile: File, remotePath: String, mode: Int = 0b110100100): Boolean =
        withContext(Dispatchers.IO) {
            val client = dadb ?: if (connect()) dadb else null
            client ?: return@withContext false
            return@withContext try {
                client.push(localFile, remotePath, mode, System.currentTimeMillis())
                true
            } catch (e: Exception) {
                log("Push error ($remotePath): ${e.message}")
                false
            }
        }

    suspend fun installApk(apkFile: File): ShellResult = withContext(Dispatchers.IO) {
        if (!apkFile.exists()) {
            return@withContext ShellResult("", "APK file not found: ${apkFile.name}", -1, false)
        }
        val client = dadb ?: if (connect()) dadb else null
        if (client == null) {
            return@withContext ShellResult("", _lastError.value ?: "ADB not connected", -1, false)
        }
        return@withContext try {
            log("Installing APK via ADB: ${apkFile.name} (${apkFile.length() / 1024} KB)")
            client.install(apkFile, "-r", "-d")
            log("Installed ${apkFile.name} successfully.")
            ShellResult("Installed ${apkFile.name}", "", 0, true)
        } catch (e: Exception) {
            log("Direct install fallback for ${apkFile.name}: ${e.message}")
            val remote = "/data/local/tmp/dlauncher_sideload.apk"
            val pushed = pushFile(apkFile, remote)
            if (!pushed) {
                return@withContext ShellResult("", "Failed to push APK: ${e.message}", -1, false)
            }
            val res = shell("pm install -r -d \"$remote\"; rm -f \"$remote\"")
            res
        }
    }
}
