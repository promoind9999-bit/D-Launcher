package com.dlauncher.tv.server

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class CompanionEvent {
    data class OpenPip(val url: String, val title: String) : CompanionEvent()
    data class AddWidget(val url: String, val title: String) : CompanionEvent()
    data class ShowMessage(val message: String) : CompanionEvent()
    data object WallpaperUpdated : CompanionEvent()
    data object AppsUpdated : CompanionEvent()
}

class CompanionEventBus {
    private val _events = MutableSharedFlow<CompanionEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<CompanionEvent> = _events.asSharedFlow()

    fun emit(event: CompanionEvent) {
        _events.tryEmit(event)
    }
}
