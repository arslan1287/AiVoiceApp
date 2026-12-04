package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOut
import com.example.ui.components.StudioBrandTopBar
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ScenesDirectorScreen
import com.example.ui.screens.StudioDashboardScreen
import com.example.ui.screens.VoiceLibraryScreen
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.launch

enum class StudioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    STUDIO("Studio", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    SCENES("Scenes", Icons.Rounded.MovieFilter, Icons.Outlined.MovieFilter),
    VOICES("Voices", Icons.Rounded.RecordVoiceOver, Icons.Outlined.RecordVoiceOver),
    PROJECTS("Projects", Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy)
}

@Composable
fun StudioAppShell(
    viewModel: StudioViewModel,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val projectsState by viewModel.savedProjectsState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(StudioTab.STUDIO) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // BackHandler returns from secondary tabs to Studio dashboard cleanly
    BackHandler(enabled = currentTab != StudioTab.STUDIO) {
        currentTab = StudioTab.STUDIO
    }

    LaunchedEffect(uiState.errorMessage) {
        val msg = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Long)
        viewModel.clearError()
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        viewModel.clearStatus()
    }

    val launchShareIntent: (Intent) -> Unit = { intent ->
        runCatching { context.startActivity(intent) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                StudioBrandTopBar(
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onToggleTheme,
                    onSignOut = {
                        signOut(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    },
                    modifier = Modifier.windowInsetsPadding(WindowInsets(top = 0.dp))
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        sceneCount = uiState.scenes.size
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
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
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        sceneCount = uiState.scenes.size
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        StudioTab.STUDIO -> StudioDashboardScreen(
                            uiState = uiState,
                            playbackState = playbackState,
                            onTitleChange = viewModel::updateTitle,
                            onScriptChange = viewModel::updateScriptText,
                            onSelectCategory = { cat -> viewModel.selectCategory(cat) },
                            onLoadSampleScript = viewModel::loadCategorySampleScript,
                            onSelectLanguage = viewModel::selectLanguage,
                            onSelectReactionMode = viewModel::selectReactionMode,
                            onToggleExploringMode = viewModel::toggleExploringMode,
                            onOpenVoiceLibrary = { currentTab = StudioTab.VOICES },
                            onOpenScenesTab = { currentTab = StudioTab.SCENES },
                            onAnalyzeText = { viewModel.analyzeScript() },
                            onGenerateVoice = viewModel::generateFullVoiceover,
                            onSaveProject = viewModel::saveCurrentProject,
                            onPlayMaster = viewModel::playCombinedMaster,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeek = viewModel::seekTo,
                            onDownloadMp3 = { viewModel.exportMp3() },
                            onShareMp3 = {
                                viewModel.shareLastExport()?.let(launchShareIntent)
                            }
                        )

                        StudioTab.SCENES -> ScenesDirectorScreen(
                            uiState = uiState,
                            playbackState = playbackState,
                            onAnalyzeText = { viewModel.analyzeScript() },
                            onGenerateAll = viewModel::generateFullVoiceover,
                            onUpdateSceneText = viewModel::updateSceneText,
                            onUpdateSceneReaction = viewModel::updateSceneReaction,
                            onPlayScene = viewModel::playScene,
                            onRegenerateScene = viewModel::regenerateScene,
                            onPlayMaster = viewModel::playCombinedMaster,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSeek = viewModel::seekTo,
                            onDownloadMp3 = { viewModel.exportMp3() },
                            onShareMp3 = {
                                viewModel.shareLastExport()?.let(launchShareIntent)
                            }
                        )

                        StudioTab.VOICES -> VoiceLibraryScreen(
                            uiState = uiState,
                            onSelectGender = viewModel::selectVoiceGender,
                            onSelectVoice = viewModel::selectVoice,
                            onPreviewVoice = viewModel::previewVoice,
                            onUpdateCustomization = viewModel::updateCustomization
                        )

                        StudioTab.PROJECTS -> ProjectsScreen(
                            projectsState = projectsState,
                            activeProjectId = uiState.projectId,
                            onLoadProject = { project ->
                                viewModel.loadProject(project) {
                                    currentTab = StudioTab.STUDIO
                                }
                            },
                            onDeleteProject = viewModel::deleteProject,
                            onNewProject = {
                                viewModel.startNewProject()
                                currentTab = StudioTab.STUDIO
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: StudioTab,
    selected: Boolean,
    sceneCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == StudioTab.SCENES && sceneCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(sceneCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
