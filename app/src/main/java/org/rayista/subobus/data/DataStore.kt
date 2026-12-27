package org.rayista.subobus.data

import android.content.Context
import android.net.Uri
import org.rayista.subobus.i18n.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * App 的数据都放在 context.filesDir 下：
 *   filesDir/bus/1/1S.csv
 *   filesDir/mp3/科技东园.mp3
 *   filesDir/system/audiolist.csv
 * 第一次启动时会把 assets 里自带的初始数据复制出来（发布版不含任何线路/音频，
 * 此时这里是空的，用户自己导入即可）；以后导入都是增量覆盖。
 */
class DataStore(private val context: Context) {

    private val filesRoot: File = context.filesDir
    val busDir: File = File(filesRoot, "bus")
    val mp3Dir: File = File(filesRoot, "mp3")
    /** 方言语音目录（与厂家 mp3f 对应） */
    val mp3fDir: File = File(filesRoot, "mp3f")
    /** 英文语音目录（与厂家 mp3e 对应） */
    val mp3eDir: File = File(filesRoot, "mp3e")
    val systemDir: File = File(filesRoot, "system")

    private val readyFlag: File = File(filesRoot, ".data_ready")


    /**
     * 首次启动：把 assets 里的初始数据复制到可读写目录，并把 CSV 统一成 UTF-8。
     * 返回值表示“是否真的复制到了内置数据”（发布版没有内置数据时返回 false）。
     */
    suspend fun prepare(): Boolean = withContext(Dispatchers.IO) {
        val copied = if (readyFlag.exists()) {
            false
        } else {
            val bus = copyAssetDir("bus", busDir)
            val mp3 = copyAssetDir("mp3", mp3Dir)
            val system = copyAssetDir("system", systemDir)
            normalizeCsv(busDir)
            normalizeCsv(systemDir)
            readyFlag.writeText("ready")
            bus || mp3 || system
        }
        // 在后台线程把音频索引建好，主线程第一次切换线路就不用等目录扫描
        invalidateAudioIndex()
        warmAudioIndex()
        copied
    }

    /** 复制 assets 里的目录；返回是否成功复制了至少一个文件。 */
    private fun copyAssetDir(assetPath: String, target: File): Boolean {
        // assets 里没有这个目录时 list() 会返回空数组，这里不能直接当文件去打开，
        // 否则发布版（不带内置数据）首次启动会抛异常。
        val children = try {
            context.assets.list(assetPath)
        } catch (_: Exception) {
            null
        }
        if (children.isNullOrEmpty()) {
            return copyAssetFile(assetPath, File(target, File(assetPath).name))
        }
        target.mkdirs()
        var copied = false
        for (child in children) {
            val childPath = if (assetPath.isEmpty()) child else "$assetPath/$child"
            val nested = try {
                context.assets.list(childPath)
            } catch (_: Exception) {
                null
            }
            copied = if (nested.isNullOrEmpty()) {
                copyAssetFile(childPath, File(target, child)) || copied
            } else {
                copyAssetDir(childPath, File(target, child)) || copied
            }
        }
        return copied
    }

    /** 复制 assets 里的单个文件；没有这个资源就跳过，返回是否复制成功。 */
    private fun copyAssetFile(assetPath: String, target: File): Boolean {
        return try {
            context.assets.open(assetPath).use { input ->
                target.parentFile?.mkdirs()
                target.outputStream().use { output -> input.copyTo(output) }
            }
            true
        } catch (_: Exception) {
            // 发布版不含内置测试数据，属于正常情况
            false
        }
    }

    private fun normalizeCsv(dir: File) {
        if (!dir.exists()) return
        dir.walkTopDown()
            .filter { it.isFile && it.extension.equals("csv", true) }
            .forEach { file ->
                val original = file.readBytes()
                val utf8 = csvToUtf8(original)
                if (!utf8.contentEquals(original)) file.writeBytes(utf8)
            }
    }

