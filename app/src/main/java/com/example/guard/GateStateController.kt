package com.example.guard

import android.content.Context
import com.example.core.sync.GateState
import com.example.core.sync.RemoteGateTransport
import com.example.core.telemetry.HwIdentityNode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class GateStateController(context: Context) {
    private val appContext = context.applicationContext
    private val verifyMutex = Mutex()

    private val initialHwid = HwIdentityNode.getPermanentHwid(appContext)
    private val _gateState = MutableStateFlow<GateState>(GateState.Checking(initialHwid))
    val gateState: StateFlow<GateState> = _gateState.asStateFlow()

    val deviceHwid: String
        get() = HwIdentityNode.getPermanentHwid(appContext)

    suspend fun verifyNow(showCheckingState: Boolean): GateState = verifyMutex.withLock {
        val hwid = deviceHwid
        if (showCheckingState || _gateState.value !is GateState.Approved) {
            _gateState.value = GateState.Checking(hwid)
        }
        val resolved = RemoteGateTransport.verifyLive(appContext)
        _gateState.value = resolved
        resolved
    }

    fun isCurrentlyApproved(): Boolean = _gateState.value is GateState.Approved
}
