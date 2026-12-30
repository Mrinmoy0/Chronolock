package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

@Keep
@IgnoreExtraProperties
data class StudyGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val joinCode: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyGroupMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val groupCode: String = "",
    val displayName: String = "",
    val avatarInitials: String = "",
    val avatarColorIndex: Long = 0L,
    val weekFocusMinutes: Long = 0L,
    val todayFocusMinutes: Long = 0L,
    val currentStreakDays: Long = 0L,
    val totalFineRs: Long = 0L,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class GroupChallengeMetric(val label: String) {
    THIS_WEEK("This Week"),
    STREAK("Streak"),
    LOWEST_FINE("Lowest Fine"),
}

class StudyGroupsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google to use study groups.")
    }

    fun observeMyGroups(userId: String): Flow<List<StudyGroup>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        emitAll(
            db.collection(GROUPS_COLLECTION)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudyGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, GROUPS_COLLECTION)
                    }
                    throw error
                }
        )
    }

    fun observeGroupMembers(groupCode: String): Flow<List<StudyGroupMember>> = flow {
        val uid = requireUserId()
        val safeCode = normalizeJoinCode(groupCode)
        val path = "$GROUPS_COLLECTION/$safeCode/$MEMBERS_SUBCOLLECTION"
        emitAll(
            db.collection(GROUPS_COLLECTION)
                .document(safeCode)
                .collection(MEMBERS_SUBCOLLECTION)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudyGroupMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createGroup(
        name: String,
        displayName: String,
        stats: LocalLeaderboardStats,
    ): Result<String> {
        val safeName = name.trim().replace(Regex("\\s+"), " ").take(40)
        if (safeName.isEmpty()) return Result.failure(IllegalArgumentException("Enter a group name."))
        return try {
            val uid = requireUserId()
            var code = generateJoinCode()
            var groupRef = db.collection(GROUPS_COLLECTION).document(code)
            var attempts = 0
            while (groupRef.get().await().exists() && attempts < 5) {
                code = generateJoinCode()
                groupRef = db.collection(GROUPS_COLLECTION).document(code)
                attempts++
            }
            if (groupRef.get().await().exists()) {
                return Result.failure(IllegalStateException("Could not allocate a unique code. Please try again."))
            }

            val memberRef = groupRef.collection(MEMBERS_SUBCOLLECTION).document(uid)
            val batch = db.batch()
            batch.set(
                groupRef,
                mapOf(
                    "name" to safeName,
                    "joinCode" to code,
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                memberRef,
                memberPayload(uid, code, displayName, stats, includeJoinedAt = true),
            )
            batch.commit().await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, GROUPS_COLLECTION)
            Result.failure(e)
        }
    }

    suspend fun joinGroup(
        rawCode: String,
        displayName: String,
        stats: LocalLeaderboardStats,
    ): Result<String> {
        val code = normalizeJoinCode(rawCode)
        if (!CODE_REGEX.matches(code)) {
            return Result.failure(IllegalArgumentException("Join code must be 6 letters or numbers."))
        }
        val path = "$GROUPS_COLLECTION/$code"
        return try {
            val uid = requireUserId()
            val groupRef = db.collection(GROUPS_COLLECTION).document(code)
            val snap = groupRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("No group found for code $code."))
            }
            val currentMembers = (snap.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            if (currentMembers.size >= MAX_GROUP_MEMBERS && uid !in currentMembers) {
                return Result.failure(IllegalStateException("This group is full ($MAX_GROUP_MEMBERS members max)."))
            }

            val memberRef = groupRef.collection(MEMBERS_SUBCOLLECTION).document(uid)
            if (uid !in currentMembers) {
                val updatedMembers = currentMembers + uid
                val batch = db.batch()
                batch.update(
                    groupRef,
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.set(
                    memberRef,
                    memberPayload(uid, code, displayName, stats, includeJoinedAt = true),
                )
                batch.commit().await()
            } else {
                memberRef.update(
                    memberPayload(uid, code, displayName, stats, includeJoinedAt = false),
                ).await()
            }
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMyStatsToGroups(
        groups: List<StudyGroup>,
        displayName: String,
        stats: LocalLeaderboardStats,
    ): Result<Unit> {
        if (groups.isEmpty()) return Result.success(Unit)
        return try {
            val uid = requireUserId()
            groups.forEach { group ->
                val code = normalizeJoinCode(group.joinCode.ifBlank { group.id })
                if (!CODE_REGEX.matches(code)) return@forEach
                val memberRef = db.collection(GROUPS_COLLECTION)
                    .document(code)
                    .collection(MEMBERS_SUBCOLLECTION)
                    .document(uid)
                val existing = memberRef.get().await()
                if (existing.exists()) {
                    memberRef.update(
                        memberPayload(uid, code, displayName, stats, includeJoinedAt = false)
                    ).await()
                } else if (uid in group.memberUids) {
                    memberRef.set(
                        memberPayload(uid, code, displayName, stats, includeJoinedAt = true)
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, GROUPS_COLLECTION)
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(group: StudyGroup): Result<Unit> {
        val code = normalizeJoinCode(group.joinCode.ifBlank { group.id })
        val path = "$GROUPS_COLLECTION/$code"
        return try {
            val uid = requireUserId()
            val groupRef = db.collection(GROUPS_COLLECTION).document(code)
            val snap = groupRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val currentMembers = (snap.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                .orEmpty()
            val ownerUid = snap.getString("ownerUid").orEmpty()
            val memberRef = groupRef.collection(MEMBERS_SUBCOLLECTION).document(uid)

            if (uid == ownerUid) {
                return deleteGroup(group)
            }
            val nextMembers = currentMembers.filterNot { it == uid }
            val batch = db.batch()
            batch.delete(memberRef)
            if (nextMembers.isNotEmpty() && uid in currentMembers) {
                batch.update(
                    groupRef,
                    mapOf(
                        "memberUids" to nextMembers,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(group: StudyGroup): Result<Unit> {
        val code = normalizeJoinCode(group.joinCode.ifBlank { group.id })
        val path = "$GROUPS_COLLECTION/$code"
        return try {
            val uid = requireUserId()
            val groupRef = db.collection(GROUPS_COLLECTION).document(code)
            val membersSnap = groupRef.collection(MEMBERS_SUBCOLLECTION).get().await()
            val batch = db.batch()
            membersSnap.documents.forEach { batch.delete(it.reference) }
            batch.delete(groupRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun memberPayload(
        uid: String,
        groupCode: String,
        displayName: String,
        stats: LocalLeaderboardStats,
        includeJoinedAt: Boolean,
    ): Map<String, Any> {
        val safeName = LeaderboardFormatters.sanitizeDisplayName(displayName)
        val initials = LeaderboardFormatters.computeInitials(safeName)
        val map = mutableMapOf<String, Any>(
            "userId" to uid,
            "groupCode" to groupCode,
            "displayName" to safeName,
            "avatarInitials" to initials,
            "avatarColorIndex" to LeaderboardFormatters.colorIndexForUid(uid),
            "weekFocusMinutes" to stats.weekFocusMinutes.coerceIn(0, 100_000),
            "todayFocusMinutes" to stats.todayFocusMinutes.coerceIn(0, 1_440),
            "currentStreakDays" to stats.currentStreakDays.coerceIn(0, 3_650),
            "totalFineRs" to stats.totalFineRs.coerceIn(0, 10_000_000),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (includeJoinedAt) {
            map["joinedAt"] = FieldValue.serverTimestamp()
        }
        return map
    }

    companion object {
        const val GROUPS_COLLECTION = "study_groups"
        const val MEMBERS_SUBCOLLECTION = "members"
        private const val MAX_GROUP_MEMBERS = 50
        private val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        private val CODE_REGEX = Regex("^[A-Z0-9]{6}$")

        fun normalizeJoinCode(raw: String): String =
            raw.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(6)

        fun generateJoinCode(): String =
            buildString(6) {
                repeat(6) { append(CODE_CHARS[Random.nextInt(CODE_CHARS.length)]) }
            }
    }
}
