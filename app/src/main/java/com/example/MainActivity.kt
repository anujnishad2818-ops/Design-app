package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ComponentTelemetry
import com.example.ui.canvas.WorkbenchCanvas
import com.example.ui.components.CircuitsLibrarySheet
import com.example.ui.components.ComponentInspectorCard
import com.example.ui.components.InstrumentDrawer
import com.example.ui.components.SaveCircuitDialog
import com.example.ui.components.TopWorkbenchBar
import com.example.ui.components.TopicChallengeBanner
import com.example.ui.components.WireInspectorCard
import com.example.ui.screens.ChipLabScreen
import com.example.ui.screens.TopicsScreen
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.VoltLabTheme
import com.example.viewmodel.AppSection
import com.example.viewmodel.WorkbenchViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            VoltLabTheme {
                VoltLabScreen()
            }
        }
    }
}

@Composable
fun VoltLabScreen(viewModel: WorkbenchViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedCircuits by viewModel.savedCircuits.collectAsStateWithLifecycle()

    var showLibrarySheet by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var viewportCenterX by remember { mutableFloatStateOf(360f) }
    var viewportCenterY by remember { mutableFloatStateOf(400f) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    // Back button returns from Topics or Chip Lab section to Free Lab workbench
    BackHandler(enabled = state.activeSection != AppSection.FREE_LAB) {
        viewModel.selectSection(AppSection.FREE_LAB)
    }

    val selectedComponent = remember(state.selectedComponentId, state.components) {
        state.components.find { it.id == state.selectedComponentId }
    }
    val selectedWire = remember(state.selectedWireId, state.wires) {
        state.wires.find { it.id == state.selectedWireId }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Active section content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.activeSection == AppSection.FREE_LAB) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TopWorkbenchBar(
                        circuitName = state.circuitName,
                        isRunning = state.isRunning,
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        hasShort = state.simulation.hasShortCircuit,
                        activeCurrentA = state.simulation.activeCurrentA,
                        totalPowerW = state.simulation.totalPowerW,
                        schematicMode = state.schematicMode,
                        flowMode = state.flowMode,
                        snapToGrid = state.snapToGrid,
                        onToggleRun = viewModel::toggleRunning,
                        onUndo = viewModel::undo,
                        onRedo = viewModel::redo,
                        onOpenLibrary = { showLibrarySheet = true },
                        onSaveClick = { showSaveDialog = true },
                        onFitView = viewModel::requestFitView,
                        onToggleSchematic = viewModel::toggleSchematicMode,
                        onCycleFlowMode = viewModel::cycleFlowMode,
                        onToggleSnap = viewModel::toggleSnapToGrid,
                        onClearBench = viewModel::clearBench
                    )

                    // Main Interactive Workbench Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        WorkbenchCanvas(
                            state = state,
                            onSelectComponent = viewModel::selectComponent,
                            onSelectWire = viewModel::selectWire,
                            onBeginDragComponent = viewModel::beginDragComponent,
                            onMoveComponent = viewModel::moveComponentTo,
                            onAddWire = viewModel::addWire,
                            onToggleSwitch = viewModel::toggleSwitch,
                            onViewportCenterChanged = { cx, cy ->
                                viewportCenterX = cx
                                viewportCenterY = cy
                            }
                        )

                        // Top overlay stack: Short-circuit alert + Optional guided Topic Challenge card
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = state.simulation.hasShortCircuit,
                                enter = fadeIn() + slideInVertically(),
                                exit = fadeOut() + slideOutVertically(),
                                modifier = Modifier.padding(top = 10.dp, start = 16.dp, end = 16.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = DangerRed.copy(alpha = 0.92f),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = state.simulation.shortWarning ?: stringResource(R.string.label_short_circuit),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White
                                        )
                                    }
                                }
                            }

                            val activeChallenge = state.activeTopicChallenge
                            if (activeChallenge != null) {
                                TopicChallengeBanner(
                                    preset = activeChallenge,
                                    isCompleted = activeChallenge.id in state.completedTopicIds,
                                    onRevealSolution = viewModel::revealChallengeSolution,
                                    onDismiss = viewModel::dismissTopicChallenge
                                )
                            }
                        }

                        // Friendly Empty Bench State
                        if (state.components.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SurfaceElevated.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 28.dp)
                                    .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = CopperAmber,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Free Lab is ready",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tap any instrument below to place it, then drag between brass terminals to connect jumper wires.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { viewModel.selectSection(AppSection.TOPICS) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CopperAmber)
                                    ) {
                                        Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Explore Topic Circuits")
                                    }
                                }
                            }
                        }

                        // Compact Floating Canvas Controls (Bottom-Right when no inspector open, else Top-Right)
                        val fabTopPadding = if (state.activeTopicChallenge != null) 14.dp else 10.dp
                        Column(
                            modifier = Modifier
                                .align(if (state.activeTopicChallenge == null) Alignment.TopEnd else Alignment.BottomEnd)
                                .padding(
                                    end = 10.dp,
                                    top = if (state.simulation.hasShortCircuit) 54.dp else fabTopPadding,
                                    bottom = if (selectedComponent != null || selectedWire != null) 160.dp else 12.dp
                                ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmallFloatingActionButton(
                                onClick = viewModel::toggleSchematicMode,
                                containerColor = if (state.schematicMode) ElectricCyan.copy(alpha = 0.25f) else SurfaceElevated.copy(alpha = 0.92f),
                                contentColor = if (state.schematicMode) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("fab_toggle_schematic")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schema,
                                    contentDescription = if (state.schematicMode) "Practical mode" else "Schematic mode",
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            SmallFloatingActionButton(
                                onClick = viewModel::requestFitView,
                                containerColor = SurfaceElevated.copy(alpha = 0.92f),
                                contentColor = CopperAmber,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("fab_fit_view")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CenterFocusStrong,
                                    contentDescription = stringResource(R.string.action_fit),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Contextual Selected Instrument / Wire Inspector anchored cleanly above drawer
                        androidx.compose.animation.AnimatedVisibility(
                            visible = selectedComponent != null || selectedWire != null,
                            enter = fadeIn() + slideInVertically { it / 2 },
                            exit = fadeOut() + slideOutVertically { it / 2 },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            when {
                                selectedComponent != null -> {
                                    val telemetry = state.simulation.componentTelemetry[selectedComponent.id] ?: ComponentTelemetry()
                                    ComponentInspectorCard(
                                        component = selectedComponent,
                                        telemetry = telemetry,
                                        onRotate = viewModel::rotateSelectedComponent,
                                        onDuplicate = viewModel::duplicateSelectedComponent,
                                        onDelete = viewModel::deleteSelection,
                                        onDismiss = { viewModel.selectComponent(null) },
                                        onToggleSwitch = { viewModel.toggleSwitch(selectedComponent.id) },
                                        onReplaceBlown = { viewModel.replaceBlownComponent(selectedComponent.id) },
                                        onVoltageChange = { viewModel.setComponentVoltage(selectedComponent.id, it) },
                                        onResistanceChange = { viewModel.setComponentResistance(selectedComponent.id, it) },
                                        onCapacitanceChange = { viewModel.setComponentCapacitance(selectedComponent.id, it) },
                                        onPotChange = { viewModel.setComponentPotPosition(selectedComponent.id, it) },
                                        onFuseRatingChange = { viewModel.setComponentFuseRating(selectedComponent.id, it) },
                                        onLedColorChange = { viewModel.setComponentLedColor(selectedComponent.id, it) },
                                        onMeterModeChange = { viewModel.setComponentMeterMode(selectedComponent.id, it) }
                                    )
                                }
                                selectedWire != null -> {
                                    val wireCurrent = state.simulation.wireCurrents[selectedWire.id] ?: 0.0
                                    WireInspectorCard(
                                        wire = selectedWire,
                                        currentA = wireCurrent,
                                        onColorChange = viewModel::setWireColor,
                                        onDelete = viewModel::deleteSelection,
                                        onDismiss = { viewModel.selectWire(null) }
                                    )
                                }
                            }
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        )
                    }

                    // Bottom Free Instrument Kit & Wire Drawer
                    InstrumentDrawer(
                        toolMode = state.toolMode,
                        selectedWireColor = state.selectedWireColor,
                        schematicMode = state.schematicMode,
                        applyBottomInsets = false,
                        onToolModeChange = viewModel::setToolMode,
                        onWireColorChange = viewModel::setWireColor,
                        onAddInstrument = { type ->
                            val offsetIndex = state.components.size % 5
                            val jitter = (offsetIndex - 2) * 28f
                            viewModel.addComponent(type, viewportCenterX + jitter, viewportCenterY + jitter)
                        }
                    )
                }
            } else if (state.activeSection == AppSection.TOPICS) {
                // Section 2: Topic-Wise Circuits to Design
                TopicsScreen(
                    presets = viewModel.presets,
                    completedTopicIds = state.completedTopicIds,
                    onStartDesign = { preset -> viewModel.startTopicChallenge(preset, solved = false) },
                    onOpenSolved = { preset -> viewModel.startTopicChallenge(preset, solved = true) }
                )
            } else {
                // Section 3: Digital IC & Chip Designing Studio
                ChipLabScreen()
            }
        }

        // Persistent Three-Section Bottom Navigation Bar (Free Lab | Topics | Chip Lab)
        HorizontalDivider(color = SurfaceBorder, thickness = 1.dp)
        NavigationBar(
            containerColor = SurfaceDark,
            windowInsets = WindowInsets.navigationBars,
            modifier = Modifier.testTag("main_bottom_nav")
        ) {
            val isFreeLab = state.activeSection == AppSection.FREE_LAB
            NavigationBarItem(
                selected = isFreeLab,
                onClick = { viewModel.selectSection(AppSection.FREE_LAB) },
                icon = {
                    Icon(
                        imageVector = if (isFreeLab) Icons.Filled.Build else Icons.Outlined.Build,
                        contentDescription = stringResource(R.string.nav_free_lab)
                    )
                },
                label = { Text(stringResource(R.string.nav_free_lab)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = CopperAmber,
                    selectedTextColor = CopperAmber,
                    indicatorColor = CopperAmber.copy(alpha = 0.16f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_free_lab_tab")
            )

            val isTopics = state.activeSection == AppSection.TOPICS
            NavigationBarItem(
                selected = isTopics,
                onClick = { viewModel.selectSection(AppSection.TOPICS) },
                icon = {
                    Icon(
                        imageVector = if (isTopics) Icons.Filled.MenuBook else Icons.Outlined.MenuBook,
                        contentDescription = stringResource(R.string.nav_topics)
                    )
                },
                label = { Text(stringResource(R.string.nav_topics)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ElectricCyan,
                    selectedTextColor = ElectricCyan,
                    indicatorColor = ElectricCyan.copy(alpha = 0.16f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_topics_tab")
            )

            val isChipLab = state.activeSection == AppSection.CHIP_LAB
            NavigationBarItem(
                selected = isChipLab,
                onClick = { viewModel.selectSection(AppSection.CHIP_LAB) },
                icon = {
                    Icon(
                        imageVector = if (isChipLab) Icons.Filled.Memory else Icons.Outlined.Memory,
                        contentDescription = stringResource(R.string.nav_chip_lab)
                    )
                },
                label = { Text(stringResource(R.string.nav_chip_lab)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = BrassGold,
                    selectedTextColor = BrassGold,
                    indicatorColor = BrassGold.copy(alpha = 0.16f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_chip_lab_tab")
            )
        }
    }

    if (showLibrarySheet) {
        CircuitsLibrarySheet(
            presets = viewModel.presets,
            savedCircuits = savedCircuits,
            onSelectPreset = { viewModel.loadPreset(it) },
            onSelectSaved = { viewModel.loadSavedCircuit(it) },
            onDeleteSaved = { viewModel.deleteSavedCircuit(it) },
            onDismiss = { showLibrarySheet = false }
        )
    }

    if (showSaveDialog) {
        SaveCircuitDialog(
            initialName = state.circuitName,
            initialDescription = state.circuitDescription,
            onSave = { name, desc ->
                viewModel.saveCurrentCircuit(name, desc)
                showSaveDialog = false
            },
            onDismiss = { showSaveDialog = false }
        )
    }
}
