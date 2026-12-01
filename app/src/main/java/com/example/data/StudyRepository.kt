package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.ActivityType
import com.example.model.ChatMessage
import com.example.model.DifficultyLevel
import com.example.model.HomeworkPriority
import com.example.model.HomeworkTask
import com.example.model.MaterialType
import com.example.model.StudentProfile
import com.example.model.StudyLog
import com.example.model.StudyMaterial
import com.example.model.TimetableSlot
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StudyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Bạn cần đăng nhập bằng Google trước khi truy cập dữ liệu.")
    }

    private fun <T> handleStreamError(
        uid: String,
        path: String,
        operationType: OperationType
    ): Flow<T>.() -> Flow<T> = {
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operationType, path)
            }
            throw error
        }
    }

    fun observeProfile(userId: String): Flow<StudentProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sai tài khoản người dùng." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StudentProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .let(handleStreamError(uid, path, OperationType.GET))
        )
    }

    fun observeTimetable(userId: String): Flow<List<TimetableSlot>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sai tài khoản người dùng." }
        val path = "users/$uid/timetable"
        emitAll(
            db.collection("users").document(uid).collection("timetable")
                .orderBy("dayOfWeek", Query.Direction.ASCENDING)
                .orderBy("period", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TimetableSlot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .let(handleStreamError(uid, path, OperationType.LIST))
        )
    }

    fun observeHomework(userId: String): Flow<List<HomeworkTask>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sai tài khoản người dùng." }
        val path = "users/$uid/homework"
        emitAll(
            db.collection("users").document(uid).collection("homework")
                .orderBy("dueEpochMs", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HomeworkTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .let(handleStreamError(uid, path, OperationType.LIST))
        )
    }

    fun observeStudyLogs(userId: String): Flow<List<StudyLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sai tài khoản người dùng." }
        val path = "users/$uid/studyLogs"
        emitAll(
            db.collection("users").document(uid).collection("studyLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .let(handleStreamError(uid, path, OperationType.LIST))
        )
    }

    fun observeMaterials(userId: String): Flow<List<StudyMaterial>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sai tài khoản người dùng." }
        val path = "users/$uid/materials"
        emitAll(
            db.collection("users").document(uid).collection("materials")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyMaterial::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .let(handleStreamError(uid, path, OperationType.LIST))
        )
    }

    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Sai tài khoản người dùng." }
        val path = "users/$uid/chatMessages"
        emitAll(
            db.collection("users").document(uid).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .let(handleStreamError(uid, path, OperationType.LIST))
        )
    }

    suspend fun ensureInitialProfile(displayNameHint: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val cleanName = displayNameHint.trim().ifBlank { "Học sinh Lớp 6" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "targetGoal" to "Đạt học sinh Giỏi & vững Toán - Tiếng Anh",
                    "weeklyTargetMinutes" to 360L,
                    "reminderEnabled" to true,
                    "reminderHour" to 19L,
                    "reminderMinute" to 30L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        targetGoal: String,
        weeklyTargetMinutes: Long,
        reminderEnabled: Boolean,
        reminderHour: Long,
        reminderMinute: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val payload = mapOf(
                "displayName" to displayName.trim().ifBlank { "Học sinh Lớp 6" }.take(80),
                "targetGoal" to targetGoal.trim().ifBlank { "Học tốt Lớp 6" }.take(120),
                "weeklyTargetMinutes" to weeklyTargetMinutes.coerceIn(30L, 2400L),
                "reminderEnabled" to reminderEnabled,
                "reminderHour" to reminderHour.coerceIn(0L, 23L),
                "reminderMinute" to reminderMinute.coerceIn(0L, 59L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTimetableSlots(slots: List<TimetableSlot>, replaceExisting: Boolean = false): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timetable"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("timetable")
            path = colRef.path
            if (replaceExisting) {
                val oldDocs = colRef.get().await()
                val deleteBatch = db.batch()
                oldDocs.documents.forEach { deleteBatch.delete(it.reference) }
                deleteBatch.commit().await()
            }
            val batch = db.batch()
            slots.forEach { slot ->
                val docRef = colRef.document()
                val payload = mapOf(
                    "userId" to uid,
                    "dayOfWeek" to slot.dayOfWeek.coerceIn(2L, 8L),
                    "period" to slot.period.coerceIn(1L, 12L),
                    "startTime" to slot.startTime.trim().ifBlank { "07:30" }.take(10),
                    "endTime" to slot.endTime.trim().ifBlank { "08:15" }.take(10),
                    "subject" to slot.subject.trim().ifBlank { "Toán" }.take(60),
                    "topicNote" to slot.topicNote.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTimetableSlot(slotId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/timetable/$slotId"
        return try {
            val uid = requireUserId()
            require(slotId.isNotBlank()) { "Thiếu mã tiết học." }
            val docRef = db.collection("users").document(uid).collection("timetable").document(slotId)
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

    suspend fun addHomework(task: HomeworkTask): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/homework"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("homework").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "subject" to task.subject.trim().ifBlank { "Toán" }.take(60),
                "title" to task.title.trim().ifBlank { "Bài tập về nhà" }.take(120),
                "description" to task.description.trim().take(500),
                "dueDateLabel" to task.dueDateLabel.trim().ifBlank { "Hôm nay" }.take(40),
                "dueEpochMs" to task.dueEpochMs.coerceAtLeast(0L),
                "priority" to HomeworkPriority.safeFrom(task.priority).name,
                "completed" to task.completed,
                "reminderScheduled" to task.reminderScheduled,
                "estimatedMinutes" to task.estimatedMinutes.coerceIn(1L, 300L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleHomeworkCompleted(homeworkId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/homework/$homeworkId"
        return try {
            val uid = requireUserId()
            require(homeworkId.isNotBlank()) { "Thiếu mã bài tập." }
            val docRef = db.collection("users").document(uid).collection("homework").document(homeworkId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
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

    suspend fun toggleHomeworkReminder(homeworkId: String, reminderScheduled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/homework/$homeworkId"
        return try {
            val uid = requireUserId()
            require(homeworkId.isNotBlank()) { "Thiếu mã bài tập." }
            val docRef = db.collection("users").document(uid).collection("homework").document(homeworkId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "reminderScheduled" to reminderScheduled,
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

    suspend fun deleteHomework(homeworkId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/homework/$homeworkId"
        return try {
            val uid = requireUserId()
            require(homeworkId.isNotBlank()) { "Thiếu mã bài tập." }
            val docRef = db.collection("users").document(uid).collection("homework").document(homeworkId)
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

    suspend fun addStudyLog(log: StudyLog): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyLogs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("studyLogs").document()
            docPath = docRef.path
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val payload = mapOf(
                "userId" to uid,
                "subject" to log.subject.trim().ifBlank { "Toán" }.take(60),
                "activityType" to ActivityType.safeFrom(log.activityType).name,
                "title" to log.title.trim().ifBlank { "Hoàn thành bài học" }.take(140),
                "scorePercent" to log.scorePercent.coerceIn(0L, 100L),
                "durationMinutes" to log.durationMinutes.coerceIn(1L, 300L),
                "dateKey" to log.dateKey.trim().ifBlank { todayKey }.take(20),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addStudyMaterials(materials: List<StudyMaterial>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/materials"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("materials")
            path = colRef.path
            val batch = db.batch()
            materials.forEach { material ->
                val docRef = colRef.document()
                val questionsList = material.quizQuestions.take(15).map { q ->
                    mapOf(
                        "question" to q.question.trim().take(500),
                        "options" to q.options.take(4).map { it.trim().take(250) },
                        "correctIndex" to q.correctIndex.coerceIn(0L, 3L),
                        "explanation" to q.explanation.trim().take(600)
                    )
                }
                val payload = mapOf(
                    "userId" to uid,
                    "subject" to material.subject.trim().ifBlank { "Toán" }.take(60),
                    "materialType" to MaterialType.safeFrom(material.materialType).name,
                    "title" to material.title.trim().ifBlank { "Tài liệu lớp 6" }.take(140),
                    "summary" to material.summary.trim().take(500),
                    "contentBody" to material.contentBody.trim().take(20000),
                    "quizQuestions" to questionsList,
                    "difficulty" to DifficultyLevel.safeFrom(material.difficulty).name,
                    "targetGoalTag" to material.targetGoalTag.trim().take(120),
                    "lastScorePercent" to material.lastScorePercent.coerceIn(-1L, 100L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMaterialScore(materialId: String, scorePercent: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/materials/$materialId"
        return try {
            val uid = requireUserId()
            require(materialId.isNotBlank()) { "Thiếu mã tài liệu." }
            val docRef = db.collection("users").document(uid).collection("materials").document(materialId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "lastScorePercent" to scorePercent.coerceIn(0L, 100L),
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

    suspend fun deleteMaterial(materialId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/materials/$materialId"
        return try {
            val uid = requireUserId()
            require(materialId.isNotBlank()) { "Thiếu mã tài liệu." }
            val docRef = db.collection("users").document(uid).collection("materials").document(materialId)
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

    suspend fun addChatMessage(sender: String, subjectTag: String, text: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chatMessages"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("chatMessages").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "sender" to if (sender == "TUTOR") "TUTOR" else "USER",
                "subjectTag" to subjectTag.trim().ifBlank { "Chung" }.take(60),
                "text" to text.trim().ifBlank { "..." }.take(12000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chatMessages"
        return try {
            val uid = requireUserId()
            val colRef = db.collection("users").document(uid).collection("chatMessages")
            path = colRef.path
            val docs = colRef.get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
