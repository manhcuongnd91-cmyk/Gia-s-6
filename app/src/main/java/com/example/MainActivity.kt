package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.AiTutorRepository
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.StudyRepository
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AiTutorChatScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.ProgressAndProfileScreen
import com.example.ui.screens.ScheduleAndHomeworkScreen
import com.example.ui.screens.StudyMaterialsScreen
import com.example.ui.theme.GiaSuLop6Theme
import com.example.viewmodel.StudyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class AppTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val appTabs = listOf(
    AppTab("Tổng quan", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    AppTab("Lịch & Bài", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_schedule"),
    AppTab("Gia sư AI", Icons.Rounded.SmartToy, Icons.Outlined.SmartToy, "nav_tutor"),
    AppTab("Ôn luyện", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_learn"),
    AppTab("Năng lực", Icons.Rounded.Insights, Icons.Outlined.Insights, "nav_progress")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            GiaSuLop6Theme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
fun AppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val viewModel: StudyViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        StudyViewModel(
                            repository = StudyRepository(db),
                            aiRepository = AiTutorRepository(),
                            currentUserId = user.uid,
                            displayNameHint = user.displayName ?: "Học sinh Lớp 6"
                        )
                    }
                }
            )
            MainAuthenticatedShell(
                viewModel = viewModel,
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAuthenticatedShell(
    viewModel: StudyViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val timetableState by viewModel.timetableState.collectAsStateWithLifecycle()
    val homeworkState by viewModel.homeworkState.collectAsStateWithLifecycle()
    val studyLogsState by viewModel.studyLogsState.collectAsStateWithLifecycle()
    val materialsState by viewModel.materialsState.collectAsStateWithLifecycle()
    val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val competencies by viewModel.subjectCompetencies.collectAsStateWithLifecycle()
    val weeklyBars by viewModel.weeklyStudyBars.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()

    val selectedTabIndexState = rememberSaveable { mutableIntStateOf(0) }
    var selectedTabIndex = selectedTabIndexState.intValue

    if (selectedTabIndex != 0) {
        BackHandler {
            selectedTabIndexState.intValue = 0
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(aiState.bannerMessage, aiState.errorMessage) {
        val msg = aiState.errorMessage ?: aiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissMessages()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = when (selectedTabIndex) {
                                0 -> "Gia Sư Lớp 6"
                                1 -> "Thời khoá biểu & Bài tập"
                                2 -> "Hỏi Gia sư AI 24/7"
                                3 -> "Bài giảng & Đề ôn luyện"
                                else -> "Tiến độ & Năng lực"
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        appTabs.forEachIndexed { index, tab ->
                            val selected = selectedTabIndex == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTabIndexState.intValue = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        appTabs.forEachIndexed { index, tab ->
                            val selected = selectedTabIndex == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTabIndexState.intValue = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 840.dp)) {
                        when (selectedTabIndex) {
                            0 -> HomeDashboardScreen(
                                profileState = profileState,
                                timetableState = timetableState,
                                homeworkState = homeworkState,
                                competencies = competencies,
                                weeklyBars = weeklyBars,
                                onToggleHomework = { viewModel.toggleHomeworkCompleted(context, it) },
                                onNavigateToSchedule = { selectedTabIndexState.intValue = 1 },
                                onNavigateToTutor = { selectedTabIndexState.intValue = 2 },
                                onNavigateToLearn = { selectedTabIndexState.intValue = 3 },
                                onNavigateToProgress = { selectedTabIndexState.intValue = 4 }
                            )
                            1 -> ScheduleAndHomeworkScreen(
                                timetableState = timetableState,
                                homeworkState = homeworkState,
                                isParsingTimetable = aiState.isParsingTimetable,
                                parsedPreview = aiState.parsedTimetablePreview,
                                onParseTimetablePhoto = { uri -> viewModel.parseTimetableFromPhoto(context, uri) },
                                onParseTimetableText = { raw -> viewModel.parseTimetableFromText(raw) },
                                onConfirmSaveParsedTimetable = { replace, includeHw ->
                                    viewModel.confirmSaveParsedTimetable(context, replace, includeHw)
                                },
                                onDismissParsedPreview = { viewModel.dismissParsedTimetablePreview() },
                                onAddManualSlot = { day, period, start, end, subject, note ->
                                    viewModel.addManualTimetableSlot(day, period, start, end, subject, note)
                                },
                                onDeleteSlot = { viewModel.deleteTimetableSlot(it) },
                                onAddHomework = { subj, title, desc, dueLbl, dueMs, prio, rem, mins ->
                                    viewModel.addHomework(context, subj, title, desc, dueLbl, dueMs, prio, rem, mins)
                                },
                                onToggleHomework = { viewModel.toggleHomeworkCompleted(context, it) },
                                onToggleReminder = { viewModel.toggleHomeworkReminder(context, it) },
                                onDeleteHomework = { viewModel.deleteHomework(it) }
                            )
                            2 -> AiTutorChatScreen(
                                chatState = chatMessagesState,
                                isStreaming = aiState.isTutorStreaming,
                                streamingReply = aiState.streamingTutorReply,
                                onSendMessage = { text, subject, uri ->
                                    viewModel.sendTutorChatMessage(context, text, subject, uri)
                                },
                                onClearChat = { viewModel.clearChatHistory() }
                            )
                            3 -> StudyMaterialsScreen(
                                profileState = profileState,
                                materialsState = materialsState,
                                isRecommending = aiState.isRecommendingMaterials,
                                isGenerating = aiState.isGeneratingMaterial,
                                onRecommendMaterials = { viewModel.recommendMaterialsFromContext() },
                                onGenerateMaterial = { subj, topic, type, diff ->
                                    viewModel.generatePersonalizedMaterial(subj, topic, type, diff)
                                },
                                onSubmitQuizResult = { mat, score ->
                                    viewModel.submitQuizResult(mat, score)
                                },
                                onMarkLectureRead = { mat ->
                                    viewModel.markLectureRead(mat)
                                },
                                onDeleteMaterial = { viewModel.deleteMaterial(it) }
                            )
                            4 -> ProgressAndProfileScreen(
                                profileState = profileState,
                                studyLogsState = studyLogsState,
                                competencies = competencies,
                                weeklyBars = weeklyBars,
                                onLogStudySession = { subj, title, score, mins ->
                                    viewModel.logManualStudySession(subj, title, score, mins)
                                },
                                onUpdateProfile = { name, goal, weeklyMins, remOn, hr, min ->
                                    viewModel.updateProfileAndGoal(context, name, goal, weeklyMins, remOn, hr, min)
                                },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}
