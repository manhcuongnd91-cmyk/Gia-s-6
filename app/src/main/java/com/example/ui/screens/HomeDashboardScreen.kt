package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DailyStudyBar
import com.example.model.Grade6Subjects
import com.example.model.HomeworkPriority
import com.example.model.HomeworkTask
import com.example.model.StudentProfile
import com.example.model.SubjectCompetency
import com.example.model.TimetableSlot
import com.example.model.UiState
import com.example.ui.components.EmptyStudyIllustrationCard
import com.example.ui.components.subjectAccentColor
import java.util.Calendar

@Composable
fun HomeDashboardScreen(
    profileState: UiState<StudentProfile?>,
    timetableState: UiState<List<TimetableSlot>>,
    homeworkState: UiState<List<HomeworkTask>>,
    competencies: List<SubjectCompetency>,
    weeklyBars: List<DailyStudyBar>,
    onToggleHomework: (HomeworkTask) -> Unit,
    onNavigateToSchedule: () -> Unit,
    onNavigateToTutor: () -> Unit,
    onNavigateToLearn: () -> Unit,
    onNavigateToProgress: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val timetable = (timetableState as? UiState.Success)?.data.orEmpty()
    val homeworks = (homeworkState as? UiState.Success)?.data.orEmpty()

    val cal = Calendar.getInstance()
    val androidDow = cal.get(Calendar.DAY_OF_WEEK)
    val todayDow = if (androidDow == Calendar.SUNDAY) 8 else androidDow
    val tomorrowDow = if (todayDow == 8) 2 else todayDow + 1

    val todaySlots = timetable.filter { it.dayOfWeek.toInt() == todayDow }
    val tomorrowSlots = timetable.filter { it.dayOfWeek.toInt() == tomorrowDow }
    val pendingHomeworks = homeworks.filter { !it.completed }
    val weeklyMinutes = weeklyBars.sumOf { it.minutes }
    val targetWeekly = (profile?.weeklyTargetMinutes ?: 360L).toInt().coerceAtLeast(30)
    val progressRatio = (weeklyMinutes.toFloat() / targetWeekly.toFloat()).coerceIn(0f, 1f)
    val weakestSubject = competencies.minByOrNull { it.scorePercent }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Student Greeting & Goal Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Text(
                            text = "Xin chào, ${profile?.displayName ?: "Bạn học Lớp 6"}!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = profile?.targetGoal ?: "Đạt học sinh Giỏi Lớp 6",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Tiến độ tự học tuần này",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Text(
                                        text = "$weeklyMinutes / $targetWeekly phút",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progressRatio },
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Quick Actions Row (Tutor 24/7, Upload Timetable, Quiz/Lecture)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.SmartToy,
                    label = "Hỏi Gia sư 24/7",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = onNavigateToTutor,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_tutor")
                )
                QuickActionTile(
                    icon = Icons.Rounded.CalendarMonth,
                    label = "Thời khoá biểu",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onNavigateToSchedule,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_schedule")
                )
                QuickActionTile(
                    icon = Icons.Rounded.MenuBook,
                    label = "Bài giảng & Đề",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    onClick = onNavigateToLearn,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_learn")
                )
            }
        }

        // 3. Homework Reminders Section
        item {
            SectionHeader(
                title = "Nhắc nhở bài tập về nhà (${pendingHomeworks.size})",
                actionText = "Quản lý",
                onAction = onNavigateToSchedule
            )
        }

        if (homeworkState is UiState.Loading) {
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }
            }
        } else if (pendingHomeworks.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Không còn bài tập tồn đọng!",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Bạn có thể thêm bài tập mới hoặc làm 1 đề ôn luyện để tăng điểm năng lực.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(pendingHomeworks.take(4), key = { it.id }) { task ->
                val accent = subjectAccentColor(task.subject)
                val priority = HomeworkPriority.safeFrom(task.priority)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleHomework(task) }) {
                            Icon(
                                imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Đánh dấu hoàn thành ${task.title}",
                                tint = if (task.completed) MaterialTheme.colorScheme.primary else accent
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = task.subject,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                if (priority == HomeworkPriority.HIGH) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = priority.labelVi,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Hạn: ${task.dueDateLabel} • ~${task.estimatedMinutes} phút",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 4. Today & Tomorrow Timetable Sync
        item {
            SectionHeader(
                title = "Thời khoá biểu (${Grade6Subjects.dayName(todayDow)} & Ngày mai)",
                actionText = "Xem cả tuần",
                onAction = onNavigateToSchedule
            )
        }

        if (timetable.isEmpty()) {
            item {
                EmptyStudyIllustrationCard(
                    title = "Chưa có Thời khoá biểu Lớp 6",
                    subtitle = "Tải ảnh thời khoá biểu của bạn lên để Gia sư AI tự sắp xếp lịch học và nhắc chuẩn bị bài.",
                    action = {
                        Button(onClick = onNavigateToSchedule) {
                            Text("Tải lên Thời khoá biểu")
                        }
                    }
                )
            }
        } else {
            val previewList = if (todaySlots.isNotEmpty()) todaySlots else tomorrowSlots
            val headerDayLabel = if (todaySlots.isNotEmpty()) {
                "Hôm nay (${Grade6Subjects.dayName(todayDow)})"
            } else {
                "Ngày mai (${Grade6Subjects.dayName(tomorrowDow)})"
            }
            item {
                Text(
                    text = headerDayLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(previewList, key = { it.id }) { slot ->
                        val accent = subjectAccentColor(slot.subject)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.width(168.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "Tiết ${slot.period} • ${slot.startTime}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = slot.subject,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (slot.topicNote.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = slot.topicNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Smart Evening Study Plan & Competency Nudge
        item {
            val tomorrowSubjects = tomorrowSlots.map { it.subject }.distinct()
            val focusText = when {
                tomorrowSubjects.isNotEmpty() ->
                    "Ngày mai (${Grade6Subjects.dayName(tomorrowDow)}) có ${tomorrowSubjects.joinToString(", ")}. Hãy dành 30 phút tối nay ôn lại kiến thức trọng tâm nhé!"
                weakestSubject != null ->
                    "Môn ${weakestSubject.subject} hiện đạt ${weakestSubject.scorePercent}%. Làm 1 đề ôn luyện ngắn sẽ giúp bạn cải thiện nhanh chóng!"
                else ->
                    "Hãy thử tạo 1 bài giảng tóm tắt hoặc đề ôn luyện theo mục tiêu Lớp 6 của bạn."
            }
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Gợi ý buổi học tối nay",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = focusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(onClick = onNavigateToLearn) {
                            Text("Đề xuất bài học")
                        }
                        FilledTonalButton(onClick = onNavigateToProgress) {
                            Text("Xem biểu đồ năng lực")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = containerColor,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.height(88.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Surface(
            onClick = onAction,
            color = MaterialTheme.colorScheme.transparentOrSoft(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.material3.ColorScheme.transparentOrSoft() =
    primaryContainer.copy(alpha = 0.35f)
