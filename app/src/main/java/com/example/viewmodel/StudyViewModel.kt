package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiTutorRepository
import com.example.ai.BitmapLoader
import com.example.data.StudyRepository
import com.example.model.ActivityType
import com.example.model.ChatMessage
import com.example.model.DailyStudyBar
import com.example.model.DifficultyLevel
import com.example.model.Grade6Subjects
import com.example.model.HomeworkTask
import com.example.model.MaterialType
import com.example.model.ParsedTimetableResult
import com.example.model.StudentProfile
import com.example.model.StudyLog
import com.example.model.StudyMaterial
import com.example.model.SubjectCompetency
import com.example.model.TimetableSlot
import com.example.model.UiState
import com.example.notifications.HomeworkReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val TAG = "StudyViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

data class AiActionState(
    val isParsingTimetable: Boolean = false,
    val parsedTimetablePreview: ParsedTimetableResult? = null,
    val isRecommendingMaterials: Boolean = false,
    val isGeneratingMaterial: Boolean = false,
    val streamingTutorReply: String? = null,
    val isTutorStreaming: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null
)

class StudyViewModel(
    private val repository: StudyRepository,
    private val aiRepository: AiTutorRepository,
    private val currentUserId: String,
    private val displayNameHint: String
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.ensureInitialProfile(displayNameHint)
        }
    }

    private fun <T> Flow<T>.asUiState(defaultMessage: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, defaultMessage, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: defaultMessage))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<StudentProfile?>> =
        repository.observeProfile(currentUserId).asUiState("Không thể tải hồ sơ học tập")

    val timetableState: StateFlow<UiState<List<TimetableSlot>>> =
        repository.observeTimetable(currentUserId).asUiState("Không thể tải thời khoá biểu")

    val homeworkState: StateFlow<UiState<List<HomeworkTask>>> =
        repository.observeHomework(currentUserId).asUiState("Không thể tải bài tập về nhà")

    val studyLogsState: StateFlow<UiState<List<StudyLog>>> =
        repository.observeStudyLogs(currentUserId).asUiState("Không thể tải nhật ký học tập")

    val materialsState: StateFlow<UiState<List<StudyMaterial>>> =
        repository.observeMaterials(currentUserId).asUiState("Không thể tải tài liệu học tập")

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeChatMessages(currentUserId).asUiState("Không thể tải lịch sử trò chuyện")

    val subjectCompetencies: StateFlow<List<SubjectCompetency>> = combine(
        studyLogsState,
        homeworkState,
        materialsState
    ) { logsUi, hwUi, matUi ->
        val logs = (logsUi as? UiState.Success)?.data.orEmpty()
        val homeworks = (hwUi as? UiState.Success)?.data.orEmpty()
        val materials = (matUi as? UiState.Success)?.data.orEmpty()

        Grade6Subjects.coreSubjects.map { subject ->
            val subjectLogs = logs.filter { it.subject.equals(subject, ignoreCase = true) }
            val subjectQuizScores = materials
                .filter { it.subject.equals(subject, ignoreCase = true) && it.lastScorePercent >= 0 }
                .map { it.lastScorePercent.toInt() }
            val subjectHw = homeworks.filter { it.subject.equals(subject, ignoreCase = true) }
            val completedHw = subjectHw.count { it.completed }
            val hwRate = if (subjectHw.isNotEmpty()) (completedHw * 100 / subjectHw.size) else null

            val scorePool = buildList {
                addAll(subjectLogs.map { it.scorePercent.toInt() })
                addAll(subjectQuizScores)
                if (hwRate != null) add(hwRate)
            }
            val avgScore = if (scorePool.isNotEmpty()) scorePool.average().toInt().coerceIn(0, 100) else 65
            val minutes = subjectLogs.sumOf { it.durationMinutes.toInt() }
            SubjectCompetency(
                subject = subject,
                scorePercent = avgScore,
                totalMinutes = minutes,
                completedTasks = completedHw
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val weeklyStudyBars: StateFlow<List<DailyStudyBar>> = studyLogsState.map { logsUi ->
        val logs = (logsUi as? UiState.Success)?.data.orEmpty()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val days = (6 downTo 0).map { offset ->
            val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = fmt.format(dayCal.time)
            val androidDow = dayCal.get(Calendar.DAY_OF_WEEK)
            val vnDow = if (androidDow == Calendar.SUNDAY) 8 else androidDow
            val mins = logs.filter { it.dateKey == key }.sumOf { it.durationMinutes.toInt() }
            DailyStudyBar(
                dateKey = key,
                dayLabel = Grade6Subjects.shortDayName(vnDow),
                minutes = mins
            )
        }
        days
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    private val _aiState = MutableStateFlow(AiActionState())
    val aiState: StateFlow<AiActionState> = _aiState.asStateFlow()

    fun dismissMessages() {
        _aiState.update { it.copy(bannerMessage = null, errorMessage = null) }
    }

    fun dismissParsedTimetablePreview() {
        _aiState.update { it.copy(parsedTimetablePreview = null) }
    }

    fun parseTimetableFromPhoto(context: Context, uri: Uri) {
        viewModelScope.launch {
            _aiState.update { it.copy(isParsingTimetable = true, errorMessage = null) }
            try {
                val bitmap = BitmapLoader.loadScaledBitmap(context, uri)
                    ?: throw IllegalStateException("Không thể đọc ảnh thời khoá biểu đã chọn.")
                val result = aiRepository.parseTimetableFromImage(bitmap)
                _aiState.update {
                    it.copy(
                        isParsingTimetable = false,
                        parsedTimetablePreview = result
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isParsingTimetable = false,
                        errorMessage = e.localizedMessage ?: "Không thể đọc ảnh thời khoá biểu."
                    )
                }
            }
        }
    }

    fun parseTimetableFromText(rawText: String) {
        if (rawText.isBlank()) return
        viewModelScope.launch {
            _aiState.update { it.copy(isParsingTimetable = true, errorMessage = null) }
            try {
                val result = aiRepository.parseTimetableFromText(rawText)
                _aiState.update {
                    it.copy(
                        isParsingTimetable = false,
                        parsedTimetablePreview = result
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isParsingTimetable = false,
                        errorMessage = e.localizedMessage ?: "Không thể sắp xếp thời khoá biểu."
                    )
                }
            }
        }
    }

    fun confirmSaveParsedTimetable(
        context: Context,
        replaceExisting: Boolean,
        includeSuggestedHomeworks: Boolean
    ) {
        val preview = _aiState.value.parsedTimetablePreview ?: return
        viewModelScope.launch {
            val resSlots = repository.addTimetableSlots(preview.slots, replaceExisting = replaceExisting)
            if (resSlots.isFailure) {
                _aiState.update {
                    it.copy(errorMessage = "Không thể lưu thời khoá biểu: ${resSlots.exceptionOrNull()?.localizedMessage}")
                }
                return@launch
            }
            if (includeSuggestedHomeworks) {
                preview.suggestedHomeworks.forEach { hw ->
                    val addRes = repository.addHomework(hw)
                    val id = addRes.getOrNull()
                    if (id != null && hw.reminderScheduled) {
                        HomeworkReminderScheduler.scheduleHomeworkReminder(context, hw.copy(id = id))
                    }
                }
            }
            _aiState.update {
                it.copy(
                    parsedTimetablePreview = null,
                    bannerMessage = "Đã lưu ${preview.slots.size} tiết học vào Thời khoá biểu!"
                )
            }
        }
    }

    fun addManualTimetableSlot(
        dayOfWeek: Long,
        period: Long,
        startTime: String,
        endTime: String,
        subject: String,
        topicNote: String
    ) {
        viewModelScope.launch {
            val slot = TimetableSlot(
                dayOfWeek = dayOfWeek,
                period = period,
                startTime = startTime,
                endTime = endTime,
                subject = subject,
                topicNote = topicNote
            )
            repository.addTimetableSlots(listOf(slot), replaceExisting = false)
                .onSuccess {
                    _aiState.update { it.copy(bannerMessage = "Đã thêm tiết $subject vào ${Grade6Subjects.dayName(dayOfWeek.toInt())}.") }
                }
                .onFailure { err ->
                    _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể thêm tiết học.") }
                }
        }
    }

    fun deleteTimetableSlot(slotId: String) {
        viewModelScope.launch {
            repository.deleteTimetableSlot(slotId)
                .onFailure { err ->
                    _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể xoá tiết học.") }
                }
        }
    }

    fun addHomework(
        context: Context,
        subject: String,
        title: String,
        description: String,
        dueDateLabel: String,
        dueEpochMs: Long,
        priority: String,
        reminderScheduled: Boolean,
        estimatedMinutes: Long
    ) {
        viewModelScope.launch {
            val task = HomeworkTask(
                subject = subject,
                title = title,
                description = description,
                dueDateLabel = dueDateLabel,
                dueEpochMs = dueEpochMs,
                priority = priority,
                completed = false,
                reminderScheduled = reminderScheduled,
                estimatedMinutes = estimatedMinutes
            )
            repository.addHomework(task)
                .onSuccess { newId ->
                    if (reminderScheduled) {
                        HomeworkReminderScheduler.scheduleHomeworkReminder(context, task.copy(id = newId))
                    }
                    _aiState.update { it.copy(bannerMessage = "Đã lưu bài tập \"$title\" và bật nhắc nhở.") }
                }
                .onFailure { err ->
                    _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể thêm bài tập.") }
                }
        }
    }

    fun toggleHomeworkCompleted(context: Context, task: HomeworkTask) {
        viewModelScope.launch {
            val newCompleted = !task.completed
            repository.toggleHomeworkCompleted(task.id, newCompleted)
                .onSuccess {
                    val updated = task.copy(completed = newCompleted)
                    HomeworkReminderScheduler.scheduleHomeworkReminder(context, updated)
                    if (newCompleted) {
                        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        repository.addStudyLog(
                            StudyLog(
                                subject = task.subject,
                                activityType = ActivityType.HOMEWORK.name,
                                title = "Hoàn thành: ${task.title}",
                                scorePercent = 90L,
                                durationMinutes = task.estimatedMinutes.coerceIn(5L, 180L),
                                dateKey = todayKey
                            )
                        )
                    }
                }
                .onFailure { err ->
                    _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể cập nhật bài tập.") }
                }
        }
    }

    fun toggleHomeworkReminder(context: Context, task: HomeworkTask) {
        viewModelScope.launch {
            val next = !task.reminderScheduled
            repository.toggleHomeworkReminder(task.id, next)
                .onSuccess {
                    HomeworkReminderScheduler.scheduleHomeworkReminder(context, task.copy(reminderScheduled = next))
                }
                .onFailure { err ->
                    _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể cập nhật nhắc nhở.") }
                }
        }
    }

    fun deleteHomework(homeworkId: String) {
        viewModelScope.launch {
            repository.deleteHomework(homeworkId)
                .onFailure { err ->
                    _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể xoá bài tập.") }
                }
        }
    }

    fun recommendMaterialsFromContext() {
        viewModelScope.launch {
            _aiState.update { it.copy(isRecommendingMaterials = true, errorMessage = null) }
            try {
                val goal = (profileState.value as? UiState.Success)?.data?.targetGoal
                    ?: "Đạt học sinh Giỏi Lớp 6"
                val slots = (timetableState.value as? UiState.Success)?.data.orEmpty()
                val upcomingSubjects = slots.map { it.subject }.distinct().take(6)
                val weakSubjects = subjectCompetencies.value
                    .sortedBy { it.scorePercent }
                    .take(2)
                    .map { it.subject }
                val pendingHws = (homeworkState.value as? UiState.Success)?.data.orEmpty()
                    .filter { !it.completed }
                    .map { "${it.subject}: ${it.title}" }

                val recommended = aiRepository.recommendStudyMaterials(
                    targetGoal = goal,
                    upcomingSubjects = upcomingSubjects,
                    weakSubjects = weakSubjects,
                    pendingHomeworkTitles = pendingHws
                )
                if (recommended.isNotEmpty()) {
                    repository.addStudyMaterials(recommended)
                        .onFailure { throw it }
                }
                _aiState.update {
                    it.copy(
                        isRecommendingMaterials = false,
                        bannerMessage = "Đã đề xuất ${recommended.size} tài liệu học tập phù hợp với thời khoá biểu và năng lực của bạn!"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isRecommendingMaterials = false,
                        errorMessage = e.localizedMessage ?: "Không thể đề xuất tài liệu."
                    )
                }
            }
        }
    }

    fun generatePersonalizedMaterial(
        subject: String,
        topic: String,
        type: MaterialType,
        difficulty: DifficultyLevel
    ) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _aiState.update { it.copy(isGeneratingMaterial = true, errorMessage = null) }
            try {
                val goal = (profileState.value as? UiState.Success)?.data?.targetGoal
                    ?: "Học tốt Lớp 6"
                val created = when (type) {
                    MaterialType.QUIZ -> aiRepository.generatePracticeQuiz(subject, topic, difficulty, goal)
                    else -> aiRepository.generateLecture(subject, topic, difficulty, goal)
                }
                repository.addStudyMaterials(listOf(created))
                    .onFailure { throw it }
                _aiState.update {
                    it.copy(
                        isGeneratingMaterial = false,
                        bannerMessage = if (type == MaterialType.QUIZ) {
                            "Đã tạo xong đề ôn luyện \"$topic\"!"
                        } else {
                            "Đã thiết kế xong bài giảng \"$topic\"!"
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isGeneratingMaterial = false,
                        errorMessage = e.localizedMessage ?: "Không thể tạo nội dung học tập."
                    )
                }
            }
        }
    }

    fun submitQuizResult(material: StudyMaterial, scorePercent: Int, durationMinutes: Int = 10) {
        viewModelScope.launch {
            repository.updateMaterialScore(material.id, scorePercent.toLong())
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.addStudyLog(
                StudyLog(
                    subject = material.subject,
                    activityType = ActivityType.QUIZ.name,
                    title = material.title,
                    scorePercent = scorePercent.toLong().coerceIn(0L, 100L),
                    durationMinutes = durationMinutes.toLong().coerceIn(1L, 180L),
                    dateKey = todayKey
                )
            )
            _aiState.update {
                it.copy(bannerMessage = "Hoàn thành đề ôn luyện: $scorePercent/100 điểm! Điểm năng lực đã được cập nhật.")
            }
        }
    }

    fun markLectureRead(material: StudyMaterial) {
        viewModelScope.launch {
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.addStudyLog(
                StudyLog(
                    subject = material.subject,
                    activityType = ActivityType.LESSON.name,
                    title = "Đã học: ${material.title}",
                    scorePercent = 85L,
                    durationMinutes = 15L,
                    dateKey = todayKey
                )
            )
            _aiState.update { it.copy(bannerMessage = "Đã ghi nhận hoàn thành bài giảng ${material.subject} (+15 phút)!") }
        }
    }

    fun deleteMaterial(materialId: String) {
        viewModelScope.launch {
            repository.deleteMaterial(materialId)
        }
    }

    fun logManualStudySession(
        subject: String,
        title: String,
        scorePercent: Int,
        durationMinutes: Int
    ) {
        viewModelScope.launch {
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.addStudyLog(
                StudyLog(
                    subject = subject,
                    activityType = ActivityType.SELF_STUDY.name,
                    title = title.ifBlank { "Tự học $subject" },
                    scorePercent = scorePercent.toLong().coerceIn(0L, 100L),
                    durationMinutes = durationMinutes.toLong().coerceIn(1L, 300L),
                    dateKey = todayKey
                )
            ).onSuccess {
                _aiState.update { it.copy(bannerMessage = "Đã ghi nhận $durationMinutes phút tự học môn $subject!") }
            }.onFailure { err ->
                _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể lưu nhật ký học.") }
            }
        }
    }

    fun sendTutorChatMessage(
        context: Context,
        userText: String,
        subjectTag: String,
        imageUri: Uri? = null
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() && imageUri == null) return
        val effectivePrompt = trimmed.ifBlank { "Thầy/Cô giúp em xem và hướng dẫn giải bài trong ảnh này nhé!" }

        viewModelScope.launch {
            val historySnapshot = (chatMessagesState.value as? UiState.Success)?.data.orEmpty()
            val goal = (profileState.value as? UiState.Success)?.data?.targetGoal ?: "Học tốt Lớp 6"

            val displayText = if (imageUri != null) "[Đã gửi ảnh bài tập] $effectivePrompt" else effectivePrompt
            repository.addChatMessage(sender = "USER", subjectTag = subjectTag, text = displayText)

            _aiState.update {
                it.copy(
                    isTutorStreaming = true,
                    streamingTutorReply = "",
                    errorMessage = null
                )
            }

            try {
                val bitmap: Bitmap? = imageUri?.let { BitmapLoader.loadScaledBitmap(context, it) }
                var latestText = ""
                aiRepository.streamTutorReply(
                    history = historySnapshot,
                    userMessage = effectivePrompt,
                    subjectTag = subjectTag,
                    studentGoal = goal,
                    imageBitmap = bitmap
                ).collect { partial ->
                    latestText = partial
                    _aiState.update { it.copy(streamingTutorReply = partial) }
                }

                if (latestText.isNotBlank()) {
                    repository.addChatMessage(sender = "TUTOR", subjectTag = subjectTag, text = latestText)
                }
                _aiState.update {
                    it.copy(isTutorStreaming = false, streamingTutorReply = null)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isTutorStreaming = false,
                        streamingTutorReply = null,
                        errorMessage = e.localizedMessage ?: "Gia sư AI hiện không phản hồi."
                    )
                }
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory()
                .onSuccess {
                    _aiState.update { it.copy(bannerMessage = "Đã làm mới cuộc trò chuyện với Gia sư AI.") }
                }
        }
    }

    fun updateProfileAndGoal(
        context: Context,
        displayName: String,
        targetGoal: String,
        weeklyTargetMinutes: Long,
        reminderEnabled: Boolean,
        reminderHour: Long,
        reminderMinute: Long
    ) {
        viewModelScope.launch {
            repository.updateProfile(
                displayName = displayName,
                targetGoal = targetGoal,
                weeklyTargetMinutes = weeklyTargetMinutes,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute
            ).onSuccess {
                HomeworkReminderScheduler.scheduleDailyStudyReminder(
                    context = context,
                    enabled = reminderEnabled,
                    hour = reminderHour.toInt(),
                    minute = reminderMinute.toInt()
                )
                _aiState.update { it.copy(bannerMessage = "Đã cập nhật mục tiêu học tập & lịch nhắc hằng ngày!") }
            }.onFailure { err ->
                _aiState.update { it.copy(errorMessage = err.localizedMessage ?: "Không thể cập nhật hồ sơ.") }
            }
        }
    }
}
