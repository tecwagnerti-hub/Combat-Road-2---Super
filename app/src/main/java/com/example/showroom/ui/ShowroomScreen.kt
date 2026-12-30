package com.example.showroom.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.R
import com.example.showroom.auth.GoogleAuthManager
import com.example.showroom.auth.GoogleAuthState
import com.example.showroom.auth.findHostActivity
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.race.RaceGLView
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ShowroomScreen(
    onActiveRaceViewChanged: (RaceGLView?) -> Unit = {},
    vm: ShowroomViewModel = viewModel()
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findHostActivity() }
    val googleAuthManager = remember(context) { GoogleAuthManager(context) }
    val authState by googleAuthManager.authState.collectAsStateWithLifecycle()

    var viewportReady by remember { mutableStateOf(false) }
    var sheetCarId by remember { mutableStateOf<ShowroomCarId?>(null) }
    var garageLoading by remember { mutableStateOf(true) }
    var garageLoadSituation by remember { mutableStateOf(LoadingSituation.GARAGE_STARTUP) }
    var garageLoadProgress by remember { mutableStateOf(0.25f) }
    var garageLoadStage by remember { mutableStateOf("PREPARANDO ESTÚDIO...") }

    // Wait one rendered Compose frame before starting GLThread & mesh warmup so VRI finishes SurfaceSyncGroup fast
    LaunchedEffect(Unit) {
        withFrameNanos { }
        viewportReady = true
        garageLoadProgress = 0.72f
        garageLoadStage = "CARREGANDO SHOWROOM..."
        delay(420L)
        garageLoadProgress = 1.0f
        garageLoadStage = "PRONTO!"
        delay(180L)
        garageLoading = false
    }

    LaunchedEffect(garageLoading) {
        if (garageLoading && garageLoadSituation == LoadingSituation.EXIT_TO_GARAGE) {
            garageLoadProgress = 0.30f
            garageLoadStage = "ENCERRANDO CORRIDA..."
            delay(280L)
            garageLoadProgress = 0.76f
            garageLoadStage = "CARREGANDO GARAGEM..."
            delay(320L)
            garageLoadProgress = 1.0f
            garageLoadStage = "PRONTO!"
            delay(160L)
            garageLoading = false
        }
    }

    // Login silencioso não-bloqueante após o primeiro frame estabilizar
    LaunchedEffect(hostActivity) {
        hostActivity?.let { activity ->
            delay(1200L)
            googleAuthManager.trySilentSignIn(activity)
        }
    }

    // Switch cleanly to full-screen Interlagos racing circuit (single active GL context!)
    if (uiState.mode == ShowroomScreenMode.RACING) {
        RaceScreen(
            playerBuild = uiState.carBuild,
            totalLaps = uiState.selectedTrack.laps,
            raceMode = uiState.selectedRaceMode,
            onActiveRaceViewChanged = onActiveRaceViewChanged,
            onExitToGarage = {
                garageLoadSituation = LoadingSituation.EXIT_TO_GARAGE
                garageLoadProgress = 0.22f
                garageLoadStage = "LIBERANDO PISTA..."
                garageLoading = true
                vm.navigateBackToHome()
            }
        )
        return
    }

    // Back press from secondary showroom views always returns to Home
    if (uiState.mode != ShowroomScreenMode.HOME) {
        BackHandler {
            vm.navigateBackToHome()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AsphaltObsidian)
    ) {
        // 1. Full-bleed real-time 3D OpenGL ES Garage Showroom (mounted right after frame 1)
        if (viewportReady) {
            Showroom3DViewport(
                carBuild = uiState.carBuild,
                cameraPreset = uiState.cameraPreset,
                autoOrbit = uiState.autoOrbit,
                turntableSpin = uiState.turntableSpin,
                revTriggerCount = uiState.revTriggerCount,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. Subtle top & bottom vignettes tailored for widescreen landscape
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(AsphaltObsidian.copy(alpha = 0.72f), Color.Transparent)
                    )
                )
        )
        if (uiState.mode == ShowroomScreenMode.HOME) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, AsphaltObsidian.copy(alpha = 0.90f))
                        )
                    )
            )
        }

        // 3. Top Header Strip (hidden in pure Camera Inspector mode)
        if (uiState.mode != ShowroomScreenMode.CAMERA) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandHeaderBadge(carClass = uiState.carBuild.carId.carClass)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.mode == ShowroomScreenMode.HOME) {
                        GoogleAccountButton(
                            authState = authState,
                            onSignInClick = {
                                val activity = hostActivity ?: return@GoogleAccountButton
                                scope.launch {
                                    val result = googleAuthManager.signIn(activity)
                                    result.onSuccess { profile ->
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.auth_signed_in_message, profile.displayName)
                                        )
                                    }.onFailure { err ->
                                        val msg = err.message
                                            ?: context.getString(R.string.auth_error_message)
                                        snackbarHostState.showSnackbar(msg)
                                        googleAuthManager.clearErrorToSignedOut()
                                    }
                                }
                            },
                            onSignOutClick = {
                                scope.launch {
                                    googleAuthManager.signOut()
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.auth_signed_out_message)
                                    )
                                }
                            }
                        )
                    }
                    TopActionIconButton(
                        icon = Icons.Filled.Speed,
                        contentDescription = stringResource(R.string.cd_rev_engine),
                        tint = RaceAmber,
                        testTag = "top_rev_button",
                        onClick = { vm.triggerRev() }
                    )
                    TopActionIconButton(
                        icon = Icons.Filled.Flare,
                        contentDescription = stringResource(R.string.cd_toggle_lights),
                        tint = TelemetryWhite,
                        testTag = "top_lighting_button",
                        onClick = { vm.cycleLighting() }
                    )
                    TopActionIconButton(
                        icon = Icons.Filled.ViewInAr,
                        contentDescription = stringResource(R.string.cd_auto_orbit),
                        tint = if (uiState.autoOrbit) RaceOrange else TelemetrySubtle,
                        testTag = "top_orbit_button",
                        onClick = { vm.toggleAutoOrbit() }
                    )
                    if (carTurnaroundSheetResId(uiState.carBuild.carId) != null) {
                        TopActionIconButton(
                            icon = Icons.Filled.GridView,
                            contentDescription = stringResource(R.string.cd_turnaround_sheet, uiState.carBuild.carId.displayName),
                            tint = RaceAmber,
                            testTag = "top_turnaround_button",
                            onClick = { sheetCarId = uiState.carBuild.carId }
                        )
                    }
                    TopActionIconButton(
                        icon = Icons.Filled.Code,
                        contentDescription = stringResource(R.string.cd_export_code),
                        tint = RaceAmber,
                        testTag = "top_export_button",
                        onClick = { vm.setImportDialogVisible(true) }
                    )
                }
            }
        }

        // 4. Side quick car arrows on Home screen (minimum 48dp touch targets)
        if (uiState.mode == ShowroomScreenMode.HOME) {
            IconButton(
                onClick = { vm.cycleCar(-1) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp)
                    .testTag("home_prev_car_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(chamferShape(10f))
                        .background(CarbonPanelGlass)
                        .border(1.dp, SteelBorder.copy(alpha = 0.75f), chamferShape(10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_car),
                        tint = TelemetryWhite
                    )
                }
            }

            IconButton(
                onClick = { vm.cycleCar(1) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .testTag("home_next_car_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(chamferShape(10f))
                        .background(CarbonPanelGlass)
                        .border(1.dp, SteelBorder.copy(alpha = 0.75f), chamferShape(10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_car),
                        tint = TelemetryWhite
                    )
                }
            }
        }

        // 5. Mode-specific Foreground Chrome
        AnimatedContent(
            targetState = uiState.mode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "showroom_mode",
            modifier = Modifier.fillMaxSize()
        ) { mode ->
            when (mode) {
                ShowroomScreenMode.HOME -> {
                    LandscapeHomeDock(
                        uiState = uiState,
                        onRaceClick = { vm.setMode(ShowroomScreenMode.RACE_MENU) },
                        onGarageClick = { vm.setMode(ShowroomScreenMode.GARAGE) },
                        onCameraClick = { vm.setMode(ShowroomScreenMode.CAMERA) }
                    )
                }
                ShowroomScreenMode.GARAGE -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        GarageCustomizationPanel(
                            carBuild = uiState.carBuild,
                            activeTab = uiState.garageTab,
                            onSelectTab = vm::setGarageTab,
                            onSelectCar = vm::selectCar,
                            onSelectPaint = vm::selectPaint,
                            onSelectRim = vm::selectRim,
                            onSelectSpoiler = vm::selectSpoiler,
                            onSelectLighting = vm::selectLighting,
                            onViewSheet = { id -> sheetCarId = id },
                            onBack = vm::navigateBackToHome,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
                ShowroomScreenMode.RACE_MENU -> {
                    RaceMenuOverlay(
                        selectedCar = uiState.carBuild.carId,
                        selectedMode = uiState.selectedRaceMode,
                        selectedTrack = uiState.selectedTrack,
                        launchCountdown = uiState.launchCountdown,
                        raceLaunchedBanner = uiState.raceLaunchedBanner,
                        onSelectMode = vm::selectRaceMode,
                        onSelectTrack = vm::selectTrack,
                        onStartRace = vm::startRaceLaunchPreview,
                        onBack = vm::navigateBackToHome
                    )
                }
                ShowroomScreenMode.CAMERA -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CameraInspectorBar(
                            activePreset = uiState.cameraPreset,
                            turntableSpin = uiState.turntableSpin,
                            onSelectPreset = vm::selectCameraPreset,
                            onToggleTurntable = vm::toggleTurntable,
                            onBack = vm::navigateBackToHome,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
                ShowroomScreenMode.RACING -> Unit
            }
        }

        // 6. Export / Import Code Guide Modal
        if (uiState.showImportDialog) {
            ImportCodeDialog(
                onDismiss = { vm.setImportDialogVisible(false) },
                onFeedback = { msg ->
                    scope.launch {
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            )
        }

        // 6b. 8-Angle Turnaround Reference Sheet Viewer Modal
        sheetCarId?.let { targetCar ->
            TurnaroundSheetDialog(
                carId = targetCar,
                onDismiss = { sheetCarId = null }
            )
        }

        // 7. Snackbar Host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                containerColor = CarbonPanelGlass,
                contentColor = RaceAmber
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        // 8. Cinematic Garage Startup / Post-Race Return Transition Overlay
        AnimatedVisibility(
            visible = garageLoading,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LoadingTransitionScreen(
                situation = garageLoadSituation,
                progress = garageLoadProgress,
                stageLabel = garageLoadStage
            )
        }
    }
}

@Composable
private fun LandscapeHomeDock(
    uiState: ShowroomUiState,
    onRaceClick: () -> Unit,
    onGarageClick: () -> Unit,
    onCameraClick: () -> Unit
) {
    val car = uiState.carBuild.carId
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left: Car identity + ultra-compact 4-bar telemetry strip
                Column(modifier = Modifier.weight(1.1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BrandEmblemBadge(
                            carId = car,
                            size = 34.dp,
                            modifier = Modifier.testTag("home_brand_emblem")
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = car.displayName,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 28.sp,
                                    lineHeight = 28.sp,
                                    letterSpacing = 1.6.sp
                                ),
                                color = TelemetryWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${car.manufacturer} • ${car.year}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RaceAmber,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TelemetryBar(
                            label = stringResource(R.string.spec_power),
                            valueText = "${car.horsepower} CV",
                            progress = car.powerScore,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBar(
                            label = stringResource(R.string.spec_speed),
                            valueText = "${car.topSpeedKmh} KM/H",
                            progress = car.speedScore,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBar(
                            label = stringResource(R.string.spec_accel),
                            valueText = "${car.zeroToHundred}s",
                            progress = car.accelScore,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBar(
                            label = stringResource(R.string.spec_grip),
                            valueText = "${(car.gripScore * 100).toInt()}%",
                            progress = car.gripScore,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                // Right: Primary Slanted CORRER + GARAGEM + CÂMERA
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MotorsportSecondaryButton(
                        text = stringResource(R.string.action_garage),
                        icon = Icons.Filled.Build,
                        onClick = onGarageClick,
                        testTag = "home_garage_button",
                        height = 48.dp
                    )
                    MotorsportSecondaryButton(
                        text = stringResource(R.string.action_camera),
                        icon = Icons.Filled.Videocam,
                        onClick = onCameraClick,
                        testTag = "home_camera_button",
                        height = 48.dp
                    )
                    MotorsportPrimaryButton(
                        text = stringResource(R.string.action_race),
                        icon = Icons.Filled.Flag,
                        onClick = onRaceClick,
                        testTag = "home_race_button",
                        height = 50.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Update Version Footer — STRICTLY on the Home Screen only!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.hint_orbit),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TelemetrySubtle.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.footer_version,
                        BuildConfig.APP_DISPLAY_NAME,
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp
                    ),
                    color = TelemetrySubtle.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("home_version_footer")
                )
            }
        }
    }
}

@Composable
private fun TopActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(chamferShape(10f))
                .background(CarbonPanelGlass)
                .border(1.dp, SteelBorder.copy(alpha = 0.8f), chamferShape(10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
