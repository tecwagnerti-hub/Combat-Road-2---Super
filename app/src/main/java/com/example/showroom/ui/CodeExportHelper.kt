package com.example.showroom.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.TransactionTooLargeException
import com.example.R
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportScope(val label: String, val zipFileName: String) {
    ENGINE_ONLY("ENGINE 3D", "apex_garage_engine_3d.zip"),
    FULL_PROJECT("TUDO (.kt)", "apex_garage_completo.zip")
}

data class ExportBundleSummary(
    val files: List<String>,
    val totalBytes: Long
) {
    val sizeKb: Int get() = ((totalBytes + 1023L) / 1024L).toInt().coerceAtLeast(1)
}

sealed interface CopyAllResult {
    data class Success(val fileCount: Int, val sizeKb: Int) : CopyAllResult
    data object TooLarge : CopyAllResult
    data object Error : CopyAllResult
}

object CodeExportHelper {
    private const val EXPORT_ASSET_DIR = "source_export"
    private const val MANIFEST_PATH = "$EXPORT_ASSET_DIR/manifest.txt"

    private val rawAudioResources = listOf(
        "sfx_engine_loop.ogg" to R.raw.sfx_engine_loop,
        "sfx_tire_screech.ogg" to R.raw.sfx_tire_screech,
        "sfx_nitro.ogg" to R.raw.sfx_nitro,
        "sfx_collision.ogg" to R.raw.sfx_collision,
        "sfx_shift.ogg" to R.raw.sfx_shift,
        "sfx_countdown_beep.ogg" to R.raw.sfx_countdown_beep,
        "sfx_countdown_go.ogg" to R.raw.sfx_countdown_go
    )

    fun listFiles(context: Context, scope: ExportScope): List<String> {
        val all = try {
            context.assets.open(MANIFEST_PATH).bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readLines().map { it.trim() }.filter { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            emptyList()
        }
        return when (scope) {
            ExportScope.ENGINE_ONLY -> all.filter { it.startsWith("showroom/engine/") }
            ExportScope.FULL_PROJECT -> all
        }
    }

    fun getSummary(context: Context, scope: ExportScope): ExportBundleSummary {
        val files = listFiles(context, scope)
        var bytes = 0L
        for (rel in files) {
            try {
                context.assets.open("$EXPORT_ASSET_DIR/$rel").use { stream ->
                    val buf = ByteArray(4096)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        bytes += read
                    }
                }
            } catch (_: Exception) {
                // Skip unreadable asset entry
            }
        }
        return ExportBundleSummary(files = files, totalBytes = bytes)
    }

    fun buildCombinedSource(context: Context, scope: ExportScope): String {
        val files = listFiles(context, scope)
        if (files.isEmpty()) return ""
        val sb = StringBuilder(262_144)
        sb.append("// ==============================================================\n")
        sb.append("// APEX GARAGE — EXPORTAÇÃO DE CÓDIGO (${scope.label})\n")
        sb.append("// Total de arquivos: ${files.size}\n")
        sb.append("// Copie para app/src/main/java/com/example/ respeitando os caminhos\n")
        sb.append("// ==============================================================\n\n")
        for (rel in files) {
            val content = try {
                context.assets.open("$EXPORT_ASSET_DIR/$rel").bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
            } catch (_: Exception) {
                continue
            }
            sb.append("// >>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>\n")
            sb.append("// FILE: app/src/main/java/com/example/").append(rel).append('\n')
            sb.append("// >>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>\n")
            sb.append(content)
            if (!content.endsWith('\n')) sb.append('\n')
            sb.append('\n')
        }
        return sb.toString()
    }

    fun copyTextToClipboard(context: Context, label: String, text: String): Boolean {
        return try {
            val cm = context.getSystemService(ClipboardManager::class.java) ?: return false
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun copyAllToClipboard(context: Context, scope: ExportScope): CopyAllResult {
        val files = listFiles(context, scope)
        if (files.isEmpty()) return CopyAllResult.Error
        val combined = buildCombinedSource(context, scope)
        if (combined.isEmpty()) return CopyAllResult.Error
        return try {
            val cm = context.getSystemService(ClipboardManager::class.java)
                ?: return CopyAllResult.Error
            cm.setPrimaryClip(ClipData.newPlainText("Apex Garage (${scope.label})", combined))
            val kb = ((combined.toByteArray(Charsets.UTF_8).size + 1023) / 1024).coerceAtLeast(1)
            CopyAllResult.Success(fileCount = files.size, sizeKb = kb)
        } catch (_: TransactionTooLargeException) {
            CopyAllResult.TooLarge
        } catch (_: Throwable) {
            // Binder transaction failures may wrap TransactionTooLargeException as RuntimeException
            CopyAllResult.TooLarge
        }
    }

    fun writeZipExport(context: Context, uri: Uri, scope: ExportScope): Result<Int> {
        return runCatching {
            val files = listFiles(context, scope)
            var count = 0
            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Não foi possível abrir o arquivo de destino")
            ZipOutputStream(out.buffered()).use { zip ->
                for (rel in files) {
                    val bytes = context.assets.open("$EXPORT_ASSET_DIR/$rel").use { it.readBytes() }
                    zip.putNextEntry(ZipEntry("app/src/main/java/com/example/$rel"))
                    zip.write(bytes)
                    zip.closeEntry()
                    count++
                }
                for ((fileName, resId) in rawAudioResources) {
                    val bytes = context.resources.openRawResource(resId).use { it.readBytes() }
                    zip.putNextEntry(ZipEntry("app/src/main/res/raw/$fileName"))
                    zip.write(bytes)
                    zip.closeEntry()
                    count++
                }
            }
            count
        }
    }
}
