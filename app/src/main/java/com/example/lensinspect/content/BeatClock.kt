package com.example.lensinspect.content

/**
 * 绝对时间节拍时钟。
 *
 * 触觉、节奏柱、剖面波纹都从同一个 `t0 + intervalMs * n` 推导相位，
 * 不再各自 `delay(intervalMs)` 累加。即使协程调度或帧率抖动，
 * 三者仍落在同一拍点上；错过的拍直接跳过，不补发积压震动。
 *
 * 纯 Kotlin，无 Android 依赖，可单测。
 */
class BeatClock(intervalMs: Long = DEFAULT_INTERVAL_MS) {

    var intervalMs: Long = intervalMs.coerceAtLeast(MIN_INTERVAL_MS)
        private set

    /** 节拍起点（绝对毫秒，调用方传入 uptimeMillis）。 */
    var t0: Long = 0L
        private set

    fun start(nowMs: Long, intervalMs: Long = this.intervalMs) {
        this.intervalMs = intervalMs.coerceAtLeast(MIN_INTERVAL_MS)
        t0 = nowMs
    }

    /** 当前拍内进度 [0, 1)。 */
    fun fraction(nowMs: Long): Float {
        val elapsed = nowMs - t0
        if (elapsed <= 0L) return 0f
        return (elapsed % intervalMs).toFloat() / intervalMs
    }

    /** 第 [beatIndex] 拍的绝对时刻。 */
    fun beatAt(beatIndex: Long): Long = t0 + beatIndex * intervalMs

    /**
     * 把拍点对齐回绝对时间轴：若 [nextAt] 已被越过，直接跳到未来最近一拍，
     * 避免 `delay(intervalMs)` 累加造成的相位漂移与补拍。
     */
    fun advanceTo(nextAt: Long, nowMs: Long): Long {
        if (nextAt > nowMs) return nextAt
        val skipped = (nowMs - nextAt) / intervalMs + 1L
        return nextAt + skipped * intervalMs
    }

    companion object {
        const val MIN_INTERVAL_MS = 40L
        const val DEFAULT_INTERVAL_MS = 240L
    }
}
