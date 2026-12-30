package com.example.showroom.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.GarageDeepSlate
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val COMPOSE_SNIPPET = """
// 1. Copie a pasta com/example/showroom/engine para seu projeto
// 2. Declare no AndroidManifest.xml:
//    <uses-feature android:glEsVersion="0x00020000" android:required="true" />
// 3. Use em qualquer tela Jetpack Compose:

Showroom3DViewport(
    carBuild = CarBuildConfig(
        carId = ShowroomCarId.FORD_GT_2017,
        paint = SHOWROOM_PAINTS[0],
        rimStyle = RimStyle.SPLIT_FIVE,
        spoilerStyle = SpoilerStyle.GT_WING,
        lighting = GarageLightingPreset.GRID_INDUSTRIAL
    ),
    cameraPreset = CameraPreset.HERO_THREE_QUARTER,
    autoOrbit = true,
    turntableSpin = true,
    revTriggerCount = revCount,
    modifier = Modifier.fillMaxSize()
)
""".trimIndent()

private val XML_SNIPPET = """
// Sem Compose? Use ShowroomGLView direto em Activity ou Fragment:

val showroom = ShowroomGLView(this).apply {
    setCarBuild(
        CarBuildConfig(
            carId = ShowroomCarId.AVENTADOR_SVJ,
            lighting = GarageLightingPreset.NIGHT_PADDOCK
        )
    )
    setCameraPreset(CameraPreset.FRONT_AGGRESSIVE)
    setAutoOrbit(true)
    setTurntableSpin(true)
}
setContentView(showroom)

// Ciclo de vida:
override fun onResume() { super.onResume(); showroom.onResume() }
override fun onPause()  { showroom.onPause(); super.onPause() }
""".trimIndent()

private val FILES_STRUCTURE = """
showroom/engine/   (100% Kotlin + OpenGL ES puro)
├── math/
│   ├── Vec3.kt              # Vetores, Color4 e VertexMaterial
│   └── MeshBuilder.kt       # Loft, bevel, lathe, I-beam, struts
├── model/
│   └── ShowroomModels.kt    # Carros, pinturas, rodas, pistas, luzes
├── geometry/
│   ├── CarMeshGenerator.kt   # Orquestrador dos 5 supercarros
│   ├── FordGt2017Builder.kt  # Ford GT 2017 (flying buttresses + túneis)
│   ├── AventadorSvjBuilder.kt # Lamborghini Aventador SVJ (V12 + ALA 2.0)
│   ├── CarExteriorBuilder.kt # Carros GT adicionais (silhueta limpa)
│   ├── CarInteriorBuilder.kt # Canopy vidro escuro opaco
│   ├── CarWheelBuilder.kt    # Pneus 36-seg, 3 aros, freios flutuantes
│   └── GarageMeshGenerator.kt # Garagem industrial + LEDs + props
└── gl/
    ├── ShaderProgram.kt     # Clear-coat + reflexo + fog GLSL
    ├── GlMeshBuffer.kt      # Buffer intercalado single draw call
    ├── ShowroomRenderer.kt  # Reflexo stencil + câmera amortecida
    └── ShowroomGLView.kt    # View pronta com toque/pinça/duplo-toque

showroom/engine/race/ (Circuito Interlagos + Física + Controles)
├── InterlagosTrack.kt       # Spline fechada com elevação e setores
├── TrackMeshGenerator.kt    # Pista, aterros, postes, horizonte 360°
├── RacePhysicsEngine.kt     # Aderência, colisões inelásticas, interpolação
├── RaceAudioEngine.kt       # Motor RPM, derrapagem, nitro, impactos (.ogg)
├── RaceRenderer.kt          # Asfalto fosco procedural + sombras duplas
└── RaceGLView.kt            # Toque esq/dir, 2x Nitro, teclado, gamepad

res/raw/sfx_*.ogg            # 7 efeitos sonoros Ogg Vorbis prontos

Nenhuma dependência externa necessária!
""".trimIndent()

