package org.rayista.subobus.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.rayista.subobus.i18n.AppStrings
import org.rayista.subobus.i18n.stringsFor
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.SequenceInputStream
import java.util.zip.ZipInputStream

/** 导入范围：线路 / 音频 / 规则 / 全部 */
enum class ZipScope { ROUTES, AUDIO, RULES, ALL }

/**
 * 导入线路、音频和播报规则。
 *
 * 判断文件类型只看**扩展名和文件名**，不看它在压缩包里的目录：
 * - `audiolist.csv`                → 播报规则
 * - `xxxS.csv` / `xxxX.csv`        → 线路（S 上行、X 下行）
 * - `*.mp3`                        → 音频
 *
 * 所以压缩包里文件乱放（全在根目录、放错文件夹、多套一层目录）也能正确分类。
 * 同名文件覆盖，其它文件保留；CSV 会统一转成 UTF-8。
 */
class Importer(private val context: Context, private val data: DataStore) {

    /**
     * 导入一个文件：是 ZIP 就按目录无关的规则批量分类导入，
     * 单个文件则按 [scope] 直接导入（例如只导入一个 CSV 或一个 mp3）。
     */
    suspend fun import(uri: Uri, scope: ZipScope): String = withContext(Dispatchers.IO) {
        val t = stringsFor(SettingsStore(context).load().language)

        val input = context.contentResolver.openInputStream(uri)
            ?: return@withContext t.readFileFailed

        input.use { stream ->
            // 先读 2 个字节判断是不是 ZIP（"PK"），再用 SequenceInputStream 把读掉的部分接回去
            val head = ByteArray(2)
            var read = 0
            while (read < 2) {
                val n = stream.read(head, read, 2 - read)
                if (n <= 0) break
                read += n
            }

            val isZip = read == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
            if (isZip) {
                importZip(SequenceInputStream(ByteArrayInputStream(head), stream), scope, t)
            } else {
                val rest = stream.readBytes()
                val bytes = head.copyOf(read) + rest
                importSingle(displayName(uri), bytes, scope, t)
            }
        }
    }

    /* ---------------- ZIP ---------------- */

