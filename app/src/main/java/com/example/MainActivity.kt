package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.GoldParticlesCanvas
import com.example.ui.components.TugBanner
import com.example.ui.components.TugFixedWatermark
import com.example.ui.screens.BuildAndSignConsoleScreen
import com.example.ui.screens.DistributionScreen
import com.example.ui.screens.InfraConfigScreen
import com.example.ui.screens.InfraTopologyStrip
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ProjectStudioScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.Tug777Theme
import com.example.ui.theme.TugBlack
import com.example.ui.theme.TugBorder
import com.example.ui.theme.TugCard
import com.example.ui.theme.TugGold
import com.example.ui.theme.TugObsidian
import com.example.ui.theme.TugTextMuted
import com.example.ui.theme.TugTextPrimary
import com.example.ui.theme.TugTextSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Tug777Theme {
                Tug777RootApp()
            }
        }
    }
}

private data class TabNavItem(
    val tab: ActiveTab,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
)

private val TAB_ITEMS = listOf(
    TabNavItem(ActiveTab.PROJECTS, "Proyectos", Icons.Default.Code, "tab_projects"),
    TabNavItem(ActiveTab.BUILD, "Compilar", Icons.Default.Terminal, "tab_build"),
    TabNavItem(ActiveTab.DISTRIBUTION, "Entregas", Icons.Default.QrCode2, "tab_distribution"),
    TabNavItem(ActiveTab.INFRA, "Infra", Icons.Default.Settings, "tab_infra"),
)

