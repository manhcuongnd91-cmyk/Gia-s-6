package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class HomeworkPriority(val labelVi: String) {
    HIGH("Ưu tiên cao"),
    MEDIUM("Trung bình"),
    LOW("Nhẹ nhàng");

    companion object {
        fun safeFrom(raw: String): HomeworkPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class ActivityType(val labelVi: String) {
    LESSON("Bài giảng"),
    QUIZ("Đề ôn luyện"),
    HOMEWORK("Bài tập"),
    SELF_STUDY("Tự học");

    companion object {
        fun safeFrom(raw: String): ActivityType =
            entries.firstOrNull { it.name == raw } ?: SELF_STUDY
    }
}

enum class MaterialType(val labelVi: String) {
    LECTURE("Bài giảng"),
    QUIZ("Đề ôn luyện"),
    RESOURCE("Tài liệu");

    companion object {
        fun safeFrom(raw: String): MaterialType =
            entries.firstOrNull { it.name == raw } ?: RESOURCE
    }
}

enum class DifficultyLevel(val labelVi: String) {
    CO_BAN("Cơ bản"),
    KHA("Khá"),
    NANG_CAO("Nâng cao");

    companion object {
        fun safeFrom(raw: String): DifficultyLevel =
            entries.firstOrNull { it.name == raw } ?: CO_BAN
    }
}

object Grade6Subjects {
    val coreSubjects = listOf(
        "Toán",
        "Ngữ văn",
        "Tiếng Anh",
        "Khoa học tự nhiên",
        "Lịch sử & Địa lí",
        "Tin học"
    )

    val allSubjects = coreSubjects + listOf("GDCD", "Công nghệ", "Âm nhạc", "Mỹ thuật")

    fun dayName(dayOfWeek: Int): String = when (dayOfWeek) {
        2 -> "Thứ 2"
        3 -> "Thứ 3"
        4 -> "Thứ 4"
        5 -> "Thứ 5"
        6 -> "Thứ 6"
        7 -> "Thứ 7"
        8 -> "Chủ nhật"
        else -> "Thứ $dayOfWeek"
    }

    fun shortDayName(dayOfWeek: Int): String = when (dayOfWeek) {
        2 -> "T2"
        3 -> "T3"
        4 -> "T4"
        5 -> "T5"
        6 -> "T6"
        7 -> "T7"
        8 -> "CN"
        else -> "T$dayOfWeek"
    }
}

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Học sinh Lớp 6",
    val targetGoal: String = "Đạt học sinh Giỏi & vững Toán - Tiếng Anh",
    val weeklyTargetMinutes: Long = 360L,
    val reminderEnabled: Boolean = true,
    val reminderHour: Long = 19L,
    val reminderMinute: Long = 30L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimetableSlot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayOfWeek: Long = 2L,
    val period: Long = 1L,
    val startTime: String = "07:30",
    val endTime: String = "08:15",
    val subject: String = "Toán",
    val topicNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HomeworkTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Toán",
    val title: String = "",
    val description: String = "",
    val dueDateLabel: String = "",
    val dueEpochMs: Long = 0L,
    val priority: String = HomeworkPriority.MEDIUM.name,
    val completed: Boolean = false,
    val reminderScheduled: Boolean = true,
    val estimatedMinutes: Long = 30L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Toán",
    val activityType: String = ActivityType.SELF_STUDY.name,
    val title: String = "",
    val scorePercent: Long = 80L,
    val durationMinutes: Long = 30L,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizQuestion(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val explanation: String = ""
)

@Keep
@IgnoreExtraProperties
data class StudyMaterial(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "Toán",
    val materialType: String = MaterialType.LECTURE.name,
    val title: String = "",
    val summary: String = "",
    val contentBody: String = "",
    val quizQuestions: List<QuizQuestion> = emptyList(),
    val difficulty: String = DifficultyLevel.CO_BAN.name,
    val targetGoalTag: String = "",
    val lastScorePercent: Long = -1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = "USER",
    val subjectTag: String = "Chung",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SubjectCompetency(
    val subject: String,
    val scorePercent: Int,
    val totalMinutes: Int,
    val completedTasks: Int
)

data class DailyStudyBar(
    val dateKey: String,
    val dayLabel: String,
    val minutes: Int
)

data class ParsedTimetableResult(
    val slots: List<TimetableSlot>,
    val suggestedHomeworks: List<HomeworkTask>,
    val organizerNote: String
)