    private fun importZip(input: InputStream, scope: ZipScope, t: AppStrings): String {
        var routeCount = 0
        var mp3Count = 0
        var ruleCount = 0
        var turnCount = 0
        var ignored = 0

        val wantRoutes = scope == ZipScope.ROUTES || scope == ZipScope.ALL
        val wantAudio = scope == ZipScope.AUDIO || scope == ZipScope.ALL
        val wantRules = scope == ZipScope.RULES || scope == ZipScope.ALL

        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) {
                    // 只取文件名，忽略目录结构；但 mp3f/、mp3e/ 两个子目录要保留（方言/英文语音）
                    val entryPath = entry.name.replace('\\', '/')
                    val name = entryPath.substringAfterLast('/')
                    val bytes = zip.readBytes()
                    val lower = name.lowercase()

                    when {
                        lower == AUDIO_LIST -> {
                            if (wantRules) {
                                data.writeCsv("system/audiolist.csv", bytes)
                                ruleCount++
                            } else {
                                ignored++
                            }
                        }

                        lower.endsWith(".mp3") -> {
                            if (wantAudio) {
                                saveAudio(name, bytes, audioFolderOf(entryPath))
                                mp3Count++
                            } else {
                                ignored++
                            }
                        }

                        lower.endsWith(".csv") -> {
                            when {
                                // 带 turn 的是转弯播报资料：不建成线路，只存到该线路目录里留着
                                isTurnFile(name) -> {
                                    if (wantRoutes && saveTurnFile(name, bytes)) {
                                        turnCount++
                                    } else {
                                        ignored++
                                    }
                                }

                                wantRoutes && saveRoute(name, bytes) -> routeCount++
                                else -> ignored++
                            }
                        }

                        else -> ignored++
                    }
                }
                zip.closeEntry()
            }
        }

        return t.importDone(routeCount, mp3Count, ruleCount, turnCount, ignored)
    }

    /* ---------------- 单个文件 ---------------- */

    private fun importSingle(fileName: String, bytes: ByteArray, scope: ZipScope, t: AppStrings): String {
        val lower = fileName.lowercase()
        var routeCount = 0
        var mp3Count = 0
        var ruleCount = 0
        var turnCount = 0

        when (scope) {
            // 规则入口：选中的 CSV 一律当作 audiolist.csv（沿用旧行为）
            ZipScope.RULES -> {
                data.writeCsv("system/audiolist.csv", bytes)
                ruleCount = 1
            }

            // 线路：优先按 xxxS/xxxX.csv 识别；名字没带 S/X 时按上行导入
            ZipScope.ROUTES -> {
                if (isTurnFile(fileName)) {
                    if (saveTurnFile(fileName, bytes)) turnCount = 1
                } else {
                    routeCount = when {
                        saveRoute(fileName, bytes) -> 1
                        saveRouteAsUp(fileName, bytes) -> 1
                        else -> 0
                    }
                }
            }

            ZipScope.AUDIO -> if (lower.endsWith(".mp3")) {
                saveAudio(fileName, bytes)
                mp3Count = 1
            }

            ZipScope.ALL -> when {
                lower == AUDIO_LIST -> {
                    data.writeCsv("system/audiolist.csv", bytes)
                    ruleCount = 1
                }

                lower.endsWith(".mp3") -> {
                    saveAudio(fileName, bytes)
                    mp3Count = 1
                }

                isTurnFile(fileName) -> if (saveTurnFile(fileName, bytes)) turnCount = 1

                saveRoute(fileName, bytes) -> routeCount = 1
            }
        }

        val done = routeCount + mp3Count + ruleCount + turnCount
        return if (done == 0) {
            t.importNothing
        } else {
            t.importDone(routeCount, mp3Count, ruleCount, turnCount, 0)
        }
    }

    /* ---------------- 分类与保存 ---------------- */

    /**
     * 保存一条线路：文件名必须以 S/X 结尾，且内容确实像线路 CSV（表头有站名等列）。
     * 目标路径固定为 bus/线路/线路S.csv（或 X），与它原来放在哪个文件夹无关。
     */
    private fun saveRoute(fileName: String, bytes: ByteArray): Boolean {
        if (isTurnFile(fileName)) return false
        val route = routeNameOf(fileName) ?: return false
        if (!looksLikeRouteCsv(bytes)) return false
        val direction = if (fileName.substringBeforeLast('.').last().uppercaseChar() == 'X') "X" else "S"
        data.writeCsv("bus/$route/$route$direction.csv", bytes)
        return true
    }

    /** 文件名里带 turn 的属于转弯播报资料，不建成线路。 */
    private fun isTurnFile(fileName: String): Boolean =
        fileName.endsWith(".csv", true) && fileName.contains("turn", ignoreCase = true)

    /**
     * 转弯资料：不登记成线路，但复制一份到对应线路的目录里（bus/线路/原文件名），
     * 以后需要转弯播报时可以直接取用。线路名从文件名里去掉 turn 和末尾 S/X 得到。
     */
    private fun saveTurnFile(fileName: String, bytes: ByteArray): Boolean {
        val route = turnBaseRoute(fileName) ?: return false
        if (!looksLikeRouteCsv(bytes)) return false
        val safe = fileName.replace('/', '_').replace("..", "_")
        data.writeCsv("bus/$route/$safe", bytes)
        return true
    }

    /** 1turnS.csv → 1；11turnX.csv → 11；取不到就返回 null。 */
    private fun turnBaseRoute(fileName: String): String? {
        var base = fileName.substringBeforeLast('.')
        val last = base.lastOrNull()?.uppercaseChar()
        if (last == 'S' || last == 'X') base = base.dropLast(1)
        val index = base.indexOf("turn", ignoreCase = true)
        val routePart = if (index >= 0) base.removeRange(index, index + 4) else base
        return routePart.trim().ifBlank { null }
    }

    /** 单个 CSV 名字里没带 S/X 时，按上行线路保存。 */
    private fun saveRouteAsUp(fileName: String, bytes: ByteArray): Boolean {
        if (!fileName.endsWith(".csv", true)) return false
        if (fileName.equals(AUDIO_LIST, true)) return false
        if (!looksLikeRouteCsv(bytes)) return false
        val route = fileName.substringBeforeLast('.').trim()
        if (route.isBlank()) return false
        data.writeCsv("bus/$route/${route}S.csv", bytes)
        return true
    }

    /** 压缩包里放在 mp3f/ 或 mp3e/ 下的音频分别进方言/英文目录，其余一律进 mp3/。 */
    private fun audioFolderOf(entryPath: String): String {
        val lower = entryPath.lowercase()
        return when {
            lower.contains("/mp3f/") || lower.startsWith("mp3f/") -> "mp3f"
            lower.contains("/mp3e/") || lower.startsWith("mp3e/") -> "mp3e"
            else -> ""
        }
    }

    private fun saveAudio(fileName: String, bytes: ByteArray, folder: String = "") {
        val safe = fileName.replace('/', '_').replace("..", "_")
        val normalized = safe.substringBeforeLast('.') + ".mp3"
        val path = if (folder.isBlank()) "mp3/$normalized" else "$folder/$normalized"
        data.writeBinary(path, bytes)
    }

    /** 11S.csv / 11s.CSV / 通勤1号S.csv → 11 / 11 / 通勤1号；audiolist.csv 不算线路。 */
    private fun routeNameOf(fileName: String): String? {
        if (!fileName.endsWith(".csv", true)) return null
        if (fileName.equals(AUDIO_LIST, true)) return null
        val base = fileName.substringBeforeLast('.')
        if (base.length < 2) return null
        val last = base.last()
        if (last != 's' && last != 'S' && last != 'x' && last != 'X') return null
        return base.dropLast(1).ifBlank { null }
    }

    /** 表头里出现这些列名，才认为是线路 CSV，避免把普通 CSV 误当线路导入。 */
    private fun looksLikeRouteCsv(bytes: ByteArray): Boolean {
        val text = try {
            decodeCsv(bytes)
        } catch (_: Exception) {
            return false
        }
        val header = text.lineSequence().firstOrNull()?.take(600) ?: return false
        return header.contains("站名") ||
            header.contains("报站语音") ||
            header.contains("站台编号")
    }

    /** 读取文件在文件管理器里显示的名字（用于判断扩展名）。 */
    private fun displayName(uri: Uri): String {
        val fromProvider = try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        } catch (_: Exception) {
            null
        }
        if (!fromProvider.isNullOrBlank()) return fromProvider
        return uri.lastPathSegment?.substringAfterLast('/') ?: ""
    }

    private companion object {
        const val AUDIO_LIST = "audiolist.csv"
    }
}
