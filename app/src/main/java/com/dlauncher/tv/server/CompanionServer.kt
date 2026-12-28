package com.dlauncher.tv.server

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.dlauncher.tv.DLauncherApp
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileInputStream
import java.util.Locale

class CompanionServer(
    private val context: Context,
    port: Int
) : NanoHTTPD(port) {

    private val app: DLauncherApp = context.applicationContext as DLauncherApp
    private val json = Json { encodeDefaults = true }

    override fun serve(session: IHTTPSession): Response {
        return try {
            val uri = session.uri ?: "/"
            when {
                session.method == Method.OPTIONS -> corsOk()
                uri == "/" && session.method == Method.GET -> htmlResponse(REMOTE_HTML)
                uri == "/api/status" && session.method == Method.GET -> handleStatus()
                uri == "/api/key" && session.method == Method.POST -> handleKey(session)
                uri == "/api/text" && session.method == Method.POST -> handleText(session)
                uri == "/api/url" && session.method == Method.POST -> handleUrl(session)
                uri == "/api/notice" && session.method == Method.POST -> handleNotice(session)
                uri == "/api/boost" && session.method == Method.POST -> handleBoost()
                uri == "/api/screenshot" && session.method == Method.GET -> handleScreenshot()
                uri == "/api/upload" && session.method == Method.POST -> handleUpload(session)
                else -> jsonResponse(Response.Status.NOT_FOUND, """{"ok":false,"error":"Not found"}""")
            }
        } catch (e: Exception) {
            val msg = (e.message ?: "Server error").replace("\"", "'")
            jsonResponse(Response.Status.INTERNAL_ERROR, """{"ok":false,"error":"$msg"}""")
        }
    }

    private fun parseBodyParams(session: IHTTPSession): Map<String, String> {
        val files = HashMap<String, String>()
        session.parseBody(files)
        val merged = LinkedHashMap<String, String>()
        for ((k, v) in session.parameters) {
            if (v.isNotEmpty()) merged[k] = v[0]
        }
        return merged
    }

    private fun handleStatus(): Response {
        val health = app.systemMonitor.health.value
        val adbState = app.adbManager.state.value.label
        val settings = app.preferencesStore.settings.value
        val payload = buildJsonObject {
            put("ok", true)
            put("adb", adbState)
            put("freeRamPercent", health.freeRamPercent)
            put("freeRamMb", health.freeRamMb)
            put("totalRamMb", health.totalRamMb)
            put("freeStorageGb", String.format(Locale.US, "%.1f", health.freeStorageGb))
            put("localIp", health.localIp)
            put("notice", settings.familyNoticeText)
        }
        return jsonResponse(Response.Status.OK, json.encodeToString(payload))
    }

    private fun handleKey(session: IHTTPSession): Response {
        val params = parseBodyParams(session)
        val code = params["code"]?.toIntOrNull()
            ?: return jsonResponse(Response.Status.BAD_REQUEST, """{"ok":false,"error":"Missing key code"}""")
        val res = runBlocking { app.adbCommands.sendKeyEvent(code) }
        val payload = buildJsonObject {
            put("ok", res.success)
            put("message", if (res.success) "Key $code sent" else res.stderr.ifBlank { "ADB not connected" })
        }
        return jsonResponse(Response.Status.OK, json.encodeToString(payload))
    }

    private fun handleText(session: IHTTPSession): Response {
        val params = parseBodyParams(session)
        val text = params["text"].orEmpty()
        if (text.isEmpty()) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"ok":false,"error":"Empty text"}""")
        }
        val res = runBlocking { app.adbCommands.injectText(text) }
        val payload = buildJsonObject {
            put("ok", res.success)
            put("message", if (res.success) "Text typed on TV" else res.stderr.ifBlank { "ADB not connected" })
        }
        return jsonResponse(Response.Status.OK, json.encodeToString(payload))
    }

    private fun handleUrl(session: IHTTPSession): Response {
        val params = parseBodyParams(session)
        val rawUrl = params["url"]?.trim().orEmpty()
        if (rawUrl.isBlank()) {
            return jsonResponse(Response.Status.BAD_REQUEST, """{"ok":false,"error":"URL is required"}""")
        }
        val url = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) rawUrl else "https://$rawUrl"
        val title = params["title"]?.trim().orEmpty().ifBlank {
            url.removePrefix("https://").removePrefix("http://").substringBefore("/").take(26)
        }
        val target = params["target"]?.lowercase(Locale.US) ?: "widget"
        if (target == "pip") {
            app.companionEventBus.emit(CompanionEvent.OpenPip(url, title))
        } else {
            app.preferencesStore.addWebWidgetUrl(title, url)
            app.companionEventBus.emit(CompanionEvent.AddWidget(url, title))
        }
        val payload = buildJsonObject {
            put("ok", true)
            put("message", if (target == "pip") "Opened in Corner PiP" else "Added Live Browser Widget")
        }
        return jsonResponse(Response.Status.OK, json.encodeToString(payload))
    }

    private fun handleNotice(session: IHTTPSession): Response {
        val params = parseBodyParams(session)
        val message = params["message"]?.trim().orEmpty()
        app.preferencesStore.setFamilyNotice(message)
        app.companionEventBus.emit(CompanionEvent.ShowMessage("Family Notice updated"))
        val payload = buildJsonObject {
            put("ok", true)
            put("message", "Notice updated on TV")
        }
        return jsonResponse(Response.Status.OK, json.encodeToString(payload))
    }

    private fun handleBoost(): Response {
        val apps = app.appRepository.launchableApps.value
        val res = runBlocking { app.adbCommands.boostRamAndCache(apps) }
        app.systemMonitor.refreshNow()
        app.companionEventBus.emit(CompanionEvent.ShowMessage(res.stdout.ifBlank { res.stderr }))
        val payload = buildJsonObject {
            put("ok", res.success)
            put("message", res.stdout.ifBlank { res.stderr })
        }
        return jsonResponse(Response.Status.OK, json.encodeToString(payload))
    }

    private fun handleScreenshot(): Response {
        val shotFile = File(context.cacheDir, "companion_shot.png")
        val ok = runBlocking { app.adbCommands.captureScreenshot(shotFile) }
        if (!ok || !shotFile.exists()) {
            return jsonResponse(
                Response.Status.SERVICE_UNAVAILABLE,
                """{"ok":false,"error":"Screenshot failed. Make sure Local ADB is connected."}"""
            )
        }
        val fis = FileInputStream(shotFile)
        return newFixedLengthResponse(Response.Status.OK, "image/png", fis, shotFile.length()).apply {
            addHeader("Cache-Control", "no-store")
            addHeader("Access-Control-Allow-Origin", "*")
        }
    }

    private fun handleUpload(session: IHTTPSession): Response {
        val files = HashMap<String, String>()
        session.parseBody(files)
        val tempPath = files["file"]
            ?: return jsonResponse(Response.Status.BAD_REQUEST, """{"ok":false,"error":"No file uploaded"}""")
        val origName = session.parameters["file"]?.firstOrNull()?.ifBlank { "upload.bin" } ?: "upload.bin"
        val lower = origName.lowercase(Locale.US)
        val src = File(tempPath)

        return when {
            lower.endsWith(".apk") -> {
                val uploadDir = File(context.cacheDir, "uploads").apply { mkdirs() }
                val dest = File(uploadDir, origName.replace(Regex("[^a-zA-Z0-9._-]"), "_"))
                src.copyTo(dest, overwrite = true)

                val adbRes = runBlocking { app.adbCommands.installApk(dest) }
                val msg = if (adbRes.success) {
                    runBlocking { app.appRepository.refreshApps() }
                    app.companionEventBus.emit(CompanionEvent.AppsUpdated)
                    app.companionEventBus.emit(CompanionEvent.ShowMessage("Installed $origName via ADB"))
                    "Installed $origName via ADB"
                } else {
                    launchSystemInstaller(dest)
                    app.companionEventBus.emit(CompanionEvent.ShowMessage("Opened installer for $origName"))
                    "ADB unavailable — opened Android installer on TV for $origName"
                }
                val payload = buildJsonObject {
                    put("ok", true)
                    put("message", msg)
                }
                jsonResponse(Response.Status.OK, json.encodeToString(payload))
            }

            lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".png") || lower.endsWith(".webp") -> {
                val wallDir = File(context.filesDir, "wallpapers").apply { mkdirs() }
                val safeName = "wp_${System.currentTimeMillis()}_${origName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
                val dest = File(wallDir, safeName)
                src.copyTo(dest, overwrite = true)
                app.preferencesStore.addWallpaper(dest.absolutePath)
                app.companionEventBus.emit(CompanionEvent.WallpaperUpdated)
                app.companionEventBus.emit(CompanionEvent.ShowMessage("Wallpaper updated from phone"))
                val payload = buildJsonObject {
                    put("ok", true)
                    put("message", "Wallpaper applied on TV")
                }
                jsonResponse(Response.Status.OK, json.encodeToString(payload))
            }

            else -> jsonResponse(
                Response.Status.BAD_REQUEST,
                """{"ok":false,"error":"Unsupported file type. Upload .apk, .jpg, .png, or .webp"}"""
            )
        }
    }

    private fun launchSystemInstaller(apkFile: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun corsOk(): Response = newFixedLengthResponse(Response.Status.OK, "text/plain", "").apply {
        addHeader("Access-Control-Allow-Origin", "*")
        addHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        addHeader("Access-Control-Allow-Headers", "Content-Type")
    }

    private fun htmlResponse(html: String): Response =
        newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html)

    private fun jsonResponse(status: Response.Status, body: String): Response =
        newFixedLengthResponse(status, "application/json; charset=utf-8", body).apply {
            addHeader("Access-Control-Allow-Origin", "*")
            addHeader("Cache-Control", "no-store")
        }

    companion object {
        private val REMOTE_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>D Launcher Remote</title>
<style>
  :root {
    --bg: #07090D;
    --card: #141923;
    --border: rgba(255,255,255,0.10);
    --accent: #2E7DFF;
    --text: #FFFFFF;
    --muted: #94A3B8;
    --ok: #22C55E;
    --warn: #F59E0B;
    --bad: #EF4444;
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  body {
    margin: 0; padding: 14px; background: var(--bg); color: var(--text);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    max-width: 520px; margin-inline: auto;
  }
  header {
    display: flex; align-items: center; justify-content: space-between;
    margin-bottom: 14px; padding: 12px 14px; background: var(--card);
    border: 1px solid var(--border); border-radius: 16px;
  }
  .brand { font-weight: 700; font-size: 16px; letter-spacing: .2px; }
  .pill { font-size: 12px; color: var(--muted); display: flex; align-items: center; gap: 6px; }
  .dot { width: 8px; height: 8px; border-radius: 50%; background: var(--bad); }
  .dot.ok { background: var(--ok); }
  .dot.warn { background: var(--warn); }
  .card {
    background: var(--card); border: 1px solid var(--border); border-radius: 16px;
    padding: 14px; margin-bottom: 12px;
  }
  h2 { font-size: 13px; text-transform: uppercase; letter-spacing: .8px; color: var(--muted); margin: 0 0 10px; }
  .dpad {
    display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px;
    max-width: 260px; margin: 0 auto 12px;
  }
  button {
    background: #1C2331; color: var(--text); border: 1px solid var(--border);
    border-radius: 12px; padding: 13px 10px; font-size: 14px; font-weight: 600;
    cursor: pointer; transition: transform .08s, border-color .15s, background .15s;
  }
  button:active { transform: scale(.95); border-color: var(--accent); background: #22304A; }
  button.primary { background: var(--accent); border-color: var(--accent); }
  button.primary:active { background: #1D64DB; }
  .row { display: flex; gap: 8px; margin-top: 8px; }
  .row > * { flex: 1; }
  input[type=text], input[type=url], textarea {
    width: 100%; background: #0C1018; color: var(--text); border: 1px solid var(--border);
    border-radius: 10px; padding: 11px 12px; font-size: 14px; outline: none;
  }
  input:focus, textarea:focus { border-color: var(--accent); }
  .stats { display: flex; justify-content: space-between; font-size: 12px; color: var(--muted); margin-bottom: 10px; }
  #toast {
    position: fixed; left: 50%; bottom: 18px; transform: translateX(-50%);
    background: #1E293B; border: 1px solid var(--accent); color: #fff;
    padding: 10px 16px; border-radius: 99px; font-size: 13px;
    opacity: 0; pointer-events: none; transition: opacity .2s; z-index: 99;
    max-width: 90vw; text-align: center;
  }
  #toast.show { opacity: 1; }
  #shot { width: 100%; border-radius: 10px; border: 1px solid var(--border); margin-top: 10px; display: none; }
</style>
</head>
<body>
  <header>
    <div class="brand">D Launcher Remote</div>
    <div class="pill"><span id="adbDot" class="dot"></span><span id="adbText">Checking...</span></div>
  </header>

  <div class="card">
    <div class="stats">
      <span id="ramText">RAM: --</span>
      <span id="storText">Storage: --</span>
      <span id="ipText">IP: --</span>
    </div>
    <button class="primary" style="width:100%" onclick="boost()">Boost RAM &amp; Trim Cache</button>
  </div>

  <div class="card">
    <h2>Remote D-Pad &amp; Media</h2>
    <div class="dpad">
      <div></div>
      <button onclick="key(19)">&#9650;</button>
      <div></div>
      <button onclick="key(21)">&#9664;</button>
      <button class="primary" onclick="key(23)">OK</button>
      <button onclick="key(22)">&#9654;</button>
      <div></div>
      <button onclick="key(20)">&#9660;</button>
      <div></div>
    </div>
    <div class="row">
      <button onclick="key(4)">Back</button>
      <button onclick="key(3)">Home</button>
      <button onclick="key(82)">Menu</button>
    </div>
    <div class="row">
      <button onclick="key(25)">Vol &minus;</button>
      <button onclick="key(164)">Mute</button>
      <button onclick="key(24)">Vol +</button>
    </div>
    <div class="row">
      <button onclick="key(88)">Prev</button>
      <button onclick="key(85)">Play/Pause</button>
      <button onclick="key(87)">Next</button>
      <button onclick="key(26)">Sleep</button>
    </div>
  </div>

  <div class="card">
    <h2>Type Text on TV</h2>
    <div class="row" style="margin-top:0">
      <input id="typeInput" type="text" placeholder="Type search or password...">
      <button class="primary" style="flex:0 0 88px" onclick="sendText()">Send</button>
    </div>
    <div class="row">
      <button onclick="key(67)">Backspace</button>
      <button onclick="key(66)">Enter</button>
    </div>
  </div>

  <div class="card">
    <h2>Push URL to TV</h2>
    <input id="urlTitle" type="text" placeholder="Optional title (e.g. Live Match)" style="margin-bottom:8px">
    <input id="urlInput" type="url" placeholder="https://...">
    <div class="row">
      <button class="primary" onclick="pushUrl('widget')">Add Live Widget</button>
      <button onclick="pushUrl('pip')">Open Corner PiP</button>
    </div>
  </div>

  <div class="card">
    <h2>Family Notice Board</h2>
    <textarea id="noticeInput" rows="2" placeholder="Dinner at 8 PM..."></textarea>
    <div class="row">
      <button class="primary" onclick="sendNotice()">Update Notice</button>
    </div>
  </div>

  <div class="card">
    <h2>Upload APK or Wallpaper</h2>
    <input id="fileInput" type="file" accept=".apk,image/*" style="margin-bottom:8px;width:100%;color:#94A3B8">
    <button class="primary" style="width:100%" onclick="uploadFile()">Upload to TV</button>
  </div>

  <div class="card">
    <h2>Live TV Screenshot</h2>
    <button style="width:100%" onclick="takeShot()">Capture TV Screen</button>
    <img id="shot" alt="TV Screenshot">
  </div>

  <div id="toast"></div>

<script>
  const toastEl = document.getElementById('toast');
  let toastTimer;
  function toast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove('show'), 2600);
  }
  async function postForm(url, data) {
    const body = new URLSearchParams(data);
    const res = await fetch(url, { method: 'POST', body });
    return res.json();
  }
  async function refreshStatus() {
    try {
      const r = await fetch('/api/status');
      const d = await r.json();
      const dot = document.getElementById('adbDot');
      dot.className = 'dot ' + (d.adb === 'Connected' ? 'ok' : d.adb === 'Unauthorized' ? 'warn' : '');
      document.getElementById('adbText').textContent = 'ADB: ' + d.adb;
      document.getElementById('ramText').textContent = 'RAM: ' + d.freeRamPercent + '% free';
      document.getElementById('storText').textContent = 'Free: ' + d.freeStorageGb + ' GB';
      document.getElementById('ipText').textContent = d.localIp;
      const ni = document.getElementById('noticeInput');
      if (document.activeElement !== ni && d.notice && !ni.value) ni.value = d.notice;
    } catch (_) {}
  }
  async function key(code) {
    try { const d = await postForm('/api/key', { code }); if (!d.ok) toast(d.message); }
    catch (_) { toast('TV unreachable'); }
  }
  async function sendText() {
    const el = document.getElementById('typeInput');
    if (!el.value) return;
    const d = await postForm('/api/text', { text: el.value });
    toast(d.message || (d.ok ? 'Sent' : 'Failed'));
    if (d.ok) el.value = '';
  }
  async function pushUrl(target) {
    const url = document.getElementById('urlInput').value.trim();
    const title = document.getElementById('urlTitle').value.trim();
    if (!url) return toast('Enter a URL first');
    const d = await postForm('/api/url', { url, title, target });
    toast(d.message || 'Done');
  }
  async function sendNotice() {
    const message = document.getElementById('noticeInput').value;
    const d = await postForm('/api/notice', { message });
    toast(d.message || 'Updated');
  }
  async function boost() {
    toast('Boosting TV...');
    const d = await postForm('/api/boost', {});
    toast(d.message || 'Boost complete');
    refreshStatus();
  }
  async function uploadFile() {
    const f = document.getElementById('fileInput').files[0];
    if (!f) return toast('Choose an APK or image first');
    toast('Uploading ' + f.name + '...');
    const fd = new FormData();
    fd.append('file', f);
    const res = await fetch('/api/upload', { method: 'POST', body: fd });
    const d = await res.json();
    toast(d.message || d.error || 'Upload finished');
  }
  function takeShot() {
    const img = document.getElementById('shot');
    img.style.display = 'block';
    img.src = '/api/screenshot?t=' + Date.now();
  }
  refreshStatus();
  setInterval(refreshStatus, 5000);
</script>
</body>
</html>
        """.trimIndent()
    }
}
