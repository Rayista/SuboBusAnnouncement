package org.rayista.subobus.announce

import org.rayista.subobus.data.AudioRule
import org.rayista.subobus.data.DataStore
import org.rayista.subobus.data.Stop
import org.rayista.subobus.data.ruleVariant
import java.io.File

/** 播放声道：分离声道实验功能用。 */
enum class PlayChannel { BOTH, LEFT, RIGHT }

/** 一个待播放的音频，带自己的声道。 */
data class AudioCue(
    val file: File,
    val channel: PlayChannel = PlayChannel.BOTH
)

/**
 * 一次“项目”的播报：例如一次进站播报，里面可能有好几个 mp3 要按顺序播。
 */
data class AnnouncementStep(
    val type: String,
    val cues: List<AudioCue>,
    val detail: String,
    val stopIndex: Int
) {
    /** 兼容只关心文件列表的调用。 */
    val files: List<File> get() = cues.map { it.file }
}

/**
 * 把 audiolist.csv 的规则翻译成具体要播放的 mp3 列表。
 * 找不到音频就直接跳过，不抛异常。
 */
class AnnouncementPlanner(private val data: DataStore) {

    fun build(
        route: String,
        stops: List<Stop>,
        rules: List<AudioRule>,
        separateChannels: Boolean = false
    ): List<AnnouncementStep> {
        if (stops.isEmpty()) return emptyList()

        val ruleMap = rules.associateBy { it.type }
        val steps = mutableListOf<AnnouncementStep>()

        fun slotsOf(type: String, stopIndex: Int): List<String> {
            val rule = ruleMap[type] ?: return emptyList()
            if (!rule.enabled) return emptyList() // 标为“否”的规则整条跳过
            val result = mutableListOf<String>()
            for (slot in rule.slots) {
                if (slot == "途径站") {
                    // 只取线路 CSV 中“是否大站”标为大站的站点语音；没有就忽略
                    stops.filter { it.big == "大站" }.forEach { result.add(it.voice) }
                } else {
                    resolve(slot, route, stops, stopIndex)?.let { result.add(it) }
                }
            }
            return result
        }

        fun cuesOf(type: String, stopIndex: Int): List<AudioCue> =
            slotsOf(type, stopIndex)
                .mapNotNull { data.audioFile(it, ruleVariant(type), route) }
                .map { AudioCue(it, channelFor(type, separateChannels)) }

        /** 一类播报的语音：普通话 → 方言 → 英文（后两类默认关闭，开了才播）。 */
        fun cuesWithVariants(type: String, stopIndex: Int): List<AudioCue> {
            val pair = VARIANT_PAIRS[type]
            val cues = mutableListOf<AudioCue>()
            cues.addAll(cuesOf(type, stopIndex))
            if (pair != null) {
                cues.addAll(cuesOf(pair.first, stopIndex))
                cues.addAll(cuesOf(pair.second, stopIndex))
            }
            return cues
        }

        fun finish(type: String, cues: List<AudioCue>, stopIndex: Int) {
            // 没有任何可播音频就不生成这一步，避免出现空的播报
            if (cues.isEmpty()) return
            val detail = cues.joinToString(" → ") { it.file.nameWithoutExtension }
            steps.add(AnnouncementStep(type, cues, detail, stopIndex))
        }

        /** 进站播报 + 进站外音 是同一步：先播进站播报，再播进站外音（方言/英文跟在各自后面）。 */
        fun addArrival(stopIndex: Int) {
            val cues = mutableListOf<AudioCue>()
            cues.addAll(cuesWithVariants("进站播报", stopIndex))
            if (stops[stopIndex].external == "是") {
                cues.addAll(cuesWithVariants("进站外音", stopIndex))
            }
            finish("进站播报", cues, stopIndex)
        }

        // 起点播报也允许带方言/英文
        finish("起点播报", cuesWithVariants("起点播报", 0), 0)

        for (i in 1 until stops.size) {
            val previous = i - 1
            // 起点播报后直接进第二站的进站播报，不再插入出站播报/出站外音
            if (i > 1) {
                // 出站和进站一样是强绑定的一步：先播外音，再播出站播报，不需要手动推进
                val mainType = if (i == stops.size - 1) "终点预报" else "出站播报"
                val cues = mutableListOf<AudioCue>()
                if (stops[previous].external == "是") {
                    cues.addAll(cuesWithVariants("出站外音", previous))
                }
                cues.addAll(cuesWithVariants(mainType, previous))
                finish(mainType, cues, previous)
            }
            // 终点站不播进站外音和进站播报，直接交给终点播报
            if (i == stops.size - 1) continue
            addArrival(i)
        }

        val last = stops.size - 1
        finish("终点播报", cuesWithVariants("终点播报", last), last)
        return steps
    }

    /** 分离声道时：外音全部走左声道，其余播报（含方言/英文）全部走右声道。 */
    private fun channelFor(type: String, separate: Boolean): PlayChannel {
        if (!separate) return PlayChannel.BOTH
        return when (type) {
            "进站外音", "出站外音", "方言进外", "方言出外", "英文进外", "英文出外" -> PlayChannel.LEFT
            "起点播报", "终点播报", "终点预报", "进站播报", "出站播报",
            "方言起点", "方言终点", "方言终预", "方言进站", "方言出站",
            "英文起点", "英文终点", "英文终预", "英文进站", "英文出站" -> PlayChannel.RIGHT
            else -> PlayChannel.BOTH
        }
    }

    private companion object {
        /** 简体类型 →（方言类型, 英文类型） */
        val VARIANT_PAIRS = mapOf(
            "起点播报" to ("方言起点" to "英文起点"),
            "终点播报" to ("方言终点" to "英文终点"),
            "终点预报" to ("方言终预" to "英文终预"),
            "进站播报" to ("方言进站" to "英文进站"),
            "出站播报" to ("方言出站" to "英文出站"),
            "进站外音" to ("方言进外" to "英文进外"),
            "出站外音" to ("方言出外" to "英文出外")
        )
    }

    private fun resolve(token: String, route: String, stops: List<Stop>, index: Int): String? {
        if (token.isBlank()) return null
        val stop = stops.getOrNull(index)

        val value = when (token) {
            "线路名称" -> route
            "起点站" -> stops.firstOrNull()?.voice
            "终点站" -> stops.lastOrNull()?.voice
            "本站" -> stop?.voice
            "下一站" -> stops.getOrNull(index + 1)?.voice
            "进站广告" -> pick(stop?.adIn, token)
            "出站广告" -> pick(stop?.adOut, token)
            "进站提示" -> pick(stop?.tipIn, token)
            "出站提示" -> pick(stop?.tipOut, token)
            "进站扩展" -> pick(stop?.extIn, token)
            "出站扩展" -> pick(stop?.extOut, token)
            else -> token
        }
        return value?.takeIf { it.isNotBlank() }
    }

    private fun pick(custom: String?, fallback: String): String =
        if (custom.isNullOrBlank()) fallback else custom
}
