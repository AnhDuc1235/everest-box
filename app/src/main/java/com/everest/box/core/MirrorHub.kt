package com.everest.box.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface MirrorStatus {
    data object Idle : MirrorStatus
    data object Starting : MirrorStatus
    data class Live(val startedAt: Long) : MirrorStatus
}

/** Single source of truth shared by the phone UI, the capture service and the car screen. */
object MirrorHub {
    private val _status = MutableStateFlow<MirrorStatus>(MirrorStatus.Idle)
    val status: StateFlow<MirrorStatus> = _status.asStateFlow()

    /** True while Android Auto has given us a surface to draw on. */
    private val _carDisplay = MutableStateFlow(false)
    val carDisplay: StateFlow<Boolean> = _carDisplay.asStateFlow()

    internal fun setStatus(status: MirrorStatus) { _status.value = status }
    internal fun setCarDisplay(active: Boolean) { _carDisplay.value = active }
}
