package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Recommend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DifficultyLevel
import com.example.model.Grade6Subjects
import com.example.model.MaterialType
import com.example.model.StudentProfile
import com.example.model.StudyMaterial
import com.example.model.UiState
import com.example.ui.components.EmptyStudyIllustrationCard
import com.example.ui.components.subjectAccentColor

@Composable
fun StudyMaterialsScreen(
    profileState: UiState<StudentProfile?>,
    materialsState: UiState<List<StudyMaterial>>,
    isRecommending: Boolean,
    isGenerating: Boolean,
    onRecommendMaterials: () -> Unit,
    onGenerateMaterial: (subject: String, topic: String, type: MaterialType, difficulty: DifficultyLevel) -> Unit,
    onSubmitQuizResult: (material: StudyMaterial, scorePercent: Int) -> Unit,
    onMarkLectureRead: (material: StudyMaterial) -> Unit,
    onDeleteMaterial: (String) -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val materials = (materialsState as? UiState.Success)?.data.orEmpty()

    var filterIndex by rememberSaveable { mutableIntStateOf(0) } // 0=All, 1=LECTURE, 2=QUIZ, 3=RESOURCE
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var activeMaterialId by rememberSaveable { mutableStateOf<String?>(null) }

    val activeMaterial = materials.firstOrNull { it.id == activeMaterialId }
    if (activeMaterial != null) {
        BackHandler { activeMaterialId = null }
        if (MaterialType.safeFrom(activeMaterial.materialType) == MaterialType.QUIZ) {
            QuizPlayerView(
                material = activeMaterial,
                onBack = { activeMaterialId = null },
                onSubmitScore = { score ->
                    onSubmitQuizResult(activeMaterial, score)
                }
            )
        } else {
            LectureReaderView(
                material = activeMaterial,
                onBack = { activeMaterialId = null },
                onMarkRead = {
                    onMarkLectureRead(activeMaterial)
                    activeMaterialId = null
                }
            )
        }
        return
    }

    val filtered = when (filterIndex) {
        1 -> materials.filter { MaterialType.safeFrom(it.materialType) == MaterialType.LECTURE }
        2 -> materials.filter { MaterialType.safeFrom(it.materialType) == MaterialType.QUIZ }
        3 -> materials.filter { MaterialType.safeFrom(it.materialType) == MaterialType.RESOURCE }
        else -> materials
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // AI Goal & Synthesis Header
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Học theo mục tiêu của bạn",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = profile?.targetGoal ?: "Đạt học sinh Giỏi Lớp 6",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (isRecommending || isGenerating) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isRecommending) {
                                    "AI đang đề xuất tài liệu theo TKB & năng lực..."
                                } else {
                                    "AI đang tổng hợp bài giảng / đề ôn luyện..."
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("create_material_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tạo bài giảng / Đề")
                            }
                            OutlinedButton(
                                onClick = onRecommendMaterials,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("recommend_materials_button")
                            ) {
                                Icon(Icons.Rounded.Recommend, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Đề xuất tài liệu")
                            }
                        }
                    }
                }
            }
        }

        // Category filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(listOf("Tất cả", "Bài giảng", "Đề ôn luyện", "Tài liệu đề xuất")) { idx, label ->
                    FilterChip(
                        selected = filterIndex == idx,
                        onClick = { filterIndex = idx },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStudyIllustrationCard(
                    title = "Chưa có bài giảng hay đề ôn luyện",
                    subtitle = "Bấm \"Tạo bài giảng / Đề\" để AI thiết kế nội dung riêng theo mục tiêu, hoặc bấm \"Đề xuất tài liệu\" theo thời khoá biểu."
                )
            }
        } else {
            items(filtered, key = { it.id }) { mat ->
                val accent = subjectAccentColor(mat.subject)
                val type = MaterialType.safeFrom(mat.materialType)
                val diff = DifficultyLevel.safeFrom(mat.difficulty)
                val icon = when (type) {
                    MaterialType.LECTURE -> Icons.Rounded.MenuBook
                    MaterialType.QUIZ -> Icons.Rounded.Quiz
                    MaterialType.RESOURCE -> Icons.Rounded.Book
                }

                Card(
                    onClick = { activeMaterialId = mat.id },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = type.labelVi,
                                    tint = accent
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    color = accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "${mat.subject} • ${type.labelVi}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = diff.labelVi,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = mat.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (mat.summary.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = mat.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (type == MaterialType.QUIZ && mat.lastScorePercent >= 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Điểm gần nhất: ${mat.lastScorePercent}/100 (${mat.quizQuestions.size} câu)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteMaterial(mat.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Xoá tài liệu",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var subject by remember { mutableStateOf(Grade6Subjects.coreSubjects.first()) }
        var topic by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(MaterialType.LECTURE) }
        var difficulty by remember { mutableStateOf(DifficultyLevel.KHA) }

        val topicHint = when (subject) {
            "Toán" -> "Phép tính với phân số / Số nguyên"
            "Ngữ văn" -> "Truyện truyền thuyết / Lập dàn ý tả cảnh"
            "Tiếng Anh" -> "Thì hiện tại đơn & từ vựng My New School"
            "Khoa học tự nhiên" -> "Tế bào - đơn vị cơ bản của sự sống"
            else -> "Trọng tâm ôn tập chương mới"
        }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Thiết kế nội dung theo mục tiêu") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Loại nội dung:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == MaterialType.LECTURE,
                            onClick = { type = MaterialType.LECTURE },
                            label = { Text("Bài giảng") }
                        )
                        FilterChip(
                            selected = type == MaterialType.QUIZ,
                            onClick = { type = MaterialType.QUIZ },
                            label = { Text("Đề ôn luyện") }
                        )
                    }
                    Text("Môn học:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Grade6Subjects.coreSubjects) { subj ->
                            FilterChip(
                                selected = subject == subj,
                                onClick = { subject = subj },
                                label = { Text(subj) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Chủ đề cần học / ôn tập *") },
                        placeholder = { Text(topicHint) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { topic = topicHint }) {
                        Text("Dùng gợi ý: $topicHint", style = MaterialTheme.typography.labelMedium)
                    }
                    Text("Mức độ:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DifficultyLevel.entries.forEach { d ->
                            FilterChip(
                                selected = difficulty == d,
                                onClick = { difficulty = d },
                                label = { Text(d.labelVi) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateDialog = false
                        onGenerateMaterial(subject, topic.trim(), type, difficulty)
                    },
                    enabled = topic.isNotBlank()
                ) {
                    Text("Tạo ngay")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Huỷ") }
            }
        )
    }
}

@Composable
private fun LectureReaderView(
    material: StudyMaterial,
    onBack: () -> Unit,
    onMarkRead: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = material.subject,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = material.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (material.summary.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = material.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            Text(
                text = material.contentBody.ifBlank { "Không có nội dung chi tiết." },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onMarkRead,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Đánh dấu đã học xong (+15 phút)")
            }
        }
    }
}

