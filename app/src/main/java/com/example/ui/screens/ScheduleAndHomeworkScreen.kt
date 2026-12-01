package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.Grade6Subjects
import com.example.model.HomeworkPriority
import com.example.model.HomeworkTask
import com.example.model.ParsedTimetableResult
import com.example.model.TimetableSlot
import com.example.model.UiState
import com.example.notifications.HomeworkReminderScheduler
import com.example.ui.components.EmptyStudyIllustrationCard
import com.example.ui.components.subjectAccentColor
import java.util.Calendar

@Composable
fun ScheduleAndHomeworkScreen(
    timetableState: UiState<List<TimetableSlot>>,
    homeworkState: UiState<List<HomeworkTask>>,
    isParsingTimetable: Boolean,
    parsedPreview: ParsedTimetableResult?,
    onParseTimetablePhoto: (android.net.Uri) -> Unit,
    onParseTimetableText: (String) -> Unit,
    onConfirmSaveParsedTimetable: (replaceExisting: Boolean, includeHomeworks: Boolean) -> Unit,
    onDismissParsedPreview: () -> Unit,
    onAddManualSlot: (day: Long, period: Long, start: String, end: String, subject: String, note: String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onAddHomework: (subject: String, title: String, desc: String, dueLabel: String, dueMs: Long, priority: String, reminder: Boolean, mins: Long) -> Unit,
    onToggleHomework: (HomeworkTask) -> Unit,
    onToggleReminder: (HomeworkTask) -> Unit,
    onDeleteHomework: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Timetable, 1 = Homework

    val cal = Calendar.getInstance()
    val androidDow = cal.get(Calendar.DAY_OF_WEEK)
    val todayDow = if (androidDow == Calendar.SUNDAY) 8 else androidDow
    var selectedDay by rememberSaveable { mutableIntStateOf(todayDow) }

    var showTextImportDialog by rememberSaveable { mutableStateOf(false) }
    var showAddSlotDialog by rememberSaveable { mutableStateOf(false) }
    var showAddHomeworkDialog by rememberSaveable { mutableStateOf(false) }
    var hwFilter by rememberSaveable { mutableIntStateOf(0) } // 0 = Pending, 1 = Completed, 2 = All

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) onParseTimetablePhoto(uri)
        }
    )

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                val pending = (homeworkState as? UiState.Success)?.data?.count { !it.completed } ?: 0
                HomeworkReminderScheduler.sendInstantTestReminder(context, pending)
            }
        }
    )

    val slots = (timetableState as? UiState.Success)?.data.orEmpty()
    val homeworks = (homeworkState as? UiState.Success)?.data.orEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_timetable")
                ) {
                    Text("Thời khoá biểu")
                }
                SegmentedButton(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_homework")
                ) {
                    val pendingCount = homeworks.count { !it.completed }
                    Text("Bài tập ($pendingCount)")
                }
            }

            if (selectedSubTab == 0) {
                // TIMETABLE VIEW
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            ),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Gửi Thời khoá biểu để AI tự sắp xếp",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Chọn ảnh chụp thời khoá biểu hoặc dán danh sách môn học, Gia sư AI sẽ tự xếp tiết và gợi ý chuẩn bị bài.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                if (isParsingTimetable) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("AI đang đọc và sắp xếp thời khoá biểu...")
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("upload_timetable_photo_button")
                                        ) {
                                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tải ảnh TKB")
                                        }
                                        OutlinedButton(
                                            onClick = { showTextImportDialog = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("import_timetable_text_button")
                                        ) {
                                            Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Nhập văn bản")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Day of week selector
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items((2..8).toList()) { dow ->
                                val count = slots.count { it.dayOfWeek.toInt() == dow }
                                FilterChip(
                                    selected = selectedDay == dow,
                                    onClick = { selectedDay = dow },
                                    label = {
                                        Text(
                                            if (count > 0) "${Grade6Subjects.shortDayName(dow)} ($count)"
                                            else Grade6Subjects.shortDayName(dow)
                                        )
                                    }
                                )
                            }
                        }
                    }

                    val daySlots = slots.filter { it.dayOfWeek.toInt() == selectedDay }
                        .sortedBy { it.period }

                    if (daySlots.isEmpty()) {
                        item {
                            EmptyStudyIllustrationCard(
                                title = "Chưa có tiết học cho ${Grade6Subjects.dayName(selectedDay)}",
                                subtitle = "Bạn có thể tải ảnh thời khoá biểu ở trên hoặc bấm nút + để thêm tiết học thủ công."
                            )
                        }
                    } else {
                        items(daySlots, key = { it.id }) { slot ->
                            val accent = subjectAccentColor(slot.subject)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(16.dp),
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
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "Tiết ${slot.period}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = slot.startTime,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = slot.subject,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${slot.startTime} - ${slot.endTime}" +
                                                if (slot.topicNote.isNotBlank()) " • ${slot.topicNote}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSlot(slot.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Xoá tiết ${slot.subject}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // HOMEWORK & REMINDERS VIEW
                val filteredHomeworks = when (hwFilter) {
                    0 -> homeworks.filter { !it.completed }
                    1 -> homeworks.filter { it.completed }
                    else -> homeworks
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            ),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Nhắc nhở bài tập tự động",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Gửi thông báo trước hạn nộp 2 giờ và lịch tự học buổi tối.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val pending = homeworks.count { !it.completed }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            HomeworkReminderScheduler.sendInstantTestReminder(context, pending)
                                        }
                                    }
                                ) {
                                    Text("Nhắc ngay")
                                }
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = hwFilter == 0,
                                onClick = { hwFilter = 0 },
                                label = { Text("Chưa xong (${homeworks.count { !it.completed }})") }
                            )
                            FilterChip(
                                selected = hwFilter == 1,
                                onClick = { hwFilter = 1 },
                                label = { Text("Đã xong (${homeworks.count { it.completed }})") }
                            )
                            FilterChip(
                                selected = hwFilter == 2,
                                onClick = { hwFilter = 2 },
                                label = { Text("Tất cả") }
                            )
                        }
                    }

                    if (filteredHomeworks.isEmpty()) {
                        item {
                            EmptyStudyIllustrationCard(
                                title = "Chưa có bài tập nào trong mục này",
                                subtitle = "Bấm nút + để thêm bài tập về nhà và đặt nhắc nhở thông minh."
                            )
                        }
                    } else {
                        items(filteredHomeworks, key = { it.id }) { task ->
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
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { onToggleHomework(task) }) {
                                        Icon(
                                            imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = "Hoàn thành bài tập ${task.title}",
                                            tint = if (task.completed) MaterialTheme.colorScheme.primary else accent
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = priority.labelVi,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                        )
                                        if (task.description.isNotBlank()) {
                                            Text(
                                                text = task.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Hạn: ${task.dueDateLabel} • ~${task.estimatedMinutes} phút",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { onToggleReminder(task) }) {
                                        Icon(
                                            imageVector = if (task.reminderScheduled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                                            contentDescription = "Bật/tắt nhắc nhở",
                                            tint = if (task.reminderScheduled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteHomework(task.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Xoá bài tập",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (selectedSubTab == 0) showAddSlotDialog = true else showAddHomeworkDialog = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag(if (selectedSubTab == 0) "add_slot_fab" else "add_homework_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (selectedSubTab == 0) "Thêm tiết học" else "Thêm bài tập về nhà"
            )
        }
    }

    // AI Text Timetable Import Dialog
    if (showTextImportDialog) {
        var rawText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTextImportDialog = false },
            title = { Text("Nhập Thời khoá biểu cho AI") },
            text = {
                Column {
                    Text(
                        text = "Ví dụ: Thứ 2 tiết 1 Toán, tiết 2 Văn, tiết 3 Tiếng Anh. Thứ 3 tiết 1 KHTN...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        label = { Text("Nội dung thời khoá biểu") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTextImportDialog = false
                        onParseTimetableText(rawText)
                    },
                    enabled = rawText.isNotBlank()
                ) {
                    Text("AI sắp xếp ngay")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextImportDialog = false }) { Text("Huỷ") }
            }
        )
    }

    // AI Parsed Timetable Preview Dialog
    if (parsedPreview != null) {
        var replaceExisting by remember { mutableStateOf(true) }
        var includeHomeworks by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = onDismissParsedPreview,
            title = { Text("Xác nhận Thời khoá biểu AI (${parsedPreview.slots.size} tiết)") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = parsedPreview.organizerNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    parsedPreview.slots.take(8).forEach { s ->
                        Text(
                            text = "• ${Grade6Subjects.dayName(s.dayOfWeek.toInt())} - Tiết ${s.period} (${s.startTime}): ${s.subject}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (parsedPreview.slots.size > 8) {
                        Text(
                            text = "... và ${parsedPreview.slots.size - 8} tiết học khác.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = replaceExisting, onCheckedChange = { replaceExisting = it })
                        Text("Thay thế thời khoá biểu cũ", style = MaterialTheme.typography.bodySmall)
                    }
                    if (parsedPreview.suggestedHomeworks.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = includeHomeworks, onCheckedChange = { includeHomeworks = it })
                            Text(
                                "Thêm ${parsedPreview.suggestedHomeworks.size} gợi ý chuẩn bị bài",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onConfirmSaveParsedTimetable(replaceExisting, includeHomeworks) }) {
                    Text("Lưu lịch học")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissParsedPreview) { Text("Bỏ qua") }
            }
        )
    }

    // Manual Add Timetable Slot Dialog
    if (showAddSlotDialog) {
        var slotSubject by remember { mutableStateOf(Grade6Subjects.coreSubjects.first()) }
        var slotPeriod by remember { mutableIntStateOf(1) }
        var startTime by remember { mutableStateOf("07:30") }
        var endTime by remember { mutableStateOf("08:15") }
        var topicNote by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddSlotDialog = false },
            title = { Text("Thêm tiết học (${Grade6Subjects.dayName(selectedDay)})") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Chọn môn học:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Grade6Subjects.allSubjects) { subj ->
                            FilterChip(
                                selected = slotSubject == subj,
                                onClick = { slotSubject = subj },
                                label = { Text(subj) }
                            )
                        }
                    }
                    Text("Tiết số: $slotPeriod", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items((1..8).toList()) { p ->
                            FilterChip(
                                selected = slotPeriod == p,
                                onClick = { slotPeriod = p },
                                label = { Text("T$p") }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            label = { Text("Bắt đầu") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            label = { Text("Kết thúc") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = topicNote,
                        onValueChange = { topicNote = it },
                        label = { Text("Ghi chú (tuỳ chọn)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showAddSlotDialog = false
                    onAddManualSlot(
                        selectedDay.toLong(),
                        slotPeriod.toLong(),
                        startTime,
                        endTime,
                        slotSubject,
                        topicNote
                    )
                }) {
                    Text("Lưu tiết học")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSlotDialog = false }) { Text("Huỷ") }
            }
        )
    }

    // Add Homework Dialog
    if (showAddHomeworkDialog) {
        var hwSubject by remember { mutableStateOf(Grade6Subjects.coreSubjects.first()) }
        var hwTitle by remember { mutableStateOf("") }
        var hwDesc by remember { mutableStateOf("") }
        var dueOption by remember { mutableIntStateOf(0) } // 0=Tối nay, 1=Ngày mai, 2=Cuối tuần
        var priority by remember { mutableStateOf(HomeworkPriority.MEDIUM) }
        var reminderOn by remember { mutableStateOf(true) }
        var estMins by remember { mutableStateOf("30") }

        AlertDialog(
            onDismissRequest = { showAddHomeworkDialog = false },
            title = { Text("Thêm bài tập về nhà") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Môn học:", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(Grade6Subjects.coreSubjects) { subj ->
                            FilterChip(
                                selected = hwSubject == subj,
                                onClick = { hwSubject = subj },
                                label = { Text(subj) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = hwTitle,
                        onValueChange = { hwTitle = it },
                        label = { Text("Tên bài tập *") },
                        placeholder = { Text("VD: Làm bài 1-4 trang 32 SGK") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hwDesc,
                        onValueChange = { hwDesc = it },
                        label = { Text("Ghi chú thêm") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Hạn hoàn thành:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Tối nay 19:30", "Ngày mai 19:30", "Cuối tuần").forEachIndexed { idx, lbl ->
                            FilterChip(
                                selected = dueOption == idx,
                                onClick = { dueOption = idx },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Text("Độ ưu tiên:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HomeworkPriority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.labelVi) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = estMins,
                        onValueChange = { estMins = it.filter(Char::isDigit) },
                        label = { Text("Thời gian dự kiến (phút)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tự động nhắc nhở", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = reminderOn, onCheckedChange = { reminderOn = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        val (label, ms) = when (dueOption) {
                            0 -> "Tối nay, 19:30" to (now + 4 * 60 * 60 * 1000L)
                            1 -> "Ngày mai, 19:30" to (now + 28 * 60 * 60 * 1000L)
                            else -> "Cuối tuần" to (now + 72 * 60 * 60 * 1000L)
                        }
                        showAddHomeworkDialog = false
                        onAddHomework(
                            hwSubject,
                            hwTitle.trim(),
                            hwDesc.trim(),
                            label,
                            ms,
                            priority.name,
                            reminderOn,
                            estMins.toLongOrNull()?.coerceIn(5L, 240L) ?: 30L
                        )
                    },
                    enabled = hwTitle.isNotBlank()
                ) {
                    Text("Lưu bài tập")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddHomeworkDialog = false }) { Text("Huỷ") }
            }
        )
    }
}
