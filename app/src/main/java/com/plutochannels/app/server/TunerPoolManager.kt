package com.plutochannels.app.server

import com.plutochannels.app.data.AuthMode
import com.plutochannels.app.data.AuthSession
import com.plutochannels.app.data.PlutoChannel
import com.plutochannels.app.data.TunerSlot
import com.plutochannels.app.data.TunerState
import com.plutochannels.app.engine.PlutoApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Manages 1..12 independent Pluto TV authenticated sessions.
 * Enables Smart Single-Source proxying (1 source in Channels DVR) AND
 * legacy multi-tuner playlist export (12 separate sources).
 */
class TunerPoolManager(
    private val apiClient: PlutoApiClient,
    private val onLog: (level: String, message: String) -> Unit = { _, _ -> }
) {
    private val mutex = Mutex()
    private val sessions = LinkedHashMap<Int, AuthSession>()

    private val _slots = MutableStateFlow<List<TunerSlot>>(emptyList())
    val slots: StateFlow<List<TunerSlot>> = _slots.asStateFlow()

    @Volatile
    private var configuredCount: Int = 12

    suspend fun initializePool(
        tunerCount: Int,
        authMode: AuthMode,
        username: String,
        password: String,
        forceRefresh: Boolean = false
    ) = mutex.withLock {
        configuredCount = tunerCount.coerceIn(1, 12)
        val newSlots = mutableListOf<TunerSlot>()

        for (index in 1..configuredCount) {
            val tunerName = "tuner-$index"
            val existing = sessions[index]
            if (!forceRefresh && existing != null && !existing.isExpired()) {
                newSlots.add(toSlot(index, existing, _slots.value.find { it.index == index }))
                continue
            }

            updateSingleSlot(index, TunerState.REFRESHING)

            val session = when (authMode) {
                AuthMode.DEMO_PREVIEW -> createDemoSession(tunerName)
                AuthMode.CREDENTIALS -> {
                    if (username.isBlank() || password.isBlank()) {
                        onLog("WARN", "$tunerName: missing credentials, using anonymous boot")
                        runCatching { apiClient.authenticate(tunerName) }.getOrElse { err ->
                            onLog("WARN", "$tunerName auth fallback: ${err.message}")
                            createDemoSession(tunerName)
                        }
                    } else {
                        runCatching {
                            apiClient.authenticate(tunerName, username, password)
                        }.getOrElse { err ->
                            onLog("ERROR", "$tunerName credential auth failed: ${err.message}")
                            recordSlotError(index, err.message ?: "Auth failed")
                            null
                        }
                    }
                }
                AuthMode.ANONYMOUS -> {
                    runCatching {
                        apiClient.authenticate(tunerName)
                    }.getOrElse { err ->
                        onLog("WARN", "$tunerName anonymous auth failed: ${err.message}")
                        recordSlotError(index, err.message ?: "Auth unavailable")
                        null
                    }
                }
            }

            if (session != null) {
                sessions[index] = session
                newSlots.add(
                    TunerSlot(
                        index = index,
                        tunerName = tunerName,
                        state = TunerState.READY,
                        deviceId = session.deviceId,
                        expiresAtMs = session.expiresAtMs,
                        requestCount = _slots.value.find { it.index == index }?.requestCount ?: 0
                    )
                )
            } else {
                val prev = _slots.value.find { it.index == index }
                newSlots.add(
                    prev ?: TunerSlot(
                        index = index,
                        tunerName = tunerName,
                        state = TunerState.ERROR,
                        lastError = "Authentication failed"
                    )
                )
            }
        }

        // Remove surplus sessions if user lowered tunerCount
        sessions.keys.filter { it > configuredCount }.toList().forEach { sessions.remove(it) }
        _slots.value = newSlots.sortedBy { it.index }
        onLog("INFO", "Tuner pool ready: ${sessions.size}/$configuredCount sessions active")
    }

    /**
     * Reclaims leases idle longer than [LEASE_IDLE_MS] and allocates a tuner for [channel].
     * Prefers a tuner already serving the same channel to avoid thrashing sessions.
     */
    suspend fun acquireSessionForChannel(
        channel: PlutoChannel,
        authMode: AuthMode,
        username: String,
        password: String
    ): Pair<Int, AuthSession> = mutex.withLock {
        val now = System.currentTimeMillis()
        val currentSlots = _slots.value.toMutableList()

        // 1. Reclaim expired leases
        for (i in currentSlots.indices) {
            val slot = currentSlots[i]
            if (slot.state == TunerState.ACTIVE && now - slot.leaseUpdatedAtMs > LEASE_IDLE_MS) {
                currentSlots[i] = slot.copy(
                    state = if (sessions[slot.index] != null) TunerState.READY else TunerState.IDLE,
                    activeChannelId = null,
                    activeChannelName = null
                )
            }
        }

        // 2. Reuse existing lease for same channel if available
        val existingIdx = currentSlots.indexOfFirst {
            it.activeChannelId == channel.id && sessions[it.index]?.isExpired() == false
        }
        val chosenSlot = when {
            existingIdx >= 0 -> currentSlots[existingIdx]
            else -> {
                // Pick READY tuner with fewest requests / oldest lease
                currentSlots
                    .filter { it.state == TunerState.READY && sessions[it.index] != null }
                    .minByOrNull { it.leaseUpdatedAtMs }
                    ?: currentSlots
                        .filter { sessions[it.index] != null }
                        .minByOrNull { it.leaseUpdatedAtMs }
                    ?: currentSlots.firstOrNull()
                    ?: TunerSlot(index = 1)
            }
        }

        var session = sessions[chosenSlot.index]
        if (session == null || session.isExpired()) {
            session = when (authMode) {
                AuthMode.DEMO_PREVIEW -> createDemoSession(chosenSlot.tunerName)
                AuthMode.CREDENTIALS -> {
                    runCatching {
                        apiClient.authenticate(chosenSlot.tunerName, username, password)
                    }.getOrElse { createDemoSession(chosenSlot.tunerName) }
                }
                AuthMode.ANONYMOUS -> {
                    runCatching {
                        apiClient.authenticate(chosenSlot.tunerName)
                    }.getOrElse { createDemoSession(chosenSlot.tunerName) }
                }
            }
            sessions[chosenSlot.index] = session
        }

        val slotListPos = currentSlots.indexOfFirst { it.index == chosenSlot.index }
        val updated = chosenSlot.copy(
            state = TunerState.ACTIVE,
            deviceId = session.deviceId,
            activeChannelId = channel.id,
            activeChannelName = channel.name,
            leaseUpdatedAtMs = now,
            expiresAtMs = session.expiresAtMs,
            requestCount = chosenSlot.requestCount + 1,
            lastError = null
        )
        if (slotListPos >= 0) {
            currentSlots[slotListPos] = updated
        } else {
            currentSlots.add(updated)
        }
        _slots.value = currentSlots.sortedBy { it.index }
        onLog("INFO", "${updated.tunerName} -> ${channel.name} (#${channel.number})")
        updated.index to session
    }

    suspend fun getSessionForTuner(index: Int): AuthSession? = mutex.withLock {
        sessions[index] ?: sessions.values.firstOrNull()
    }

    suspend fun releaseAllLeases() = mutex.withLock {
        _slots.value = _slots.value.map { slot ->
            if (slot.state == TunerState.ACTIVE) {
                slot.copy(
                    state = if (sessions[slot.index] != null) TunerState.READY else TunerState.IDLE,
                    activeChannelId = null,
                    activeChannelName = null
                )
            } else {
                slot
            }
        }
    }

    fun getActiveStreamCount(): Int {
        val now = System.currentTimeMillis()
        return _slots.value.count {
            it.state == TunerState.ACTIVE && now - it.leaseUpdatedAtMs <= LEASE_IDLE_MS
        }
    }

    fun createDemoSession(tunerName: String): AuthSession {
        return AuthSession(
            tunerId = tunerName,
            deviceId = UUID.randomUUID().toString(),
            sessionToken = "preview-jwt-${tunerName}",
            stitcherParams = "deviceType=web&deviceMake=chrome&deviceModel=web",
            isAnonymous = true
        )
    }

    private fun updateSingleSlot(index: Int, state: TunerState) {
        val list = _slots.value.toMutableList()
        val pos = list.indexOfFirst { it.index == index }
        if (pos >= 0) {
            list[pos] = list[pos].copy(state = state)
        } else {
            list.add(TunerSlot(index = index, state = state))
        }
        _slots.value = list.sortedBy { it.index }
    }

    private fun recordSlotError(index: Int, message: String) {
        val list = _slots.value.toMutableList()
        val pos = list.indexOfFirst { it.index == index }
        val updated = (if (pos >= 0) list[pos] else TunerSlot(index = index)).copy(
            state = TunerState.ERROR,
            lastError = message
        )
        if (pos >= 0) list[pos] = updated else list.add(updated)
        _slots.value = list.sortedBy { it.index }
    }

    private fun toSlot(index: Int, session: AuthSession, previous: TunerSlot?): TunerSlot {
        return TunerSlot(
            index = index,
            tunerName = "tuner-$index",
            state = if (previous?.state == TunerState.ACTIVE) TunerState.ACTIVE else TunerState.READY,
            deviceId = session.deviceId,
            activeChannelId = previous?.activeChannelId,
            activeChannelName = previous?.activeChannelName,
            leaseUpdatedAtMs = previous?.leaseUpdatedAtMs ?: 0L,
            expiresAtMs = session.expiresAtMs,
            requestCount = previous?.requestCount ?: 0
        )
    }

    companion object {
        const val LEASE_IDLE_MS = 2L * 60L * 1000L
    }
}
