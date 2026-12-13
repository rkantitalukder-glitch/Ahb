package com.example.guard

import android.content.Context
import com.example.core.crypto.RuntimeLeaseVault
import com.example.core.sync.GateState
import com.example.core.sync.RemoteGateTransport
import com.example.core.telemetry.HwIdentityNode
import com.example.core.telemetry.NodePathC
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
        val verified = if (resolved is GateState.Approved && !RuntimeLeaseVault.verifyLease(appContext)) {
            GateState.Locked(
                hwid = hwid,
                reason = "Session verification failed.",
                telegramChannelUrl = NodePathC.resolveTelegramChannelUrl(),
                isTamper = true
            )
        } else {
            resolved
        }
        _gateState.value = verified
        verified
    }

    fun isCurrentlyApproved(): Boolean {
        return _gateState.value is GateState.Approved && RuntimeLeaseVault.verifyLease(appContext)
    }
}