@Composable
private fun Tug777RootApp(
    viewModel: MainViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.activeTab != ActiveTab.PROJECTS && state.authenticated && !state.showSplash) {
        BackHandler {
            viewModel.selectTab(ActiveTab.PROJECTS)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TugBlack),
    ) {
        when {
            state.showSplash -> {
                SplashScreen(onEnter = viewModel::dismissSplash)
            }

            !state.authChecked -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    GoldParticlesCanvas(density = 24)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = TugGold)
                        Text(
                            text = "VERIFICANDO SESIÓN TUG777...",
                            style = MaterialTheme.typography.labelMedium,
                            color = TugGold,
                        )
                    }
                }
            }

            !state.authenticated -> {
                LoginScreen(
                    initialServerUrl = state.apiBaseUrl,
                    needsSetup = state.needsSetup,
                    loading = state.authLoading,
                    errorMessage = state.authError,
                    onSubmit = viewModel::submitAuth,
                    onUseLocalWorkspace = viewModel::enterLocalWorkspaceMode,
                )
            }

            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 640.dp

                    Scaffold(
                        containerColor = TugBlack,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        topBar = {
                            TugTopAppBar(
                                authUser = state.authUser,
                                apiBaseUrl = state.apiBaseUrl,
                                onLogout = viewModel::logout,
                            )
                        },
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = TugObsidian,
                                    tonalElevation = 0.dp,
                                ) {
                                    TAB_ITEMS.forEach { item ->
                                        NavigationBarItem(
                                            selected = state.activeTab == item.tab,
                                            onClick = { viewModel.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.label,
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = item.label,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = TugGold,
                                                selectedTextColor = TugGold,
                                                unselectedIconColor = TugTextMuted,
                                                unselectedTextColor = TugTextMuted,
                                                indicatorColor = TugGold.copy(alpha = 0.14f),
                                            ),
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = TugObsidian,
                                    modifier = Modifier.fillMaxHeight(),
                                ) {
                                    TAB_ITEMS.forEach { item ->
                                        NavigationRailItem(
                                            selected = state.activeTab == item.tab,
                                            onClick = { viewModel.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.label,
                                                )
                                            },
                                            label = { Text(item.label) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = TugGold,
                                                selectedTextColor = TugGold,
                                                unselectedIconColor = TugTextMuted,
                                                unselectedTextColor = TugTextMuted,
                                                indicatorColor = TugGold.copy(alpha = 0.14f),
                                            ),
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                GoldParticlesCanvas(density = 24)

                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    InfraTopologyStrip(
                                        topology = state.topology,
                                        loading = state.topoLoading,
                                        onRefresh = viewModel::refreshTopology,
                                    )
                                    HorizontalDivider(color = TugGold.copy(alpha = 0.2f))

                                    Column(
                                        modifier = Modifier
                                            .widthIn(max = 820.dp)
                                            .fillMaxWidth()
                                            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 72.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        TugBanner(height = 154.dp)

                                        when (state.activeTab) {
                                            ActiveTab.PROJECTS -> ProjectStudioScreen(
                                                envStatus = state.envStatus,
                                                projects = state.projects,
                                                selectedProject = state.selectedProject,
                                                ghRepos = state.ghRepos,
                                                ghLoading = state.ghLoading,
                                                ghError = state.ghError,
                                                cloningRepoFullName = state.cloningRepoFullName,
                                                workspaceFiles = state.workspaceFiles,
                                                activeFile = state.activeFile,
                                                fileContent = state.fileContent,
                                                creatingProject = state.creatingProject,
                                                createMessage = state.createMessage,
                                                aiRunning = state.aiRunning,
                                                aiStatus = state.aiStatus,
                                                onSelectProject = viewModel::selectProject,
                                                onCreateProject = viewModel::createProject,
                                                onFetchGithubRepos = viewModel::fetchGithubRepos,
                                                onCloneRepo = viewModel::cloneRepo,
                                                onSelectFile = viewModel::selectWorkspaceFile,
                                                onRunAiScaffold = viewModel::runAiScaffold,
                                                onQuickBuild = { projId, target ->
                                                    viewModel.triggerBuild(projId, target)
                                                },
                                            )

                                            ActiveTab.BUILD -> BuildAndSignConsoleScreen(
                                                projects = state.projects,
                                                selectedProjectId = state.selectedProjectId,
                                                builds = state.builds,
                                                logs = state.logs,
                                                hubSaving = state.hubSaving,
                                                hubFeedback = state.hubFeedback,
                                                onTriggerBuild = { projId, target, ver ->
                                                    viewModel.triggerBuild(projId, target, ver)
                                                },
                                                onSaveHub = viewModel::saveHubConfig,
                                                onInspectDelivery = viewModel::inspectDelivery,
                                            )

                                            ActiveTab.DISTRIBUTION -> DistributionScreen(
                                                builds = state.builds,
                                                selectedBuildId = state.selectedBuildId,
                                                onSelectBuild = viewModel::selectBuild,
                                                onFetchQrMetadata = viewModel::fetchBuildQrMetadata,
                                            )

                                            ActiveTab.INFRA -> InfraConfigScreen(
                                                apiBaseUrl = state.apiBaseUrl,
                                                env = state.envStatus,
                                                topology = state.topology,
                                                saving = state.envSaving,
                                                generatingKs = state.generatingKeystore,
                                                feedback = state.envFeedback,
                                                onSave = viewModel::saveInfraEnv,
                                                onGenerateKeystore = viewModel::generateKeystore,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fixed plain-text "tug777" watermark across the application (no boxes, no separate numbers)
        val bottomPad = if (state.authenticated && !state.showSplash) 86.dp else 18.dp
        TugFixedWatermark(extraBottomPadding = bottomPad)
    }
}

@Composable
private fun TugTopAppBar(
    authUser: String?,
    apiBaseUrl: String,
    onLogout: () -> Unit,
) {
    Surface(
        color = TugObsidian,
        border = BorderStroke(1.dp, TugGold.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TugBlack,
                    border = BorderStroke(1.dp, TugGold.copy(alpha = 0.4f)),
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = TugGold,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TUG777",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        fontSize = 18.sp,
                        letterSpacing = 2.sp,
                        color = TugGold,
                    )
                    Text(
                        text = if (apiBaseUrl.isBlank()) "PLATFORM APPS · LOCAL" else "PLATFORM APPS · API CONECTADA",
                        style = MaterialTheme.typography.labelMedium,
                        color = TugTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!authUser.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = TugCard,
                        border = BorderStroke(1.dp, TugBorder),
                    ) {
                        Text(
                            text = authUser,
                            style = MaterialTheme.typography.labelMedium,
                            color = TugTextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onLogout,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("logout_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Cerrar sesión",
                        tint = TugTextSecondary,
                    )
                }
            }
        }
    }
}
