package com.yexingyu.howtocook.tv.logic

import com.yexingyu.howtocook.tv.data.Tip
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/**
 * 0.4.0「每日小贴士」：按 `yyyyMMdd` 日期种子从 tips 列表（内置包 19 篇）确定性选一篇。
 *
 * 约定：
 * - 纯函数、无 Android 依赖；不改 tips 顺序，只返回 `tips[index]`；
 * - 同一天 → 同一篇（跨进程 / 重启 / 换页面都一致）；不同天 → 按日期种子散列，变化自然；
 * - tips 为空返回 null（不崩）。
 */
object TipOfDay {

    /** 空列表返回 null；否则按日期确定性挑一篇。 */
    fun pick(tips: List<Tip>, date: LocalDate): Tip? = pickByKey(tips, dateKey(date))

    fun pick(tips: List<Tip>, year: Int, month: Int, day: Int): Tip? =
        pickByKey(tips, dateKey(year, month, day))

    /** 已有 `yyyyMMdd` 整数日期键（如 20260115）时直接挑。 */
    fun pickByKey(tips: List<Tip>, dateKey: Int): Tip? {
        if (tips.isEmpty()) return null
        return tips[indexFor(tips.size, dateKey)]
    }

    /**
     * 按「今天」挑一篇（本地时区；[clock] 可注入，便于测试）。
     *
     * minSdk 26 注意：这里必须用 API 26 就存在的 `Instant.atZone(zone).toLocalDate()`，
     * 不能用 `LocalDate.ofInstant(Instant, ZoneId)`（Java 9 / Android API 34+，真机 Android 11 会
     * `NoSuchMethodError`，JVM 单测发现不了）。
     */
    fun pickToday(
        tips: List<Tip>,
        zone: ZoneId = ZoneId.systemDefault(),
        clock: () -> Long = { System.currentTimeMillis() },
    ): Tip? = pick(tips, Instant.ofEpochMilli(clock()).atZone(zone).toLocalDate())

    /** 日期键 → 下标（0..size-1）；size ≤ 0 时返回 0。 */
    fun indexFor(size: Int, dateKey: Int): Int {
        if (size <= 0) return 0
        return Random(seedFor(dateKey)).nextInt(size)
    }

    /** `yyyyMMdd` 日期键 → 随机种子（散列乘法打散相邻日期，避免顺序日期的种子高度相关）。 */
    fun seedFor(dateKey: Int): Long = dateKey.toLong() * 2_654_435_761L + 0x9E3779B9L

    fun dateKey(date: LocalDate): Int = dateKey(date.year, date.monthValue, date.dayOfMonth)

    fun dateKey(year: Int, month: Int, day: Int): Int = year * 10_000 + month * 100 + day
}
