package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.db.StudySessionEntity
import com.example.data.model.SessionStatus
import com.example.data.model.StrictnessTier
import com.example.data.prefs.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class StudySessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val startEpochMs: Long = 0L,
    val plannedEndEpochMs: Long = 0L,
    val actualEndEpochMs: Long = 0L,
    val plannedMinutes: Long = 0L,
    val completedMinutes: Long = 0L,
    val strictnessName: String = StrictnessTier.STRICT.name,
    val statusName: String = SessionStatus.COMPLETED.name,
    val blockedAttempts: Long = 0L,
    val roundNumber: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProgressMeta(
    @DocumentId val id: String = "",
    val userId: String = "",
    val totalFineRs: Long = 0L,
    val earlyStopFineRs: Long = 0L,
    val appPassFineRs: Long = 0L,
    val dailyGoalMinutes: Long = 180L,
    val totalDistractionsBlocked: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CloudRestoreResult(
    val restoredSessionsCount: Int,
    val restoredMeta: UserProgressMeta?,
)

/**
 * Private per-user cloud backup for day-wise and time-wise study sessions plus progress metadata.
 * Ensures that even if the user uninstalls the app and reinstalls days later, their 7-day screen
 * and full 1-month (30-day) expandable history restore automatically on Google Sign-In.
 */
class CloudProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google to sync cloud history.")
    }

    suspend fun uploadSession(userId: String, session: StudySessionEntity): Result<Unit> = writeMutex.withLock {
        val sessionKey = sessionKeyFor(session)
        val docPath = "$USERS_COLLECTION/$userId/$SESSIONS_SUBCOLLECTION/$sessionKey"
        return@withLock try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val ref = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(SESSIONS_SUBCOLLECTION)
                .document(sessionKey)

            val existing = ref.get().await()
            val payload = sessionPayload(uid, session, includeCreatedAt = !existing.exists())
            if (existing.exists()) {
                ref.update(payload).await()
            } else {
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun uploadSessionsBatch(userId: String, sessions: List<StudySessionEntity>): Result<Unit> = writeMutex.withLock {
        if (sessions.isEmpty()) return@withLock Result.success(Unit)
        val path = "$USERS_COLLECTION/$userId/$SESSIONS_SUBCOLLECTION"
        return@withLock try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val col = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(SESSIONS_SUBCOLLECTION)

            // Fetch existing session keys so we don't mutate createdAt or issue redundant writes
            val existingSnap = col
                .whereGreaterThanOrEqualTo("actualEndEpochMs", retentionCutoffMs())
                .orderBy("actualEndEpochMs", Query.Direction.DESCENDING)
                .limit(MAX_RESTORE_LIMIT)
                .get()
                .await()
            val existingIds = existingSnap.documents.map { it.id }.toSet()

            val toCreate = sessions.filter { sessionKeyFor(it) !in existingIds }.take(MAX_BATCH_WRITES)
            if (toCreate.isEmpty()) return@withLock Result.success(Unit)

            toCreate.chunked(BATCH_CHUNK_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { session ->
                    val ref = col.document(sessionKeyFor(session))
                    batch.set(ref, sessionPayload(uid, session, includeCreatedAt = true))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(userId: String, session: StudySessionEntity): Result<Unit> = writeMutex.withLock {
        val sessionKey = sessionKeyFor(session)
        val docPath = "$USERS_COLLECTION/$userId/$SESSIONS_SUBCOLLECTION/$sessionKey"
        return@withLock try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(SESSIONS_SUBCOLLECTION)
                .document(sessionKey)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncProgressMeta(
        userId: String,
        settings: UserSettings,
        totalDistractionsBlocked: Int,
    ): Result<Unit> = writeMutex.withLock {
        val docPath = "$USERS_COLLECTION/$userId/$META_SUBCOLLECTION/$PROGRESS_DOC_ID"
        return@withLock try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val safeTotalFine = settings.totalFineRs.coerceIn(0, 10_000_000)
            val safeEarlyFine = settings.earlyStopFineRs.coerceIn(0, 10_000_000)
            val safeAppPassFine = settings.appPassFineRs.coerceIn(0, 10_000_000)
            val safeGoal = settings.dailyGoalMinutes.coerceIn(30, 600)
            val safeBlocked = totalDistractionsBlocked.coerceIn(0, 1_000_000)

            val payload = mapOf(
                "userId" to uid,
                "totalFineRs" to safeTotalFine,
                "earlyStopFineRs" to safeEarlyFine,
                "appPassFineRs" to safeAppPassFine,
                "dailyGoalMinutes" to safeGoal,
                "totalDistractionsBlocked" to safeBlocked,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(META_SUBCOLLECTION)
                .document(PROGRESS_DOC_ID)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Fetches the user's trailing 35 days of private sessions (full 1-month + 1-week safety buffer)
     * plus progress meta so reinstalling the app restores progress seamlessly.
     */
    suspend fun fetchRestoreBundle(userId: String): Result<Pair<List<StudySessionEntity>, UserProgressMeta?>> {
        val path = "$USERS_COLLECTION/$userId/$SESSIONS_SUBCOLLECTION"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }

            val sessionsSnap = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(SESSIONS_SUBCOLLECTION)
                .whereGreaterThanOrEqualTo("actualEndEpochMs", retentionCutoffMs())
                .orderBy("actualEndEpochMs", Query.Direction.DESCENDING)
                .limit(MAX_RESTORE_LIMIT)
                .get()
                .await()

            val restoredSessions = sessionsSnap.toObjects(StudySessionRecord::class.java).mapNotNull { rec ->
                if (rec.actualEndEpochMs <= 0L && rec.startEpochMs <= 0L) return@mapNotNull null
                val safeEnd = rec.actualEndEpochMs.coerceAtLeast(rec.startEpochMs)
                val safeStart = rec.startEpochMs.takeIf { it > 0L }
                    ?: (safeEnd - rec.completedMinutes.coerceIn(0L, 180L) * 60_000L).coerceAtLeast(0L)
                StudySessionEntity(
                    id = 0L,
                    subjectId = 0L,
                    subjectName = NEUTRAL_SESSION_LABEL,
                    subjectColorIndex = 0,
                    startEpochMs = safeStart,
                    plannedEndEpochMs = rec.plannedEndEpochMs.coerceAtLeast(safeStart),
                    actualEndEpochMs = safeEnd,
                    plannedMinutes = rec.plannedMinutes.toInt().coerceIn(0, 180),
                    completedMinutes = rec.completedMinutes.toInt().coerceIn(0, 180),
                    strictnessName = rec.strictnessName.takeIf { it in VALID_STRICTNESS } ?: StrictnessTier.STRICT.name,
                    statusName = rec.statusName.takeIf { it in VALID_STATUS } ?: SessionStatus.COMPLETED.name,
                    blockedAttempts = rec.blockedAttempts.toInt().coerceIn(0, 100_000),
                    roundNumber = rec.roundNumber.toInt().coerceIn(1, 100),
                )
            }

            val metaSnap = db.collection(USERS_COLLECTION)
                .document(uid)
                .collection(META_SUBCOLLECTION)
                .document(PROGRESS_DOC_ID)
                .get()
                .await()
            val meta = if (metaSnap.exists()) metaSnap.toObject(UserProgressMeta::class.java) else null

            Result.success(restoredSessions to meta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    private fun sessionPayload(
        uid: String,
        session: StudySessionEntity,
        includeCreatedAt: Boolean,
    ): Map<String, Any> {
        val safeEnd = session.actualEndEpochMs.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
        val safeStart = session.startEpochMs.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
        val safePlannedEnd = session.plannedEndEpochMs.coerceAtLeast(0L).coerceAtMost(MAX_EPOCH_MS)
        val safeStrictness = session.strictnessName.takeIf { it in VALID_STRICTNESS } ?: StrictnessTier.STRICT.name
        val safeStatus = session.statusName.takeIf { it in VALID_STATUS } ?: SessionStatus.COMPLETED.name
        val map = mutableMapOf<String, Any>(
            "userId" to uid,
            "startEpochMs" to safeStart,
            "plannedEndEpochMs" to safePlannedEnd,
            "actualEndEpochMs" to safeEnd,
            "plannedMinutes" to session.plannedMinutes.coerceIn(0, 180),
            "completedMinutes" to session.completedMinutes.coerceIn(0, 180),
            "strictnessName" to safeStrictness,
            "statusName" to safeStatus,
            "blockedAttempts" to session.blockedAttempts.coerceIn(0, 100_000),
            "roundNumber" to session.roundNumber.coerceIn(1, 100),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    companion object {
        const val USERS_COLLECTION = "users"
        const val SESSIONS_SUBCOLLECTION = "sessions"
        const val META_SUBCOLLECTION = "meta"
        const val PROGRESS_DOC_ID = "progress"
        const val NEUTRAL_SESSION_LABEL = "Focus Session"
        private const val RETENTION_DAYS = 35L
        private const val MAX_RESTORE_LIMIT = 500L
        private const val MAX_BATCH_WRITES = 400
        private const val BATCH_CHUNK_SIZE = 100
        private const val MAX_EPOCH_MS = 4_102_444_800_000L
        private val VALID_STRICTNESS = setOf("STANDARD", "STRICT", "IRONCLAD")
        private val VALID_STATUS = setOf("COMPLETED", "BROKEN")
        private val writeMutex = Mutex()

        fun retentionCutoffMs(nowMs: Long = System.currentTimeMillis()): Long {
            return (nowMs - RETENTION_DAYS * 86_400_000L).coerceAtLeast(0L)
        }

        fun sessionKeyFor(session: StudySessionEntity): String {
            val status = session.statusName.takeIf { it in VALID_STATUS } ?: SessionStatus.COMPLETED.name
            val start = session.startEpochMs.coerceAtLeast(0L)
            val end = session.actualEndEpochMs.coerceAtLeast(start)
            val mins = session.completedMinutes.coerceIn(0, 180)
            return "${start}_${end}_${mins}_${status}"
        }
    }
}
