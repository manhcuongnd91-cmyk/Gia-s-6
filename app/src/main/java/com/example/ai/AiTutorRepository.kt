package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.ChatMessage
import com.example.model.DifficultyLevel
import com.example.model.HomeworkPriority
import com.example.model.HomeworkTask
import com.example.model.MaterialType
import com.example.model.ParsedTimetableResult
import com.example.model.QuizQuestion
import com.example.model.StudyMaterial
import com.example.model.TimetableSlot
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiTutorRepository"
private const val MODEL_DEFAULT = "gemini-3.8-flash"
private const val AI_TIMEOUT_MS = 60_000L

class AiTutorRepository {

    private val timetableSchema = Schema.obj(
        properties = mapOf(
            "organizerNote" to Schema.string(description = "Lời khuyên sắp xếp lịch tự học theo thời khoá biểu bằng tiếng Việt"),
            "slots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "dayOfWeek" to Schema.integer(description = "Thứ trong tuần từ 2 đến 8 (8 là Chủ nhật)"),
                        "period" to Schema.integer(description = "Số thứ tự tiết học trong ngày từ 1 đến 10"),
                        "startTime" to Schema.string(description = "Giờ bắt đầu dạng HH:mm, ví dụ 07:30"),
                        "endTime" to Schema.string(description = "Giờ kết thúc dạng HH:mm, ví dụ 08:15"),
                        "subject" to Schema.string(description = "Tên môn học lớp 6 chuẩn chương trình Việt Nam"),
                        "topicNote" to Schema.string(description = "Ghi chú chuẩn bị bài hoặc buổi học")
                    )
                ),
                description = "Danh sách các tiết học trích xuất từ thời khoá biểu"
            ),
            "suggestedHomeworks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "subject" to Schema.string(description = "Tên môn học cần chuẩn bị"),
                        "title" to Schema.string(description = "Tiêu đề bài tập/chuẩn bị bài phù hợp lớp 6"),
                        "description" to Schema.string(description = "Hướng dẫn ngắn cách chuẩn bị trước buổi học"),
                        "estimatedMinutes" to Schema.integer(description = "Thời gian ước tính (phút)"),
                        "priority" to Schema.enumeration(
                            values = listOf("HIGH", "MEDIUM", "LOW"),
                            description = "Mức độ ưu tiên"
                        )
                    )
                ),
                description = "Gợi ý tối đa 3 việc chuẩn bị bài / bài tập theo thời khoá biểu"
            )
        )
    )

    private val recommendationsSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "subject" to Schema.string(description = "Môn học lớp 6"),
                        "title" to Schema.string(description = "Tiêu đề tài liệu học tập đề xuất"),
                        "summary" to Schema.string(description = "Lý do đề xuất và tóm tắt nội dung chính"),
                        "contentBody" to Schema.string(description = "Nội dung kiến thức trọng tâm, công thức/từ vựng và mẹo tự học chi tiết cho học sinh lớp 6"),
                        "difficulty" to Schema.enumeration(
                            values = listOf("CO_BAN", "KHA", "NANG_CAO"),
                            description = "Mức độ phù hợp"
                        )
                    )
                ),
                description = "Đúng 3 tài liệu học tập được đề xuất riêng cho học sinh"
            )
        )
    )

    private val lectureSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Tiêu đề bài giảng sinh động cho học sinh lớp 6"),
            "summary" to Schema.string(description = "Tóm tắt mục tiêu đạt được sau bài giảng"),
            "contentBody" to Schema.string(description = "Nội dung bài giảng đầy đủ gồm: 1. Mục tiêu, 2. Kiến thức trọng tâm dễ hiểu, 3. Ví dụ minh hoạ từng bước, 4. Mẹo ghi nhớ nhanh, 5. Lưu ý lỗi hay gặp")
        )
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Tiêu đề đề ôn luyện lớp 6"),
            "summary" to Schema.string(description = "Mô tả phạm vi kiến thức và mục tiêu điểm số"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Câu hỏi trắc nghiệm rõ ràng cho học sinh lớp 6"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Đúng 4 đáp án lựa chọn"
                        ),
                        "correctIndex" to Schema.integer(description = "Chỉ số đáp án đúng từ 0 đến 3"),
                        "explanation" to Schema.string(description = "Giải thích từng bước dễ hiểu vì sao đáp án này đúng")
                    )
                ),
                description = "Danh sách 5 câu hỏi trắc nghiệm chuẩn lớp 6"
            )
        )
    )

    private val timetableModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_DEFAULT,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = timetableSchema
            }
        )
    }

    private val recommendationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_DEFAULT,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = recommendationsSchema
            }
        )
    }

    private val lectureModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_DEFAULT,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = lectureSchema
            }
        )
    }

    private val quizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_DEFAULT,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
            }
        )
    }

    private val tutorChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_DEFAULT,
            systemInstruction = content {
                text(
                    "Bạn là Gia Sư Cú Mèo thân thiện, kiên nhẫn dành riêng cho học sinh Lớp 6 tại Việt Nam (chương trình GDPT 2018). " +
                        "Hãy giải thích bằng tiếng Việt rõ ràng, gần gũi, chia từng bước nhỏ dễ hiểu, khuyến khích học sinh tư duy thay vì chỉ đưa đáp án cuối. " +
                        "Khi học sinh gửi ảnh bài tập, hãy đọc kỹ đề bài trong ảnh, chỉ ra công thức/ngữ pháp liên quan và hướng dẫn giải chi tiết từng bước."
                )
            }
        )
    }

    suspend fun parseTimetableFromImage(bitmap: Bitmap): ParsedTimetableResult {
        return try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                timetableModel.generateContent(
                    content {
                        image(bitmap)
                        text(
                            "Hãy đọc ảnh thời khoá biểu lớp 6 này và trích xuất toàn bộ các tiết học theo từng thứ (dayOfWeek: 2=Thứ 2 .. 8=Chủ nhật, period: 1..10). " +
                                "Nếu ảnh không ghi giờ cụ thể, hãy điền giờ học phổ thông hợp lý (tiết 1: 07:30-08:15, tiết 2: 08:25-09:10, ...). " +
                                "Đồng thời đề xuất tối đa 3 việc chuẩn bị bài / bài tập về nhà thông minh và viết 1 lời khuyên sắp xếp lịch tự học."
                        )
                    }
                )
            }
            val jsonText = response.text ?: throw IllegalStateException("AI không trả về dữ liệu thời khoá biểu.")
            parseTimetableJson(jsonText)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Timetable image parse timed out", e)
            throw IllegalStateException("Quá thời gian xử lý ảnh thời khoá biểu (60 giây). Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Timetable image parse failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Không thể phân tích ảnh thời khoá biểu.")
        }
    }

    suspend fun parseTimetableFromText(rawText: String): ParsedTimetableResult {
        return try {
            val response = withTimeout(AI_TIMEOUT_MS) {
                timetableModel.generateContent(
                    "Hãy phân tích và sắp xếp nội dung thời khoá biểu lớp 6 sau thành lịch học chuẩn theo từng thứ (dayOfWeek: 2..8) và tiết học (period: 1..10), kèm tối đa 3 gợi ý chuẩn bị bài:\n\n$rawText"
                )
            }
            val jsonText = response.text ?: throw IllegalStateException("AI không trả về dữ liệu thời khoá biểu.")
            parseTimetableJson(jsonText)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Timetable text parse timed out", e)
            throw IllegalStateException("Quá thời gian sắp xếp thời khoá biểu. Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Timetable text parse failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Không thể sắp xếp thời khoá biểu.")
        }
    }

    private fun parseTimetableJson(jsonText: String): ParsedTimetableResult {
        val root = JSONObject(jsonText)
        val note = root.optString("organizerNote", "Đã sắp xếp thời khoá biểu khoa học theo từng ngày học.")
        val slotsArray = root.optJSONArray("slots")
        val slots = buildList {
            if (slotsArray != null) {
                for (i in 0 until slotsArray.length()) {
                    val obj = slotsArray.optJSONObject(i) ?: continue
                    add(
                        TimetableSlot(
                            dayOfWeek = obj.optLong("dayOfWeek", 2L).coerceIn(2L, 8L),
                            period = obj.optLong("period", (i + 1).toLong()).coerceIn(1L, 12L),
                            startTime = obj.optString("startTime", "07:30").ifBlank { "07:30" }.take(10),
                            endTime = obj.optString("endTime", "08:15").ifBlank { "08:15" }.take(10),
                            subject = obj.optString("subject", "Toán").ifBlank { "Toán" }.take(60),
                            topicNote = obj.optString("topicNote", "").take(200)
                        )
                    )
                }
            }
        }
        val hwArray = root.optJSONArray("suggestedHomeworks")
        val now = System.currentTimeMillis()
        val suggestions = buildList {
            if (hwArray != null) {
                for (i in 0 until hwArray.length()) {
                    val obj = hwArray.optJSONObject(i) ?: continue
                    add(
                        HomeworkTask(
                            subject = obj.optString("subject", "Toán").ifBlank { "Toán" }.take(60),
                            title = obj.optString("title", "Chuẩn bị bài theo TKB").ifBlank { "Chuẩn bị bài" }.take(120),
                            description = obj.optString("description", "").take(500),
                            dueDateLabel = "Tối nay, 19:30",
                            dueEpochMs = now + 4 * 60 * 60 * 1000L,
                            priority = HomeworkPriority.safeFrom(obj.optString("priority", "MEDIUM")).name,
                            completed = false,
                            reminderScheduled = true,
                            estimatedMinutes = obj.optLong("estimatedMinutes", 25L).coerceIn(5L, 180L)
                        )
                    )
                }
            }
        }
        return ParsedTimetableResult(
            slots = slots,
            suggestedHomeworks = suggestions,
            organizerNote = note
        )
    }

    suspend fun recommendStudyMaterials(
        targetGoal: String,
        upcomingSubjects: List<String>,
        weakSubjects: List<String>,
        pendingHomeworkTitles: List<String>
    ): List<StudyMaterial> {
        return try {
            val prompt = buildString {
                appendLine("Bạn là gia sư cá nhân cho học sinh Lớp 6 (chương trình GDPT 2018 Việt Nam).")
                appendLine("Mục tiêu học tập của học sinh: $targetGoal")
                appendLine("Các môn sắp học theo thời khoá biểu: ${upcomingSubjects.ifEmpty { listOf("Toán", "Ngữ văn", "Tiếng Anh") }.joinToString(", ")}")
                appendLine("Các môn cần cải thiện điểm năng lực: ${weakSubjects.ifEmpty { listOf("Toán", "Khoa học tự nhiên") }.joinToString(", ")}")
                if (pendingHomeworkTitles.isNotEmpty()) {
                    appendLine("Bài tập về nhà đang chờ: ${pendingHomeworkTitles.take(5).joinToString("; ")}")
                }
                appendLine("Hãy đề xuất 3 tài liệu học tập ngắn gọn, thiết thực, đúng trọng tâm để giúp học sinh chuẩn bị bài và đạt mục tiêu.")
            }
            val response = withTimeout(AI_TIMEOUT_MS) {
                recommendationModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("AI không trả về tài liệu đề xuất.")
            val root = JSONObject(jsonText)
            val arr = root.optJSONArray("items") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        StudyMaterial(
                            subject = obj.optString("subject", "Toán").ifBlank { "Toán" }.take(60),
                            materialType = MaterialType.RESOURCE.name,
                            title = obj.optString("title", "Tài liệu ôn tập Lớp 6").take(140),
                            summary = obj.optString("summary", "").take(500),
                            contentBody = obj.optString("contentBody", "").take(20000),
                            quizQuestions = emptyList(),
                            difficulty = DifficultyLevel.safeFrom(obj.optString("difficulty", "CO_BAN")).name,
                            targetGoalTag = targetGoal.take(120),
                            lastScorePercent = -1L
                        )
                    )
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Recommend materials timed out", e)
            throw IllegalStateException("Quá thời gian đề xuất tài liệu. Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Recommend materials failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Không thể đề xuất tài liệu học tập.")
        }
    }

    suspend fun generateLecture(
        subject: String,
        topic: String,
        difficulty: DifficultyLevel,
        targetGoal: String
    ): StudyMaterial {
        return try {
            val prompt = """
                Hãy tổng hợp và thiết kế 1 bài giảng chi tiết cho học sinh Lớp 6 (chương trình GDPT 2018 Việt Nam).
                - Môn học: $subject
                - Chủ đề: $topic
                - Mức độ: ${difficulty.labelVi}
                - Mục tiêu học sinh: $targetGoal
                Trình bày sinh động, chia mục rõ ràng (Mục tiêu bài học, Kiến thức cốt lõi, Ví dụ mẫu giải từng bước, Mẹo ghi nhớ, Lỗi cần tránh).
            """.trimIndent()
            val response = withTimeout(AI_TIMEOUT_MS) {
                lectureModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("AI không trả về bài giảng.")
            val obj = JSONObject(jsonText)
            StudyMaterial(
                subject = subject.take(60),
                materialType = MaterialType.LECTURE.name,
                title = obj.optString("title", "Bài giảng: $topic").take(140),
                summary = obj.optString("summary", "").take(500),
                contentBody = obj.optString("contentBody", "").take(20000),
                quizQuestions = emptyList(),
                difficulty = difficulty.name,
                targetGoalTag = targetGoal.take(120),
                lastScorePercent = -1L
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Lecture generation timed out", e)
            throw IllegalStateException("Quá thời gian thiết kế bài giảng. Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Lecture generation failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Không thể tạo bài giảng.")
        }
    }

    suspend fun generatePracticeQuiz(
        subject: String,
        topic: String,
        difficulty: DifficultyLevel,
        targetGoal: String
    ): StudyMaterial {
        return try {
            val prompt = """
                Hãy biên soạn 1 đề ôn luyện trắc nghiệm gồm 5 câu hỏi chuẩn Lớp 6 (chương trình GDPT 2018 Việt Nam).
                - Môn học: $subject
                - Chủ đề: $topic
                - Mức độ: ${difficulty.labelVi}
                - Mục tiêu học sinh: $targetGoal
                Mỗi câu có đúng 4 đáp án và giải thích chi tiết từng bước để học sinh tự học hiệu quả.
            """.trimIndent()
            val response = withTimeout(AI_TIMEOUT_MS) {
                quizModel.generateContent(prompt)
            }
            val jsonText = response.text ?: throw IllegalStateException("AI không trả về đề ôn luyện.")
            val obj = JSONObject(jsonText)
            val qArray = obj.optJSONArray("questions")
            val questions = buildList {
                if (qArray != null) {
                    for (i in 0 until qArray.length()) {
                        val qObj = qArray.optJSONObject(i) ?: continue
                        val optArr = qObj.optJSONArray("options")
                        val options = buildList {
                            if (optArr != null) {
                                for (j in 0 until optArr.length()) {
                                    add(optArr.optString(j, "Đáp án ${j + 1}"))
                                }
                            }
                        }
                        if (options.size >= 2) {
                            add(
                                QuizQuestion(
                                    question = qObj.optString("question", "").take(500),
                                    options = options.take(4),
                                    correctIndex = qObj.optLong("correctIndex", 0L).coerceIn(0L, (options.size - 1).toLong()),
                                    explanation = qObj.optString("explanation", "").take(600)
                                )
                            )
                        }
                    }
                }
            }
            if (questions.isEmpty()) {
                throw IllegalStateException("Đề ôn luyện chưa có câu hỏi hợp lệ. Vui lòng thử lại.")
            }
            StudyMaterial(
                subject = subject.take(60),
                materialType = MaterialType.QUIZ.name,
                title = obj.optString("title", "Đề ôn luyện: $topic").take(140),
                summary = obj.optString("summary", "").take(500),
                contentBody = "",
                quizQuestions = questions,
                difficulty = difficulty.name,
                targetGoalTag = targetGoal.take(120),
                lastScorePercent = -1L
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Quiz generation timed out", e)
            throw IllegalStateException("Quá thời gian tạo đề ôn luyện. Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quiz generation failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Không thể tạo đề ôn luyện.")
        }
    }

    fun streamTutorReply(
        history: List<ChatMessage>,
        userMessage: String,
        subjectTag: String,
        studentGoal: String,
        imageBitmap: Bitmap? = null
    ): Flow<String> = flow {
        val recentHistory = history.takeLast(8).map { msg ->
            val role = if (msg.sender == "TUTOR") "model" else "user"
            content(role) { text(msg.text) }
        }
        val contextualPrompt = buildString {
            appendLine("[Ngữ cảnh: Học sinh Lớp 6 | Môn: $subjectTag | Mục tiêu: $studentGoal]")
            append(userMessage)
        }
        val userContent = content("user") {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            text(contextualPrompt)
        }
        val accumulated = StringBuilder()
        try {
            withTimeout(AI_TIMEOUT_MS) {
                val inputContents = recentHistory + userContent
                tutorChatModel.generateContentStream(inputContents).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Gia sư AI chưa trả về nội dung. Vui lòng thử lại.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Tutor chat streaming timed out", e)
            throw IllegalStateException("Kết nối Gia sư AI quá thời gian chờ. Vui lòng thử lại.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Tutor chat streaming failed", e)
            throw IllegalStateException(e.localizedMessage ?: "Không thể kết nối Gia sư AI.")
        }
    }
}