@Composable
fun ImportCodeDialog(
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var exportScope by remember { mutableStateOf(ExportScope.ENGINE_ONLY) }
    var isExporting by remember { mutableStateOf(false) }
    var bundleSummary by remember { mutableStateOf<ExportBundleSummary?>(null) }

    val snippetCopiedMsg = stringResource(R.string.code_copied_message)
    val allCopiedTemplate = stringResource(R.string.all_code_copied_message)
    val tooLargeMsg = stringResource(R.string.all_code_too_large_message)
    val zipExportedTemplate = stringResource(R.string.zip_exported_message)
    val exportErrorMsg = stringResource(R.string.export_error_message)

    LaunchedEffect(exportScope) {
        bundleSummary = withContext(Dispatchers.IO) {
            CodeExportHelper.getSummary(context, exportScope)
        }
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isExporting = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                CodeExportHelper.writeZipExport(context, uri, exportScope)
            }
            isExporting = false
            result.fold(
                onSuccess = { count -> onFeedback(String.format(zipExportedTemplate, count)) },
                onFailure = { onFeedback(exportErrorMsg) }
            )
        }
    }

    val tabs = listOf("COMPOSE", "XML / VIEW", "MÓDULOS")
    val activeText = when (selectedTab) {
        0 -> COMPOSE_SNIPPET
        1 -> XML_SNIPPET
        else -> FILES_STRUCTURE
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val shape = chamferShape(22f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(shape)
                .background(GarageDeepSlate)
                .border(1.5.dp, RaceOrange.copy(alpha = 0.7f), shape)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Code,
                        contentDescription = null,
                        tint = RaceOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.import_dialog_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TelemetryWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.import_dialog_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetrySubtle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_import_dialog")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = TelemetryWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Snippet tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEachIndexed { idx, label ->
                    val selected = selectedTab == idx
                    val tabShape = chamferShape(10f)
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .clip(tabShape)
                            .background(if (selected) RaceOrange else CarbonPanel)
                            .border(1.dp, if (selected) RaceAmber else SteelBorder, tabShape)
                            .clickable { selectedTab = idx }
                            .testTag("import_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) AsphaltObsidian else TelemetryWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Compact snippet preview box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 148.dp)
                    .clip(chamferShape(12f))
                    .background(AsphaltObsidian)
                    .border(1.dp, SteelBorder, chamferShape(12f))
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = activeText,
                    fontFamily = JetBrainsMonoFont,
                    style = MaterialTheme.typography.bodySmall,
                    color = TelemetryWhite.copy(alpha = 0.92f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Full export scope selector (Engine 3D vs All Kotlin files)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExportScope.entries.forEach { option ->
                    val selected = exportScope == option
                    val chipShape = chamferShape(10f)
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .clip(chipShape)
                            .background(if (selected) RaceAmber.copy(alpha = 0.22f) else CarbonPanel)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) RaceAmber else SteelBorder,
                                shape = chipShape
                            )
                            .clickable { exportScope = option }
                            .testTag("export_scope_${option.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (selected) RaceAmber else TelemetryWhite
                        )
                    }
                }
            }

            bundleSummary?.let { info ->
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.export_bundle_meta, info.files.size, info.sizeKb),
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetrySubtle,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Primary action: Copy ALL real source code to clipboard
            MotorsportPrimaryButton(
                text = stringResource(R.string.action_copy_all_code),
                icon = Icons.Filled.ContentCopy,
                onClick = {
                    if (isExporting) return@MotorsportPrimaryButton
                    isExporting = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            CodeExportHelper.copyAllToClipboard(context, exportScope)
                        }
                        isExporting = false
                        when (result) {
                            is CopyAllResult.Success ->
                                onFeedback(String.format(allCopiedTemplate, result.fileCount, result.sizeKb))
                            CopyAllResult.TooLarge ->
                                onFeedback(tooLargeMsg)
                            CopyAllResult.Error ->
                                onFeedback(exportErrorMsg)
                        }
                    }
                },
                testTag = "copy_all_code_button",
                height = 48.dp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Secondary actions: Copy active snippet tab & Save ready-to-import .ZIP
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotorsportSecondaryButton(
                    text = stringResource(R.string.action_copy_code),
                    icon = Icons.Filled.ContentCopy,
                    onClick = {
                        val ok = CodeExportHelper.copyTextToClipboard(
                            context = context,
                            label = "Apex Garage Snippet",
                            text = activeText
                        )
                        onFeedback(if (ok) snippetCopiedMsg else exportErrorMsg)
                    },
                    testTag = "copy_snippet_button",
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                )
                MotorsportSecondaryButton(
                    text = stringResource(R.string.action_export_zip),
                    icon = Icons.Filled.FolderZip,
                    onClick = {
                        if (!isExporting) {
                            createZipLauncher.launch(exportScope.zipFileName)
                        }
                    },
                    testTag = "export_zip_button",
                    height = 48.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

