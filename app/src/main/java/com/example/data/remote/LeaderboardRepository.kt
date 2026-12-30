package com.example.data.remote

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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

class LeaderboardRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    /**
     * Real-time stream of listed leaderboard entries.
     * Filter `whereEqualTo("listed", true)` matches firestore.rules `allow list` 1:1.
     */
    fun observeListedEntries(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = COLLECTION_PATH
        emitAll(
            db.collection(COLLECTION_PATH)
                .whereEqualTo("listed", true)
                .limit(QUERY_LIMIT)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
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

    /**
     * Observes the signed-in user's own leaderboard document even when unlisted.
     */
    fun observeMyEntry(userId: String): Flow<LeaderboardEntry?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "$COLLECTION_PATH/$uid"
        emitAll(
            db.collection(COLLECTION_PATH)
                .document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            LeaderboardEntry::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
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

    /**
     * Publishes or updates the signed-in user's leaderboard entry.
     * Uses FieldValue.serverTimestamp() and preserves immutable `userId` and `createdAt` on update.
     */
    suspend fun syncMyEntry(
        userId: String,
        preferredDisplayName: String,
        stats: LocalLeaderboardStats,
        listed: Boolean = true,
        existingEntry: LeaderboardEntry? = null,
    ): Result<Unit> = writeMutex.withLock {
        var docPath = "$COLLECTION_PATH/$userId"
        return@withLock try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection(COLLECTION_PATH).document(uid)
            docPath = docRef.path

            val serverDoc = if (existingEntry == null) {
                docRef.get().await()
            } else null

            val exists = existingEntry != null || (serverDoc?.exists() == true)
            val resolvedName = LeaderboardFormatters.sanitizeDisplayName(
                existingEntry?.displayName?.takeIf { it.isNotBlank() }
                    ?: serverDoc?.getString("displayName")?.takeIf { it.isNotBlank() }
                    ?: preferredDisplayName
            )
            val resolvedInitials = LeaderboardFormatters.computeInitials(resolvedName)
            val resolvedColorIndex = (
                existingEntry?.avatarColorIndex?.toInt()
                    ?: serverDoc?.getLong("avatarColorIndex")?.toInt()
                    ?: LeaderboardFormatters.colorIndexForUid(uid)
                ).coerceIn(0, 7)
            val resolvedListed = existingEntry?.listed
                ?: serverDoc?.getBoolean("listed")
                ?: listed

            val safeTotal = stats.totalFocusMinutes.coerceIn(0, 1_000_000)
            val safeWeek = stats.weekFocusMinutes.coerceIn(0, 100_000)
            val safeToday = stats.todayFocusMinutes.coerceIn(0, 1_440)
            val safeSessions = stats.completedSessions.coerceIn(0, 100_000)
            val safeStreak = stats.currentStreakDays.coerceIn(0, 3_650)
            val safeScore = stats.punctualityScore.coerceIn(0, 100)
            val safeBlocked = stats.distractionsBlocked.coerceIn(0, 1_000_000)
            val safeFine = stats.totalFineRs.coerceIn(0, 10_000_000)

            if (exists) {
                val updatePayload = mapOf(
                    "displayName" to resolvedName,
                    "avatarInitials" to resolvedInitials,
                    "avatarColorIndex" to resolvedColorIndex,
                    "totalFocusMinutes" to safeTotal,
                    "weekFocusMinutes" to safeWeek,
                    "todayFocusMinutes" to safeToday,
                    "completedSessions" to safeSessions,
                    "currentStreakDays" to safeStreak,
                    "punctualityScore" to safeScore,
                    "distractionsBlocked" to safeBlocked,
                    "totalFineRs" to safeFine,
                    "listed" to resolvedListed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to resolvedName,
                    "avatarInitials" to resolvedInitials,
                    "avatarColorIndex" to resolvedColorIndex,
                    "totalFocusMinutes" to safeTotal,
                    "weekFocusMinutes" to safeWeek,
                    "todayFocusMinutes" to safeToday,
                    "completedSessions" to safeSessions,
                    "currentStreakDays" to safeStreak,
                    "punctualityScore" to safeScore,
                    "distractionsBlocked" to safeBlocked,
                    "totalFineRs" to safeFine,
                    "listed" to resolvedListed,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (existingEntry != null) OperationType.UPDATE else OperationType.WRITE
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileName(userId: String, newName: String): Result<Unit> {
        var docPath = "$COLLECTION_PATH/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val safeName = LeaderboardFormatters.sanitizeDisplayName(newName)
            val initials = LeaderboardFormatters.computeInitials(safeName)
            val docRef = db.collection(COLLECTION_PATH).document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to safeName,
                    "avatarInitials" to initials,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun setListed(userId: String, listed: Boolean): Result<Unit> {
        var docPath = "$COLLECTION_PATH/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = db.collection(COLLECTION_PATH).document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "listed" to listed,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteMyEntry(userId: String): Result<Unit> {
        var docPath = "$COLLECTION_PATH/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            val docRef = db.collection(COLLECTION_PATH).document(uid)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchMyDisplayName(userId: String): String? {
        return try {
            val uid = requireUserId()
            if (uid != userId) return null
            val snap = db.collection(COLLECTION_PATH).document(uid).get().await()
            snap.getString("displayName")?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val COLLECTION_PATH = "leaderboard_entries"
        private const val QUERY_LIMIT = 100L
        private val writeMutex = Mutex()
    }
}
