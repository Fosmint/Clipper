package com.example.service

import com.example.data.ClipJobState
import com.example.data.ClipRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

object ClipJobCoordinator {
    private val _jobState = MutableStateFlow<ClipJobState>(ClipJobState.Idle)
    val jobState: StateFlow<ClipJobState> = _jobState.asStateFlow()

    private val pendingRequest = AtomicReference<ClipRequest?>(null)
    private val cancelRequested = AtomicBoolean(false)

    private val _clipsRefreshTick = MutableStateFlow(0L)
    val clipsRefreshTick: StateFlow<Long> = _clipsRefreshTick.asStateFlow()

    fun submitRequest(request: ClipRequest) {
        cancelRequested.set(false)
        pendingRequest.set(request)
    }

    fun consumeRequest(): ClipRequest? = pendingRequest.getAndSet(null)

    fun updateState(state: ClipJobState) {
        _jobState.value = state
    }

    fun notifyClipsChanged() {
        _clipsRefreshTick.value = System.currentTimeMillis()
    }

    fun requestCancel() {
        cancelRequested.set(true)
    }

    fun isCancelled(): Boolean = cancelRequested.get()

    fun resetCancel() {
        cancelRequested.set(false)
    }

    fun dismissTerminalState() {
        val current = _jobState.value
        if (current is ClipJobState.Completed || current is ClipJobState.Failed || current is ClipJobState.Cancelled) {
            _jobState.value = ClipJobState.Idle
        }
    }
}
