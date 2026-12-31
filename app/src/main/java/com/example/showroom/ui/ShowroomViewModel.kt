package com.example.showroom.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.GarageLightingPreset
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.PaintSwatch
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.RaceTrack
import com.example.showroom.engine.model.RimStyle
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.SHOWROOM_TRACKS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ShowroomScreenMode {
    HOME,
    GARAGE,
    RACE_MENU,
    CAMERA,
    RACING
}

enum class GarageTab(val label: String) {
    CARS("VEÍCULOS"),
    PAINT("PINTURA"),
    RIMS("RODAS"),
    AERO("AEROFÓLIO"),
    LIGHTING("ESTÚDIO")
}

data class ShowroomUiState(
    val mode: ShowroomScreenMode = ShowroomScreenMode.HOME,
    val carBuild: CarBuildConfig = CarBuildConfig(),
    val cameraPreset: CameraPreset = CameraPreset.HERO_THREE_QUARTER,
    val autoOrbit: Boolean = true,
    val turntableSpin: Boolean = true,
    val garageTab: GarageTab = GarageTab.CARS,
    val selectedRaceMode: RaceMode = RaceMode.CIRCUIT,
    val selectedTrack: RaceTrack = SHOWROOM_TRACKS.first(),
    val aiDifficulty: AiDifficulty = AiDifficulty.INTERMEDIARIO,
    val isRelentlessUnlocked: Boolean = false,
    val graphicsSettings: GraphicsSettings = GraphicsSettings(),
    val isOptionsOpen: Boolean = false,
    val currentFps: Int = 60,
    val showImportDialog: Boolean = false,
    val revTriggerCount: Int = 0,
    val launchCountdown: Int? = null,
    val raceLaunchedBanner: Boolean = false
)

class ShowroomViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ShowroomUiState())
    val uiState: StateFlow<ShowroomUiState> = _uiState.asStateFlow()
    private var settingsLoaded = false

    fun loadPersistedSettings(context: Context) {
        if (settingsLoaded) return
        settingsLoaded = true
        val unlocked = SettingsStore.isRelentlessUnlocked(context)
        val diff = SettingsStore.loadAiDifficulty(context)
        val gfx = SettingsStore.loadGraphicsSettings(context)
        val trackId = SettingsStore.loadSelectedTrackId(context, SHOWROOM_TRACKS.first().id)
        val track = SHOWROOM_TRACKS.firstOrNull { it.id == trackId } ?: SHOWROOM_TRACKS.first()
        _uiState.update {
            it.copy(
                aiDifficulty = diff,
                isRelentlessUnlocked = unlocked,
                graphicsSettings = gfx,
                selectedTrack = track
            )
        }
    }

    fun setMode(mode: ShowroomScreenMode) {
        val preset = when (mode) {
            ShowroomScreenMode.HOME -> CameraPreset.HERO_THREE_QUARTER
            ShowroomScreenMode.GARAGE -> CameraPreset.HERO_THREE_QUARTER
            ShowroomScreenMode.RACE_MENU -> CameraPreset.FRONT_AGGRESSIVE
            ShowroomScreenMode.CAMERA -> _uiState.value.cameraPreset
            ShowroomScreenMode.RACING -> CameraPreset.FRONT_AGGRESSIVE
        }
        _uiState.update {
            it.copy(
                mode = mode,
                cameraPreset = preset,
                autoOrbit = mode == ShowroomScreenMode.HOME || mode == ShowroomScreenMode.GARAGE
            )
        }
    }

    fun navigateBackToHome() {
        _uiState.update {
            it.copy(
                mode = ShowroomScreenMode.HOME,
                cameraPreset = CameraPreset.HERO_THREE_QUARTER,
                autoOrbit = true,
                launchCountdown = null,
                raceLaunchedBanner = false
            )
        }
    }

    fun selectCar(carId: ShowroomCarId) {
        val defaultPaint = SHOWROOM_PAINTS.getOrElse(carId.defaultPaintIndex) { SHOWROOM_PAINTS.first() }
        _uiState.update { state ->
            state.copy(
                carBuild = state.carBuild.copy(
                    carId = carId,
                    paint = defaultPaint,
                    rimStyle = carId.defaultRim,
                    spoilerStyle = carId.defaultSpoiler
                )
            )
        }
    }

    fun cycleCar(step: Int) {
        val all = ShowroomCarId.entries
        val currentIdx = all.indexOf(_uiState.value.carBuild.carId)
        val nextIdx = (currentIdx + step + all.size) % all.size
        selectCar(all[nextIdx])
    }

    fun selectPaint(swatch: PaintSwatch) {
        _uiState.update { state ->
            state.copy(carBuild = state.carBuild.copy(paint = swatch))
        }
    }

    fun selectRim(rim: RimStyle) {
        _uiState.update { state ->
            state.copy(
                carBuild = state.carBuild.copy(rimStyle = rim),
                cameraPreset = if (state.mode == ShowroomScreenMode.GARAGE) CameraPreset.WHEEL_DETAIL else state.cameraPreset,
                autoOrbit = false
            )
        }
    }

    fun selectSpoiler(spoiler: SpoilerStyle) {
        _uiState.update { state ->
            state.copy(
                carBuild = state.carBuild.copy(spoilerStyle = spoiler),
                cameraPreset = if (state.mode == ShowroomScreenMode.GARAGE) CameraPreset.REAR_DIFFUSER else state.cameraPreset,
                autoOrbit = false
            )
        }
    }

    fun selectLighting(lighting: GarageLightingPreset) {
        _uiState.update { state ->
            state.copy(carBuild = state.carBuild.copy(lighting = lighting))
        }
    }

    fun cycleLighting() {
        val all = GarageLightingPreset.entries
        val nextIdx = (all.indexOf(_uiState.value.carBuild.lighting) + 1) % all.size
        selectLighting(all[nextIdx])
    }

    fun setGarageTab(tab: GarageTab) {
        val preset = when (tab) {
            GarageTab.CARS -> CameraPreset.HERO_THREE_QUARTER
            GarageTab.PAINT -> CameraPreset.HERO_THREE_QUARTER
            GarageTab.RIMS -> CameraPreset.WHEEL_DETAIL
            GarageTab.AERO -> CameraPreset.REAR_DIFFUSER
            GarageTab.LIGHTING -> CameraPreset.TOP_STUDIO
        }
        _uiState.update {
            it.copy(
                garageTab = tab,
                cameraPreset = preset,
                autoOrbit = tab == GarageTab.CARS || tab == GarageTab.PAINT
            )
        }
    }

    fun selectCameraPreset(preset: CameraPreset) {
        _uiState.update {
            it.copy(cameraPreset = preset, autoOrbit = false)
        }
    }

    fun toggleAutoOrbit() {
        _uiState.update { it.copy(autoOrbit = !it.autoOrbit) }
    }

    fun toggleTurntable() {
        _uiState.update { it.copy(turntableSpin = !it.turntableSpin) }
    }

    fun triggerRev() {
        _uiState.update { it.copy(revTriggerCount = it.revTriggerCount + 1) }
    }

    fun selectRaceMode(raceMode: RaceMode) {
        _uiState.update { it.copy(selectedRaceMode = raceMode) }
    }

    fun selectTrack(track: RaceTrack, context: Context? = null) {
        _uiState.update { it.copy(selectedTrack = track) }
        if (context != null) SettingsStore.saveSelectedTrackId(context, track.id)
    }

    fun selectAiDifficulty(difficulty: AiDifficulty, context: Context? = null): Boolean {
        if (!difficulty.unlockedByDefault && !_uiState.value.isRelentlessUnlocked) {
            return false
        }
        _uiState.update { it.copy(aiDifficulty = difficulty) }
        if (context != null) SettingsStore.saveAiDifficulty(context, difficulty)
        return true
    }

    fun tryUnlockRelentlessOnFinish(positionRank: Int, difficulty: AiDifficulty, context: Context): Boolean {
        if (positionRank == 1 && difficulty == AiDifficulty.PROFISSIONAL && !_uiState.value.isRelentlessUnlocked) {
            SettingsStore.unlockRelentless(context)
            _uiState.update { it.copy(isRelentlessUnlocked = true) }
            return true
        }
        return false
    }

    fun updateGraphicsSettings(settings: GraphicsSettings, context: Context? = null) {
        _uiState.update { it.copy(graphicsSettings = settings) }
        if (context != null) SettingsStore.saveGraphicsSettings(context, settings)
    }

    fun setOptionsOpen(open: Boolean) {
        _uiState.update { it.copy(isOptionsOpen = open) }
    }

    fun updateFps(fps: Int) {
        _uiState.update { if (it.currentFps == fps) it else it.copy(currentFps = fps) }
    }

    fun setImportDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showImportDialog = visible) }
    }

    fun startRaceLaunchPreview() {
        _uiState.update {
            it.copy(
                mode = ShowroomScreenMode.RACING,
                isOptionsOpen = false,
                launchCountdown = null,
                raceLaunchedBanner = false
            )
        }
    }
}
