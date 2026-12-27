package org.rayista.subobus.data

/**
 * audiolist.csv 的全部 21 类播报：简体 7 类 + 方言 7 类 + 英文 7 类。
 * 顺序固定，和 CSV 行顺序、设置页里的勾选列表保持一致。
 */
val RULE_TYPES: List<String> = listOf(
    "起点播报", "终点播报", "终点预报", "进站播报", "出站播报", "进站外音", "出站外音",
    "方言起点", "方言终预", "方言终点", "方言进站", "方言出站", "方言进外", "方言出外",
    "英文起点", "英文终预", "英文终点", "英文进站", "英文出站", "英文进外", "英文出外"
)

/** 方言 / 英文默认不勾选（没有对应语音时勾了也只会静默跳过，默认关更直观）。 */
val RULE_TYPES_DEFAULT_OFF: Set<String> = RULE_TYPES.drop(7).toSet()

fun defaultRuleEnabled(type: String): Boolean = type !in RULE_TYPES_DEFAULT_OFF

/**
 * 规则对应的语音目录：
 * - 方言 → mp3f/
 * - 英文 → mp3e/
 * - 其余 → mp3/
 */
fun ruleVariant(type: String): String = when {
    type.startsWith("方言") -> "f"
    type.startsWith("英文") -> "e"
    else -> ""
}
