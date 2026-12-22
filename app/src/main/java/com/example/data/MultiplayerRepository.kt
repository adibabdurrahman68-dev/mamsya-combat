package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

/**
 * Cloud multiplayer & profile repository backed by Firestore.
 * Uses the provisioned named database exclusively via R.string.firestore_database_id.
 */
class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use Online Multiplayer.")
    }

    fun observeOpenRooms(): Flow<List<GameRoom>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(ROOMS_COLLECTION)
                .whereEqualTo("status", "waiting")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, ROOMS_COLLECTION)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<GameRoom?> = flow {
        val uid = requireUserId()
        val path = "$ROOMS_COLLECTION/$roomId"
        emitAll(
            db.collection(ROOMS_COLLECTION).document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val path = "$USERS_COLLECTION/$userId"
        emitAll(
            db.collection(USERS_COLLECTION).document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatchHistory(userId: String): Flow<List<MatchRecord>> = flow {
        val path = "$USERS_COLLECTION/$userId/$MATCHES_SUBCOLLECTION"
        emitAll(
            db.collection(USERS_COLLECTION).document(userId)
                .collection(MATCHES_SUBCOLLECTION)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(displayName: String, favoriteFighterId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "$USERS_COLLECTION/$uid"
        return try {
            val docRef = db.collection(USERS_COLLECTION).document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().take(24).ifEmpty { "Challenger" }
                val payload = PlayerProfile(
                    userId = uid,
                    displayName = safeName,
                    favoriteFighterId = favoriteFighterId,
                ).toCreateMap(uid)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileNameAndFavorite(displayName: String, favoriteFighterId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "$USERS_COLLECTION/$uid"
        return try {
            val safeName = displayName.trim().take(24).ifEmpty { "Challenger" }
            db.collection(USERS_COLLECTION).document(uid)
                .update(
                    mapOf(
                        "displayName" to safeName,
                        "favoriteFighterId" to favoriteFighterId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        opponentName: String,
        myFighterId: String,
        opponentFighterId: String,
        arenaId: String,
        mode: String,
        outcome: String,
        roundsWon: Int,
        roundsLost: Int,
        maxCombo: Int,
        damageDealt: Int,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val matchPath = "$USERS_COLLECTION/$uid/$MATCHES_SUBCOLLECTION"
        return try {
            val docRef = db.collection(USERS_COLLECTION).document(uid)
                .collection(MATCHES_SUBCOLLECTION).document()
            val payload = mapOf(
                "userId" to uid,
                "opponentName" to opponentName.trim().take(32).ifEmpty { "Rival" },
                "myFighterId" to myFighterId,
                "opponentFighterId" to opponentFighterId,
                "arenaId" to arenaId,
                "mode" to mode,
                "outcome" to outcome,
                "roundsWon" to roundsWon.coerceIn(0, 5),
                "roundsLost" to roundsLost.coerceIn(0, 5),
                "maxCombo" to maxCombo.coerceIn(0, 999),
                "damageDealt" to damageDealt.coerceIn(0, 99999),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()

            val userDoc = db.collection(USERS_COLLECTION).document(uid)
            val snap = userDoc.get().await()
            if (snap.exists()) {
                val deltaPoints = when (outcome) {
                    "WIN" -> 25L
                    "LOSS" -> -10L
                    else -> 0L
                }
                val currentPoints = snap.getLong("rankPoints") ?: 1000L
                val nextPoints = (currentPoints + deltaPoints).coerceAtLeast(0L)
                val updates = mutableMapOf<String, Any>(
                    "rankPoints" to nextPoints,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (outcome == "WIN") updates["wins"] = FieldValue.increment(1L)
                if (outcome == "LOSS") updates["losses"] = FieldValue.increment(1L)
                userDoc.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, matchPath)
            Result.failure(e)
        }
    }

    suspend fun createRoom(
        roomName: String,
        hostName: String,
        hostFighterId: String,
        arenaId: String,
    ): Result<GameRoom> {
        val path = ROOMS_COLLECTION
        return try {
            val uid = requireUserId()
            val safeRoomName = roomName.trim().take(32).ifEmpty { "Shadow Arena" }
            require(safeRoomName.length >= 2) { "Room name must be at least 2 characters." }
            val safeHostName = hostName.trim().take(24).ifEmpty { "Host" }
            val code = generateRoomCode()
            val docRef = db.collection(ROOMS_COLLECTION).document()
            val payload = mapOf(
                "roomCode" to code,
                "roomName" to safeRoomName,
                "hostUid" to uid,
                "hostName" to safeHostName,
                "hostFighterId" to hostFighterId,
                "hostReady" to false,
                "guestReady" to false,
                "arenaId" to arenaId,
                "status" to "waiting",
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(
                GameRoom(
                    id = docRef.id,
                    roomCode = code,
                    roomName = safeRoomName,
                    hostUid = uid,
                    hostName = safeHostName,
                    hostFighterId = hostFighterId,
                    hostReady = false,
                    guestReady = false,
                    arenaId = arenaId,
                    status = "waiting",
                    memberUids = listOf(uid),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomById(
        roomId: String,
        guestName: String,
        guestFighterId: String,
    ): Result<Unit> {
        val path = "$ROOMS_COLLECTION/$roomId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection(ROOMS_COLLECTION).document(roomId)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.failure(IllegalStateException("Room no longer exists."))
            val hostUid = snap.getString("hostUid") ?: return Result.failure(IllegalStateException("Room data invalid."))
            if (hostUid == uid) return Result.success(Unit) // Host re-entering own room
            if (!snap.getString("guestUid").isNullOrBlank()) {
                return if (snap.getString("guestUid") == uid) Result.success(Unit)
                else Result.failure(IllegalStateException("Room is already full."))
            }
            val safeGuestName = guestName.trim().take(24).ifEmpty { "Challenger" }
            docRef.update(
                mapOf(
                    "guestUid" to uid,
                    "guestName" to safeGuestName,
                    "guestFighterId" to guestFighterId,
                    "guestReady" to false,
                    "memberUids" to listOf(hostUid, uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        codeInput: String,
        guestName: String,
        guestFighterId: String,
    ): Result<String> {
        val normalized = codeInput.trim().uppercase().filter { it.isLetterOrDigit() }
        if (normalized.length != 6) {
            return Result.failure(IllegalArgumentException("Enter a 6-character room code."))
        }
        return try {
            requireUserId()
            val snap = db.collection(ROOMS_COLLECTION)
                .whereEqualTo("status", "waiting")
                .whereEqualTo("roomCode", normalized)
                .get()
                .await()
            val doc = snap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No open room found for code $normalized."))
            joinRoomById(doc.id, guestName, guestFighterId).map { doc.id }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, ROOMS_COLLECTION)
            Result.failure(e)
        }
    }

    suspend fun updateHostOptions(
        roomId: String,
        fighterId: String,
        arenaId: String,
        ready: Boolean,
    ): Result<Unit> {
        val path = "$ROOMS_COLLECTION/$roomId"
        return try {
            requireUserId()
            db.collection(ROOMS_COLLECTION).document(roomId).update(
                mapOf(
                    "hostFighterId" to fighterId,
                    "arenaId" to arenaId,
                    "hostReady" to ready,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGuestOptions(
        roomId: String,
        fighterId: String,
        ready: Boolean,
    ): Result<Unit> {
        val path = "$ROOMS_COLLECTION/$roomId"
        return try {
            requireUserId()
            db.collection(ROOMS_COLLECTION).document(roomId).update(
                mapOf(
                    "guestFighterId" to fighterId,
                    "guestReady" to ready,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startRoomMatch(roomId: String): Result<Unit> {
        val path = "$ROOMS_COLLECTION/$roomId"
        return try {
            requireUserId()
            db.collection(ROOMS_COLLECTION).document(roomId).update(
                mapOf(
                    "status" to "in_progress",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishRoomMatch(roomId: String, winnerUid: String): Result<Unit> {
        val path = "$ROOMS_COLLECTION/$roomId"
        return try {
            requireUserId()
            db.collection(ROOMS_COLLECTION).document(roomId).update(
                mapOf(
                    "status" to "finished",
                    "winnerUid" to winnerUid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveOrDeleteRoom(room: GameRoom): Result<Unit> {
        val path = "$ROOMS_COLLECTION/${room.id}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection(ROOMS_COLLECTION).document(room.id)
            if (room.hostUid == uid && room.status == "waiting") {
                docRef.delete().await()
            } else if (room.guestUid == uid && room.status == "waiting") {
                docRef.update(
                    mapOf(
                        "guestUid" to FieldValue.delete(),
                        "guestName" to FieldValue.delete(),
                        "guestFighterId" to FieldValue.delete(),
                        "guestReady" to false,
                        "memberUids" to listOf(room.hostUid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    companion object {
        const val ROOMS_COLLECTION = "rooms"
        const val USERS_COLLECTION = "users"
        const val MATCHES_SUBCOLLECTION = "matches"
    }
}
