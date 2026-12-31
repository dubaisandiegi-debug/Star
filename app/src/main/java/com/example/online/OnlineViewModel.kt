package com.example.online

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class OnlineViewModel(
    private val repository: OnlineRepository,
    val userId: String,
    initialDisplayName: String
) : ViewModel() {

    private val _callsign = MutableStateFlow(
        initialDisplayName.trim().replace(Regex("[^a-zA-Z0-9_\\- ]"), "").ifBlank { "OPERATOR" }.take(18)
    )
    val callsign: StateFlow<String> = _callsign.asStateFlow()

    private val _selectedMode = MutableStateFlow("PVP")
    val selectedMode: StateFlow<String> = _selectedMode.asStateFlow()

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var syncJob: Job? = null
    private var lastLaunchedRoomKey: String? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(_callsign.value)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val roomState: StateFlow<UiState<OnlineRoom?>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId == null) {
                flowOf<UiState<OnlineRoom?>>(UiState.Success(null))
            } else {
                repository.observeRoom(roomId)
                    .map<OnlineRoom?, UiState<OnlineRoom?>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "Failed to observe room"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(null)
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val playersState: StateFlow<UiState<List<RoomPlayer>>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId == null) {
                flowOf<UiState<List<RoomPlayer>>>(UiState.Success(emptyList()))
            } else {
                repository.observeRoomPlayers(roomId)
                    .map<List<RoomPlayer>, UiState<List<RoomPlayer>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(UiState.Error(rootError.message ?: "Failed to observe players"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    fun setCallsign(name: String) {
        _callsign.value = name.take(18)
    }

    fun selectMode(mode: String) {
        val safe = if (mode == "COOP") "COOP" else "PVP"
        _selectedMode.value = safe
        val rid = _activeRoomId.value
        val room = (roomState.value as? UiState.Success)?.data
        if (rid != null && room != null && room.hostUid == userId && room.status == "LOBBY") {
            viewModelScope.launch {
                repository.setRoomMode(rid, safe)
            }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun createRoom() {
        if (_isBusy.value) return
        _isBusy.value = true
        _actionMessage.value = null
        viewModelScope.launch {
            repository.updateCallsign(_callsign.value)
            val res = repository.createRoom(_selectedMode.value, _callsign.value)
            _isBusy.value = false
            res.onSuccess { room ->
                _activeRoomId.value = room.code
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Unable to create room"
            }
        }
    }

    fun joinRoom(code: String) {
        if (_isBusy.value) return
        _isBusy.value = true
        _actionMessage.value = null
        viewModelScope.launch {
            repository.updateCallsign(_callsign.value)
            val res = repository.joinRoom(code, _callsign.value)
            _isBusy.value = false
            res.onSuccess { room ->
                _activeRoomId.value = room.code
                _selectedMode.value = room.mode
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Unable to join room"
            }
        }
    }

    fun startMatch() {
        val rid = _activeRoomId.value ?: return
        _isBusy.value = true
        _actionMessage.value = null
        viewModelScope.launch {
            val res = repository.startMatch(rid, _selectedMode.value)
            _isBusy.value = false
            res.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to start match"
            }
        }
    }

    fun leaveRoom(engine: GameEngine) {
        val rid = _activeRoomId.value
        syncJob?.cancel()
        syncJob = null
        lastLaunchedRoomKey = null
        _activeRoomId.value = null
        engine.leaveOnlineMatch()
        if (rid != null) {
            viewModelScope.launch {
                repository.leaveRoom(rid)
            }
        }
    }

    fun bindToEngine(engine: GameEngine) {
        val room = (roomState.value as? UiState.Success)?.data
        val players = (playersState.value as? UiState.Success)?.data ?: emptyList()

        if (room != null && room.status == "ACTIVE") {
            val key = "${room.code}:${room.mode}"
            if (lastLaunchedRoomKey != key) {
                lastLaunchedRoomKey = key
                val spawnIdx = room.memberUids.indexOf(userId).coerceAtLeast(0)
                engine.startOnlineMatch(room.code, room.mode, spawnIdx)
            }
            engine.updateRemoteOperators(players, userId, room.memberUids)

            engine.onRemoteHit = { targetUid, damage, crit ->
                val target = players.firstOrNull { it.playerUid == targetUid }
                if (target != null && target.alive && target.hp > 0) {
                    val nextHp = (target.hp - damage).coerceIn(0, 100)
                    val stillAlive = nextHp > 0
                    if (!stillAlive) {
                        engine.registerOnlineKill(target.callsign, crit)
                    }
                    viewModelScope.launch {
                        repository.hitRemotePlayer(room.code, targetUid, nextHp, stillAlive)
                    }
                }
            }

            engine.onLocalRespawn = {
                val r = (roomState.value as? UiState.Success)?.data
                if (r != null && r.status == "ACTIVE" && engine.isOnlineMatch) {
                    val members = if (userId in r.memberUids) r.memberUids else (listOf(userId) + r.memberUids).distinct()
                    viewModelScope.launch {
                        repository.syncSelfPlayer(
                            roomId = r.code,
                            memberUids = members,
                            callsign = _callsign.value,
                            x = engine.playerX.toDouble(),
                            y = engine.footY.toDouble(),
                            z = engine.playerZ.toDouble(),
                            yaw = engine.yaw.toDouble(),
                            pitch = engine.pitch.toDouble(),
                            crouch = engine.animator.crouchBlend.toDouble(),
                            leanRoll = 0.0,
                            weapon = engine.currentWeapon.name,
                            hp = 100,
                            alive = true,
                            kills = engine.onlineKills,
                            deaths = engine.onlineDeaths,
                            shotSeq = engine.localShotSeq
                        )
                    }
                }
            }

            if (syncJob == null || syncJob?.isActive != true) {
                startSyncLoop(engine)
            }
        } else {
            if (engine.isOnlineMatch && engine.phase == GamePhase.PLAYING) {
                engine.leaveOnlineMatch()
            }
            syncJob?.cancel()
            syncJob = null
            lastLaunchedRoomKey = null
            engine.onRemoteHit = null
            engine.onLocalRespawn = null
        }
    }

    private fun startSyncLoop(engine: GameEngine) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            while (true) {
                val room = (roomState.value as? UiState.Success)?.data
                if (room != null && room.status == "ACTIVE" && engine.isOnlineMatch) {
                    val players = (playersState.value as? UiState.Success)?.data ?: emptyList()
                    val members = if (userId in room.memberUids) room.memberUids else (listOf(userId) + room.memberUids).distinct()
                    val selfServer = players.firstOrNull { it.playerUid == userId }
                    if (selfServer != null && engine.onlineHpProtectedTimer <= 0f) {
                        engine.syncSelfHealthFromServer(selfServer.hp, selfServer.alive)
                    }
                    repository.syncSelfPlayer(
                        roomId = room.code,
                        memberUids = members,
                        callsign = _callsign.value,
                        x = engine.playerX.toDouble(),
                        y = engine.footY.toDouble(),
                        z = engine.playerZ.toDouble(),
                        yaw = engine.yaw.toDouble(),
                        pitch = engine.pitch.toDouble(),
                        crouch = engine.animator.crouchBlend.toDouble(),
                        leanRoll = 0.0,
                        weapon = engine.currentWeapon.name,
                        hp = engine.playerHp.toInt().coerceIn(0, 100),
                        alive = engine.playerHp > 0f && engine.onlineRespawnTimer <= 0f,
                        kills = engine.onlineKills,
                        deaths = engine.onlineDeaths,
                        shotSeq = engine.localShotSeq
                    )
                }
                delay(75L)
            }
        }
    }

    override fun onCleared() {
        syncJob?.cancel()
        super.onCleared()
    }
}
