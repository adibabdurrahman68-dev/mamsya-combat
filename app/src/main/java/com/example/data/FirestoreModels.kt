package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Challenger",
    val favoriteFighterId: String = "rafly",
    val wins: Long = 0L,
    val losses: Long = 0L,
    val rankPoints: Long = 1000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "displayName" to displayName.trim().take(24).ifEmpty { "Challenger" },
        "favoriteFighterId" to favoriteFighterId,
        "wins" to 0L,
        "losses" to 0L,
        "rankPoints" to 1000L,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val opponentName: String = "AI Knight",
    val myFighterId: String = "rafly",
    val opponentFighterId: String = "hasif",
    val arenaId: String = "citadel",
    val mode: String = "LOCAL_AI",
    val outcome: String = "WIN",
    val roundsWon: Long = 0L,
    val roundsLost: Long = 0L,
    val maxCombo: Long = 0L,
    val damageDealt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val roomName: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val hostFighterId: String = "rafly",
    val hostReady: Boolean = false,
    val guestUid: String? = null,
    val guestName: String? = null,
    val guestFighterId: String? = null,
    val guestReady: Boolean = false,
    val arenaId: String = "citadel",
    val status: String = "waiting",
    val winnerUid: String? = null,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val isFull: Boolean get() = !guestUid.isNullOrBlank()
    val canStart: Boolean get() = isFull && hostReady && guestReady && status == "waiting"
}