@Composable
private fun QuizPlayerView(
    material: StudyMaterial,
    onBack: () -> Unit,
    onSubmitScore: (Int) -> Unit
) {
    val questions = material.quizQuestions
    val selectedAnswers = remember(material.id) { mutableStateMapOf<Int, Int>() }
    var submitted by remember(material.id) { mutableStateOf(false) }

    val correctCount = questions.indices.count { idx ->
        selectedAnswers[idx] == questions[idx].correctIndex.toInt()
    }
    val scorePercent = if (questions.isNotEmpty()) (correctCount * 100 / questions.size) else 0

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Đề ôn luyện • ${material.subject}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = material.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (submitted) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Kết quả: $correctCount/${questions.size} câu đúng ($scorePercent/100 điểm)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Điểm năng lực môn ${material.subject} đã được cập nhật vào biểu đồ của bạn!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            items(questions.indices.toList()) { qIdx ->
                val q = questions[qIdx]
                val chosen = selectedAnswers[qIdx]
                val correct = q.correctIndex.toInt()
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Câu ${qIdx + 1}: ${q.question}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        q.options.forEachIndexed { optIdx, optionText ->
                            val isSelected = chosen == optIdx
                            val bg = when {
                                !submitted && isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                submitted && optIdx == correct -> MaterialTheme.colorScheme.primaryContainer
                                submitted && isSelected && optIdx != correct -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            }
                            Surface(
                                onClick = { if (!submitted) selectedAnswers[qIdx] = optIdx },
                                color = bg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { if (!submitted) selectedAnswers[qIdx] = optIdx }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = optionText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                        if (submitted && q.explanation.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Giải thích: ${q.explanation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item {
                if (!submitted) {
                    Button(
                        onClick = {
                            submitted = true
                            onSubmitScore(scorePercent)
                        },
                        enabled = selectedAnswers.size == questions.size && questions.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Nộp bài & Chấm điểm")
                    }
                } else {
                    OutlinedButton(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text("Quay lại danh sách")
                    }
                }
            }
        }
    }
}
