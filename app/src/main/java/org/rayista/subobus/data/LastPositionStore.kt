package org.rayista.subobus.data

import android.content.Context

/** 上次退出时的位置：线路、方向（是否上行）、站点下标。 */
data class LastPosition(
    val route: String,
    val up: Boolean,
    val station: Int
)

/**
 * 记忆上次停留的线路 / 方向 / 站点，下次启动时恢复。
 * 单独一个小 SharedPreferences 文件，不和设置项混在一起。
 */
class LastPositionStore(context: Context) {
    private val prefs = context.getSharedPreferences("subo_last_position", Context.MODE_PRIVATE)
    private var cache: LastPosition? = null

    fun load(): LastPosition? {
        cache?.let { return it }
        val route = prefs.getString("route", null)?.trim().orEmpty()
        if (route.isEmpty()) return null
        val value = LastPosition(
            route = route,
            up = prefs.getBoolean("up", true),
            station = prefs.getInt("station", 0).coerceAtLeast(0)
        )
        cache = value
        return value
    }

    fun save(route: String, up: Boolean, station: Int) {
        val value = LastPosition(route.trim(), up, station.coerceAtLeast(0))
        if (value.route.isEmpty()) return
        if (value == cache) return
        cache = value
        prefs.edit()
            .putString("route", value.route)
            .putBoolean("up", value.up)
            .putInt("station", value.station)
            .apply()
    }
}