    /** 已导入的线路号（bus 目录下含 S 或 X 文件的文件夹，文件名大小写不敏感）。 */
    fun listRoutes(): List<String> {
        val dirs = busDir.listFiles { file: File -> file.isDirectory } ?: return emptyList()
        return dirs.map { it.name }
            .filter { route -> hasDirection(route, true) || hasDirection(route, false) }
            .sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))
    }

    /** 允许 .CSV / .csv，也兼容旧版本导入留下的大写文件名。 */
    private fun routeFile(route: String, up: Boolean): File? {
        val suffix = if (up) "S" else "X"
        val name = "$route$suffix.csv"
        return File(busDir, route)
            .listFiles { file: File -> file.isFile && file.name.equals(name, ignoreCase = true) }
            ?.firstOrNull()
    }

    fun hasDirection(route: String, up: Boolean): Boolean = routeFile(route, up) != null

    fun loadStops(route: String, up: Boolean): List<Stop> {
        val useUp = if (hasDirection(route, up)) up else !up
        val file = routeFile(route, useUp) ?: return emptyList()

        val rows = parseCsv(decodeCsv(file.readBytes()))
        if (rows.size < 2) return emptyList()

        val header = rows[0].map { it.trim().trim('"').replace("\uFEFF", "") }
        fun column(name: String, fallback: Int): Int =
            header.indexOf(name).takeIf { it >= 0 } ?: fallback

        val cId = column("站台编号", 0)
        val cVoice = column("报站语音", 1)
        val cName = column("站名", 2)
        val cLon = column("经度", 3)
        val cLat = column("纬度", 4)
        val cAngle = column("角度", 5)
        val cAdIn = column("进站广告", 6)
        val cAdOut = column("出站广告", 7)
        val cTipIn = column("进站提示", 8)
        val cTipOut = column("出站提示", 9)
        val cExtIn = column("进站扩展", 10)
        val cExtOut = column("出站扩展", 11)
        val cLimit = column("限速", 12)
        val cBefore = column("站前里程", 13)
        val cBig = column("是否大站", 14)
        val cExternal = column("外音开否", 15)

        return rows.drop(1)
            .filter { it.firstOrNull()?.isNotBlank() == true }
            .map { row ->
                fun s(index: Int) = row.getOrNull(index)?.trim() ?: ""
                Stop(
                    id = s(cId),
                    voice = s(cVoice),
                    name = s(cName),
                    lon = s(cLon).toDoubleOrNull() ?: 0.0,
                    lat = s(cLat).toDoubleOrNull() ?: 0.0,
                    angle = s(cAngle).toDoubleOrNull() ?: 0.0,
                    adIn = s(cAdIn),
                    adOut = s(cAdOut),
                    tipIn = s(cTipIn),
                    tipOut = s(cTipOut),
                    extIn = s(cExtIn),
                    extOut = s(cExtOut),
                    limit = s(cLimit).toIntOrNull() ?: 0,
                    distanceBefore = s(cBefore).toIntOrNull() ?: 0,
                    big = s(cBig),
                    external = s(cExternal)
                )
            }
    }

    fun loadRules(): List<AudioRule> {
        val file = File(systemDir, "audiolist.csv")
        if (!file.exists()) return defaultRules()
        val rows = parseCsv(decodeCsv(file.readBytes()))
        val parsed = rows.drop(1)
            .filter { it.firstOrNull()?.isNotBlank() == true }
            .map { row ->
                val slots = (2..16).map { row.getOrNull(it)?.trim() ?: "" }
                    .filter { it.isNotBlank() }
                AudioRule(
                    type = row.getOrNull(0)?.trim() ?: "",
                    enabled = row.getOrNull(1)?.trim() == "是",
                    slots = slots
                )
            }
            .ifEmpty { defaultRules() }
            .associateBy { it.type }
        val missing = RULE_TYPES.filter { it !in parsed }
        val defaults = defaultRules().associateBy { it.type }
        // 老版本的 audiolist.csv 只有 7 行，缺的方言/英文 14 类用默认规则（默认关闭）补齐
        val canonical = RULE_TYPES.map { type -> parsed[type] ?: defaults.getValue(type) }
        val extras = parsed.values.filter { it.type !in RULE_TYPES }
        val merged = canonical + extras
        // 顺手把补出来的 14 行写回文件，方便用户直接编辑 audiolist.csv
        if (missing.isNotEmpty()) {
            try {
                file.writeText(rulesCsv(merged), Charsets.UTF_8)
            } catch (_: Exception) {
            }
        }
        return merged
    }

    /** 读取内置 audiolist.csv 的文本；文件还不存在时给出默认规则的模板。 */
    fun rulesText(): String {
        val file = File(systemDir, "audiolist.csv")
        if (file.exists() && file.length() > 0) {
            // 先走一遍 loadRules：老文件缺的方言/英文行会在这里补齐并写回
            loadRules()
            return decodeCsv(file.readBytes())
        }
        return defaultRulesCsv()
    }

    /** 保存用户直接编辑后的 audiolist.csv（UTF-8）。 */
    fun writeRulesText(text: String) {
        val file = File(systemDir, "audiolist.csv")
        file.parentFile?.mkdirs()
        file.writeText(text, Charsets.UTF_8)
    }

    /** 用内置默认规则拼一份 CSV 模板，列数和解析逻辑保持一致。 */
    private fun defaultRulesCsv(): String = rulesCsv(defaultRules())

    private fun rulesCsv(rules: List<AudioRule>): String {
        val header = buildList {
            add("播报类型")
            add("是否播报")
            repeat(15) { add("音源${it + 1}") }
        }
        val rows = rules.map { rule ->
            buildList {
                add(rule.type)
                add(if (rule.enabled) "是" else "否")
                addAll(rule.slots)
            }
        }
        return (listOf(header) + rows).joinToString("\n") { row ->
            row.joinToString(",") { escapeCsv(it) }
        } + "\n"
    }

    /**
     * 查找语音文件，找不到返回 null（调用方静默跳过单个文件，不报错）。
     *
     * 查找规则（兼容厂家数据布局与 E/F 后缀音源）：
     * - 标准播报：先查线路专属目录 bus/<线路>/，再查公共目录 mp3/；
     * - 带 E 后缀的音源（如 出站音1E，双语播报常见）：mp3/ 没有时再去 mp3e/ 查
     *   「出站音1E.mp3」或去掉 E 的「出站音1.mp3」；
     * - 方言规则（variant="f"）查 mp3f/，英文规则（variant="e"）查 mp3e/；
     * - 文件名大小写不敏感，也兼容音源名本身已带 .mp3 后缀。
     */
    fun audioFile(name: String, variant: String = "", route: String = ""): File? {
        val cacheKey = "$variant\u0000$route\u0000$name"
        synchronized(audioIndexLock) {
            if (audioLookupCache.containsKey(cacheKey)) return audioLookupCache[cacheKey]
        }
        val found = resolveAudioFile(name, variant, route)
        synchronized(audioIndexLock) { audioLookupCache[cacheKey] = found }
        return found
    }

    private fun resolveAudioFile(name: String, variant: String, route: String): File? {
        val raw = name.trim().trim('"').trim()
        if (raw.isEmpty()) return null
        val safe = raw
            .replace("/", "_")
            .replace("\\", "_")
            .replace("..", "_")
        // 音源名自带扩展名时去掉，避免拼成 xxx.mp3.mp3
        val base = if (safe.endsWith(".mp3", ignoreCase = true)) safe.dropLast(4).trim() else safe
        if (base.isEmpty()) return null

        val routeName = route.trim()
        val routeDir = routeName.takeIf { it.isNotEmpty() }?.let { File(busDir, it) }
        val common = buildList {
            if (routeDir != null) add(routeDir)
            add(mp3Dir)
        }

        return when (variant) {
            "f" -> findAudioIn(listOf(mp3fDir) + common, suffixCandidates(base, 'F'))
            "e" -> findAudioIn(listOf(mp3eDir) + common, suffixCandidates(base, 'E'))
            else -> {
                // 普通话：线路专属 → 公共 mp3（原名匹配）
                findAudioIn(common, listOf(base))?.let { return it }
                // E 后缀素材（如 出站音1E）：允许放在 mp3e/（原名或去掉 E 的基本名）
                if (base.endsWith("E", ignoreCase = true)) {
                    findAudioIn(listOf(mp3eDir), suffixCandidates(base, 'E'))?.let { return it }
                }
                null
            }
        }
    }

    /** 带 E/F 后缀时同时准备「原名」和「去掉后缀的基础名」两种候选。 */
    private fun suffixCandidates(base: String, suffix: Char): List<String> {
        val list = mutableListOf(base)
        if (base.length > 1 && base.endsWith(suffix, ignoreCase = true)) {
            val stripped = base.dropLast(1).trim()
            if (stripped.isNotEmpty() && stripped != base) list.add(stripped)
        }
        return list
    }

    private fun findAudioIn(dirs: List<File>, names: List<String>): File? {
        for (name in names) {
            for (dir in dirs) {
                findAudio(dir, name)?.let { return it }
            }
        }
        return null
    }

    private fun findAudio(dir: File, base: String): File? {
        // 只查目录索引（O(1) 哈希），不再做 File.exists()/length() 系统调用：
        // 整条线路每个站都要查十几个音源，逐次 stat 累积起来就能把主线程卡到掉帧。
        // 索引只收录存在且非空的文件；导入/删除/改名时会整体失效重建。
        return indexOfAudioDir(dir)[base.lowercase()]
    }

    /** 取某个音频目录的索引；首次访问才 listFiles()，之后直接命中缓存。 */
    private fun indexOfAudioDir(dir: File): Map<String, File> {
        val path = dir.absolutePath
        synchronized(audioIndexLock) {
            audioIndex[path]?.let { return it }
        }
        // 目录扫描放在锁外，避免阻塞其它线程；重复构建一次也无害
        val map = buildAudioIndex(dir)
        synchronized(audioIndexLock) {
            return audioIndex.getOrPut(path) { map }
        }
    }

    private fun buildAudioIndex(dir: File): Map<String, File> {
        if (!dir.isDirectory) return emptyMap()
        val files = dir.listFiles() ?: return emptyMap()
        val map = HashMap<String, File>(files.size * 2)
        for (file in files) {
            if (!file.isFile || file.length() <= 0) continue
            val key = file.nameWithoutExtension.lowercase()
            if (!map.containsKey(key)) map[key] = file
        }
        return map
    }

    private fun warmAudioIndex() {
        indexOfAudioDir(mp3Dir)
        indexOfAudioDir(mp3fDir)
        indexOfAudioDir(mp3eDir)
    }

    /** 音频文件有增删改时调用，下一次查找会重建索引与结果缓存。 */
    private fun invalidateAudioIndex() {
        synchronized(audioIndexLock) {
            audioIndex.clear()
            audioLookupCache.clear()
        }
    }

    fun writeCsv(relativePath: String, bytes: ByteArray) {
        val file = File(context.filesDir, relativePath)
        file.parentFile?.mkdirs()
        file.writeBytes(csvToUtf8(bytes))
    }

    /** 线路编辑器保存：站台编号按当前顺序重新生成。 */
    fun writeStops(route: String, up: Boolean, stops: List<Stop>) {
        val dir = File(busDir, route)
        dir.mkdirs()
        val file = File(dir, "$route${if (up) "S" else "X"}.csv")
        val header = listOf(
            "站台编号", "报站语音", "站名", "经度", "纬度", "角度",
            "进站广告", "出站广告", "进站提示", "出站提示", "进站扩展", "出站扩展",
            "限速", "站前里程", "是否大站", "外音开否"
        )
        val text = buildString {
            append(header.joinToString(",")).append('\n')
            stops.forEachIndexed { index, stop ->
                val row = listOf(
                    (index + 1).toString(), stop.voice, stop.name,
                    coordText(stop.lon), coordText(stop.lat), coordText(stop.angle),
                    stop.adIn, stop.adOut, stop.tipIn, stop.tipOut,
                    stop.extIn, stop.extOut,
                    stop.limit.toString(), stop.distanceBefore.toString(),
                    stop.big, stop.external
                )
                append(row.joinToString(",") { escapeCsv(it) }).append('\n')
            }
        }
        file.writeText(text, Charsets.UTF_8)
    }

    /** 删除整条线路：上下行 CSV 以及目录里的转弯资料一起删掉。 */
    fun deleteRoute(route: String): Boolean {
        val dir = File(busDir, route)
        if (dir.isDirectory) {
            val deleted = dir.deleteRecursively()
            invalidateAudioIndex()
            return deleted
        }
        // 兜底：没有目录时按文件删
        val up = deleteRouteDirection(route, true)
        val down = deleteRouteDirection(route, false)
        return up || down
    }

    /** 删除一个方向，返回是否真的删掉了文件。 */
    fun deleteRouteDirection(route: String, up: Boolean): Boolean =
        routeFile(route, up)?.delete() == true

    /** 重命名线路：文件夹 + 里面的 S/X 文件一起改名。目标已存在时返回 false。 */
    fun renameRoute(oldName: String, newName: String): Boolean {
        if (oldName == newName) return true
        val oldDir = File(busDir, oldName)
        if (!oldDir.isDirectory) return false
        val newDir = File(busDir, newName)
        if (newDir.exists()) return false
        if (!oldDir.renameTo(newDir)) return false
        invalidateAudioIndex()
        listOf("S", "X").forEach { suffix ->
            val oldFile = newDir.listFiles { f ->
                f.isFile && f.name.equals("$oldName$suffix.csv", ignoreCase = true)
            }?.firstOrNull() ?: return@forEach
            oldFile.renameTo(File(newDir, "$newName$suffix.csv"))
        }
        return true
    }

    private fun coordText(value: Double): String =
        if (value == 0.0) "" else String.format(java.util.Locale.US, "%.4f", value)

    /**
     * 把某个站点的经纬度写回线路 CSV。
     * 传入的是十进制度（手机 GPS），CSV 里保存的是“度分”格式（DDMM.MMMM）。
     * 返回 true 表示写入成功。
     */
    fun updateStopCoordinate(route: String, up: Boolean, stopId: String, lat: Double, lon: Double): Boolean {
        val file = routeFile(route, if (hasDirection(route, up)) up else !up) ?: return false
        val rows = parseCsv(decodeCsv(file.readBytes())).toMutableList()
        if (rows.size < 2) return false

        val header = rows[0].map { it.trim().trim('"').replace("\uFEFF", "") }
        fun column(name: String, fallback: Int): Int =
            header.indexOf(name).takeIf { it >= 0 } ?: fallback
        val cId = column("站台编号", 0)
        val cLon = column("经度", 3)
        val cLat = column("纬度", 4)

        var changed = false
        for (i in 1 until rows.size) {
            val row = rows[i].toMutableList()
            if (row.getOrNull(cId)?.trim() != stopId) continue
            while (row.size <= maxOf(cLon, cLat)) row.add("")
            row[cLon] = decimalToDdMm(lon)
            row[cLat] = decimalToDdMm(lat)
            rows[i] = row
            changed = true
            break
        }
        if (!changed) return false

        val text = rows.joinToString("\n") { row -> row.joinToString(",") { escapeCsv(it) } }
        file.writeBytes(text.toByteArray(Charsets.UTF_8))
        return true
    }

    /** 十进制度 -> 度分格式（119.51097 -> 11930.6582）。 */
    private fun decimalToDdMm(value: Double): String {
        val sign = if (value < 0) -1.0 else 1.0
        val v = kotlin.math.abs(value)
        val degree = kotlin.math.floor(v)
        val minutes = (v - degree) * 60.0
        val ddmm = degree * 100.0 + minutes
        return String.format(java.util.Locale.US, "%.4f", sign * ddmm)
    }

    private fun escapeCsv(field: String): String {
        return if (field.contains(',') || field.contains('"') || field.contains('\n')) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else {
            field
        }
    }

    fun writeBinary(relativePath: String, bytes: ByteArray) {
        val file = File(context.filesDir, relativePath)
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        // 导入 mp3 后旧的目录索引就过期了
        if (relativePath.endsWith(".mp3", ignoreCase = true)) invalidateAudioIndex()
    }

    /** 把 bus/、mp3/、system/ 整体打包，写到用户选择的位置。 */
    suspend fun exportAll(uri: Uri): String = withContext(Dispatchers.IO) {
        val t = stringsFor(SettingsStore(context).load().language)
        val stream = context.contentResolver.openOutputStream(uri)
            ?: return@withContext t.exportCannotWrite
        var count = 0
        var bytes = 0L
        try {
            ZipOutputStream(stream.buffered()).use { zip ->
                listOf(
                    "bus" to busDir,
                    "mp3" to mp3Dir,
                    "mp3f" to mp3fDir,
                    "mp3e" to mp3eDir,
                    "system" to systemDir
                )
                    .forEach { (prefix, dir) ->
                        if (!dir.exists()) return@forEach
                        dir.walkTopDown()
                            .filter { it.isFile && it.length() > 0 }
                            .forEach { file ->
                                val rel = file.relativeTo(dir).invariantSeparatorsPath
                                zip.putNextEntry(ZipEntry("$prefix/$rel"))
                                file.inputStream().use { input -> input.copyTo(zip) }
                                zip.closeEntry()
                                count++
                                bytes += file.length()
                            }
                    }
            }
        } catch (e: Exception) {
            return@withContext t.failed(e.message ?: t.unknownError)
        }
        if (count == 0) t.exportNothing else t.exportDone(count, bytes / 1024 / 1024)
    }

    /** 简体 7 类的默认音源；方言/英文 14 类沿用同样的音源名（文件放 mp3f/、mp3e/），默认关闭。 */
    private fun defaultRules(): List<AudioRule> {
        val chinese = listOf(
            AudioRule("起点播报", true, listOf("起点音1", "线路名称", "起点音2", "起点站", "起点音3", "终点站", "起点音4", "途径站", "起点音5", "起点音6", "下一站", "出站扩展")),
            AudioRule("终点播报", true, listOf("进站广告", "终点音2", "终点站", "终点音4", "进站提示", "终点音5", "进站扩展")),
            AudioRule("终点预报", true, listOf("出站广告", "终点音1", "终点音2", "出站提示", "终点站", "终点音3", "出站扩展")),
            AudioRule("进站播报", true, listOf("进站音1", "进站广告", "本站", "进站音2", "进站提示", "进站音3")),
            AudioRule("出站播报", true, listOf("出站广告", "出站音1", "下一站", "出站提示", "出站音2", "出站扩展")),
            AudioRule("进站外音", true, listOf("进站外音1", "线路名称", "进站外音3", "终点站")),
            AudioRule("出站外音", true, listOf("进站外音1", "进站外音2", "终点站"))
        )
        val byType = chinese.associateBy { it.type }
        val map = chinese.associateBy { it.type }.toMutableMap()
        val variants = listOf(
            "起点播报" to ("方言起点" to "英文起点"),
            "终点播报" to ("方言终点" to "英文终点"),
            "终点预报" to ("方言终预" to "英文终预"),
            "进站播报" to ("方言进站" to "英文进站"),
            "出站播报" to ("方言出站" to "英文出站"),
            "进站外音" to ("方言进外" to "英文进外"),
            "出站外音" to ("方言出外" to "英文出外")
        )
        variants.forEach { (cnType, pair) ->
            val slots = byType[cnType]?.slots.orEmpty()
            map[pair.first] = AudioRule(pair.first, false, slots)
            map[pair.second] = AudioRule(pair.second, false, slots)
        }
        return RULE_TYPES.mapNotNull { map[it] }
    }

    companion object {
        /**
         * 音频目录索引缓存：目录绝对路径 → (文件名小写 → 文件)。
         * 进程级共享：BusViewModel、线路编辑器等各自的 DataStore 实例共用同一份索引，
         * 不会重复扫描 2000+ 个 mp3；任意一处导入/删除音频都会统一失效。
         */
        private val audioIndex = HashMap<String, Map<String, File>>()
        /** 单条音源查找结果缓存（含查不到的结果），同一音源名在整条线路规划里会重复出现很多次 */
        private val audioLookupCache = HashMap<String, File?>()
        private val audioIndexLock = Any()
    }

}
