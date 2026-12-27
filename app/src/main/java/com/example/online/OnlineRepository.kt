package com.example.online

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OnlineRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun cleanCallsign(raw: String): String {
        val trimmed = raw.trim().replace(Regex("[^a-zA-Z0-9_\\- ]"), "").take(18)
        return trimmed.ifBlank { "OPERATOR" }
    }

    private fun cleanRoomCode(raw: String): String {
        val cleaned = raw.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(8)
        return cleaned
    }

    suspend fun ensureUserProfile(defaultCallsign: String): Result<UserProfile> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val callsign = cleanCallsign(defaultCallsign)
            val payload = mapOf(
                "userId" to uid,
                "callsign" to callsign,
                "bestScore" to 0,
                "totalKills" to 0,
                "onlineWins" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(UserProfile(id = uid, userId = uid, callsign = callsign))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCallsign(newCallsign: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val clean = cleanCallsign(newCallsign)
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "callsign" to clean,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createRoom(mode: String, callsign: String): Result<OnlineRoom> {
        val safeMode = if (mode == "COOP") "COOP" else "PVP"
        val cleanName = cleanCallsign(callsign)
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val code = buildString {
            repeat(5) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
        var docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            docPath = roomRef.path
            val roomPayload = mapOf(
                "hostUid" to uid,
                "code" to code,
                "mode" to safeMode,
                "status" to "LOBBY",
                "memberUids" to listOf(uid),
                "maxPlayers" to 6,
                "wave" to 1,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            roomRef.set(roomPayload).await()

            val playerRef = roomRef.collection("players").document(uid)
            docPath = playerRef.path
            val playerPayload = buildSelfPlayerCreatePayload(
                roomId = code,
                uid = uid,
                memberUids = listOf(uid),
                callsign = cleanName
            )
            playerRef.set(playerPayload).await()

            Result.success(
                OnlineRoom(
                    id = code,
                    hostUid = uid,
                    code = code,
                    mode = safeMode,
                    status = "LOBBY",
                    memberUids = listOf(uid),
                    maxPlayers = 6,
                    wave = 1
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, callsign: String): Result<OnlineRoom> {
        val code = cleanRoomCode(rawCode)
        if (code.length < 3) {
            return Result.failure(IllegalArgumentException("Enter a valid 5-character room code."))
        }
        val cleanName = cleanCallsign(callsign)
        var docPath = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            docPath = roomRef.path
            val roomSnap = roomRef.get().await()
            if (!roomSnap.exists()) {
                return Result.failure(IllegalStateException("Room $code not found."))
            }
            val room = roomSnap.toObject(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid room data."))
            if (room.status == "FINISHED") {
                return Result.failure(IllegalStateException("Match already finished."))
            }
            val updatedMembers = if (uid in room.memberUids) {
                room.memberUids
            } else {
                if (room.memberUids.size >= room.maxPlayers) {
                    return Result.failure(IllegalStateException("Room $code is full (6/6)."))
                }
                room.memberUids + uid
            }
            if (updatedMembers != room.memberUids) {
                roomRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val playerRef = roomRef.collection("players").document(uid)
            docPath = playerRef.path
            val playerSnap = playerRef.get().await()
            if (playerSnap.exists()) {
                playerRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "callsign" to cleanName,
                        "hp" to 100,
                        "alive" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val playerPayload = buildSelfPlayerCreatePayload(
                    roomId = code,
                    uid = uid,
                    memberUids = updatedMembers,
                    callsign = cleanName
                )
                playerRef.set(playerPayload).await()
            }
            Result.success(room.copy(id = code, memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeRoom(roomId: String): Flow<OnlineRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomPlayers(roomId: String): Flow<List<RoomPlayer>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId/players"
        emitAll(
            db.collection("rooms").document(roomId).collection("players")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RoomPlayer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun startMatch(roomId: String, mode: String): Result<Unit> {
        var docPath = "rooms/$roomId"
        return try {
            requireUserId()
            val safeMode = if (mode == "COOP") "COOP" else "PVP"
            val roomRef = db.collection("rooms").document(roomId)
            docPath = roomRef.path
            roomRef.update(
                mapOf(
                    "mode" to safeMode,
                    "status" to "ACTIVE",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setRoomMode(roomId: String, mode: String): Result<Unit> {
        var docPath = "rooms/$roomId"
        return try {
            requireUserId()
            val safeMode = if (mode == "COOP") "COOP" else "PVP"
            val roomRef = db.collection("rooms").document(roomId)
            docPath = roomRef.path
            roomRef.update(
                mapOf(
                    "mode" to safeMode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSelfPlayer(
        roomId: String,
        memberUids: List<String>,
        callsign: String,
        x: Double,
        y: Double,
        z: Double,
        yaw: Double,
        pitch: Double,
        crouch: Double,
        leanRoll: Double,
        weapon: String,
        hp: Int,
        alive: Boolean,
        kills: Int,
        deaths: Int,
        shotSeq: Int
    ): Result<Unit> {
        var docPath = "rooms/$roomId/players/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeMembers = if (uid in memberUids) memberUids.take(6) else (listOf(uid) + memberUids).distinct().take(6)
            val safeWeapon = when (weapon) {
                "USPS" -> "USPS"
                "KARAMBIT" -> "KARAMBIT"
                else -> "M4A1"
            }
            val playerRef = db.collection("rooms").document(roomId).collection("players").document(uid)
            docPath = playerRef.path
            val payload = mapOf(
                "memberUids" to safeMembers,
                "callsign" to cleanCallsign(callsign),
                "x" to x.coerceIn(-79.0, 79.0),
                "y" to y.coerceIn(0.1, 9.5),
                "z" to z.coerceIn(-79.0, 79.0),
                "yaw" to yaw.coerceIn(-35000.0, 35000.0),
                "pitch" to pitch.coerceIn(-89.0, 89.0),
                "crouch" to crouch.coerceIn(0.0, 1.0),
                "leanRoll" to leanRoll.coerceIn(-29.0, 29.0),
                "weapon" to safeWeapon,
                "hp" to hp.coerceIn(0, 100),
                "alive" to alive,
                "kills" to kills.coerceIn(0, 9999),
                "deaths" to deaths.coerceIn(0, 9999),
                "shotSeq" to shotSeq.coerceIn(0, 9999999),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            playerRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun hitRemotePlayer(
        roomId: String,
        targetUid: String,
        newHp: Int,
        alive: Boolean
    ): Result<Unit> {
        var docPath = "rooms/$roomId/players/$targetUid"
        return try {
            requireUserId()
            val playerRef = db.collection("rooms").document(roomId).collection("players").document(targetUid)
            docPath = playerRef.path
            playerRef.update(
                mapOf(
                    "hp" to newHp.coerceIn(0, 100),
                    "alive" to alive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveRoom(roomId: String): Result<Unit> {
        var docPath = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(roomId)
            val playerRef = roomRef.collection("players").document(uid)
            docPath = playerRef.path
            runCatching { playerRef.delete().await() }

            docPath = roomRef.path
            val roomSnap = roomRef.get().await()
            if (roomSnap.exists()) {
                val room = roomSnap.toObject(OnlineRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (room != null) {
                    val remaining = room.memberUids.filter { it != uid }
                    if (room.hostUid == uid || remaining.isEmpty()) {
                        roomRef.delete().await()
                    } else {
                        roomRef.update(
                            mapOf(
                                "memberUids" to remaining,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun buildSelfPlayerCreatePayload(
        roomId: String,
        uid: String,
        memberUids: List<String>,
        callsign: String
    ): Map<String, Any> = mapOf(
        "roomId" to roomId,
        "playerUid" to uid,
        "memberUids" to memberUids,
        "callsign" to callsign,
        "x" to 0.0,
        "y" to 1.65,
        "z" to 13.5,
        "yaw" to 0.0,
        "pitch" to 0.0,
        "crouch" to 0.0,
        "leanRoll" to 0.0,
        "weapon" to "M4A1",
        "hp" to 100,
        "alive" to true,
        "kills" to 0,
        "deaths" to 0,
        "shotSeq" to 0,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
