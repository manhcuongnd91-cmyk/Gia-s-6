package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.DailyStudyBar
import com.example.model.Grade6Subjects
import com.example.model.StudentProfile
import com.example.model.StudyLog
import com.example.model.SubjectCompetency
import com.example.model.UiState
import com.example.ui.components.SubjectCompetencyRadarChart
import com.example.ui.components.WeeklyStudyBarChart
import com.example.ui.components.subjectAccentColor

@Composable
fun ProgressAndProfileScreen(
    profileState: UiState<StudentProfile?>,
    studyLogsState: UiState<List<StudyLog>>,
    competencies: List<SubjectCompetency>,
    weeklyBars: List<DailyStudyBar>,
    onLogStudySession: (subject: String, title: String, scorePercent: Int, durationMinutes: Int) -> Unit,
    onUpdateProfile: (
        displayName: String,
        targetGoal: String,
        weeklyTargetMinutes: Long,
        reminderEnabled: Boolean,
        reminderHour: Long,
        reminderMinute: Long
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val profile = (profileState as? UiState.Success)?.data
    val logs = (studyLogsState as? UiState.Success)?.data.orEmpty()

    var showLogDialog by rememberSaveable { mutableStateOf(false) }
    var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }

    val averageCompetency = if (competencies.isNotEmpty()) {
        competencies.map { it.scorePercent }.average().toInt()
    } else 65
    val totalMinutes = logs.sumOf { it.durationMinutes.toInt() }
    val weeklyTarget = (profile?.weeklyTargetMinutes ?: 360L).toInt()
    val dailyTarget = (weeklyTarget / 7).coerceAtLeast(30)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Summary Metrics Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricSummaryCard(
                    label = "Năng lực chung",
                    value = "$averageCompetency%",
                    subtitle = "Trung bình 6 môn",
                    modifier = Modifier.weight(1f)
                )
                MetricSummaryCard(
                    label = "Tổng tự học",
                    value = "${totalMinutes}p",
                    subtitle = "${logs.size} hoạt động",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2. Radar Competency Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Biểu đồ đánh giá năng lực",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tổng hợp tự động từ kết quả bài ôn luyện, bài tập về nhà và buổi tự học.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SubjectCompetencyRadarChart(
                        competencies = competencies,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 3. Weekly Study Progress Bar Chart
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Tiến độ 7 ngày gần đây",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        TextButton(
                            onClick = { showLogDialog = true },
                            modifier = Modifier.testTag("log_study_button")
                        ) {
                            Icon(Icons.Rounded.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ghi nhận")
                        }
                    }
                    Text(
                        text = "Đường nét đứt là mục tiêu tự học ~$dailyTarget phút/ngày.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    WeeklyStudyBarChart(
                        bars = weeklyBars,
                        dailyTargetMinutes = dailyTarget
                    )
                }
            }
        }

        // 4. Subject Mastery Breakdown
        item {
            Text(
                text = "Chi tiết theo môn học Lớp 6",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(competencies, key = { it.subject }) { item ->
            val accent = subjectAccentColor(item.subject)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = item.subject,
                            style = MaterialTheme.typography.titleSmall,
                            color = accent
                        )
                        Text(
                            text = "${item.scorePercent}% • ${item.totalMinutes} phút",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (item.scorePercent / 100f).coerceIn(0f, 1f) },
                        color = accent,
                        trackColor = accent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        // 5. Profile, Goal & Reminder Settings
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mục tiêu & Nhắc nhở học tập",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(
                            onClick = { showEditProfileDialog = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Chỉnh sửa")
                        }
                    }
                    Text(
                        text = "Học sinh: ${profile?.displayName ?: "Học sinh Lớp 6"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Mục tiêu: ${profile?.targetGoal ?: "Đạt học sinh Giỏi"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Mục tiêu tuần: ${profile?.weeklyTargetMinutes ?: 360} phút • Nhắc hằng ngày: " +
                            if (profile?.reminderEnabled == true) {
                                "%02d:%02d".format(profile.reminderHour, profile.reminderMinute)
                            } else "Đang tắt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Đăng xuất tài khoản")
                    }
                }
            }
        }
    }

    if (showLogDialog) {
        var subject by remember { mutableStateOf(Grade6Subjects.coreSubjects.first()) }
        var title by remember { mutableStateOf("") }
        var duration by remember { mutableStateOf("30") }
        var score by remember { mutableStateOf("85") }

        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            title = { Text("Ghi nhận buổi tự học") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nội dung đã học") },
                        placeholder = { Text("VD: Làm bài tập nâng cao phân số") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = duration,
                            onValueChange = { duration = it.filter(Char::isDigit) },
                            label = { Text("Số phút") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = score,
                            onValueChange = { score = it.filter(Char::isDigit) },
                            label = { Text("Tự đánh giá (0-100)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showLogDialog = false
                    onLogStudySession(
                        subject,
                        title.trim(),
                        score.toIntOrNull()?.coerceIn(0, 100) ?: 85,
                        duration.toIntOrNull()?.coerceIn(5, 300) ?: 30
                    )
                }) {
                    Text("Lưu nhật ký")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogDialog = false }) { Text("Huỷ") }
            }
        )
    }

    if (showEditProfileDialog) {
        var name by remember { mutableStateOf(profile?.displayName ?: "Học sinh Lớp 6") }
        var goal by remember { mutableStateOf(profile?.targetGoal ?: "Đạt học sinh Giỏi & vững Toán - Tiếng Anh") }
        var weeklyMins by remember { mutableStateOf((profile?.weeklyTargetMinutes ?: 360L).toString()) }
        var reminderOn by remember { mutableStateOf(profile?.reminderEnabled ?: true) }
        var hour by remember { mutableStateOf((profile?.reminderHour ?: 19L).toString()) }
        var minute by remember { mutableStateOf((profile?.reminderMinute ?: 30L).toString()) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Cập nhật mục tiêu & lịch nhắc") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Tên học sinh") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = goal,
                        onValueChange = { goal = it },
                        label = { Text("Mục tiêu học tập Lớp 6") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = weeklyMins,
                        onValueChange = { weeklyMins = it.filter(Char::isDigit) },
                        label = { Text("Mục tiêu tự học mỗi tuần (phút)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Nhắc học buổi tối hằng ngày")
                        Switch(checked = reminderOn, onCheckedChange = { reminderOn = it })
                    }
                    if (reminderOn) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hour,
                                onValueChange = { hour = it.filter(Char::isDigit) },
                                label = { Text("Giờ (0-23)") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = minute,
                                onValueChange = { minute = it.filter(Char::isDigit) },
                                label = { Text("Phút (0-59)") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showEditProfileDialog = false
                    onUpdateProfile(
                        name,
                        goal,
                        weeklyMins.toLongOrNull()?.coerceIn(30L, 2400L) ?: 360L,
                        reminderOn,
                        hour.toLongOrNull()?.coerceIn(0L, 23L) ?: 19L,
                        minute.toLongOrNull()?.coerceIn(0L, 59L) ?: 30L
                    )
                }) {
                    Text("Lưu thay đổi")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Huỷ") }
            }
        )
    }
}

@Composable
private fun MetricSummaryCard(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
        }
    }
}
