package com.example.lensinspect.content

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BeatClockTest {

    @Test
    fun `拍内相位落在 0 到 1`() {
        val clock = BeatClock()
        clock.start(1_000L, 100L)
        assertEquals(0f, clock.fraction(1_000L), 0.0001f)
        assertEquals(0.5f, clock.fraction(1_050L), 0.0001f)
        assertTrue(clock.fraction(1_099L) < 1f)
        assertEquals(0f, clock.fraction(1_100L), 0.0001f)
    }

    @Test
    fun `起点之前相位为零`() {
        val clock = BeatClock()
        clock.start(5_000L, 100L)
        assertEquals(0f, clock.fraction(4_000L), 0.0001f)
    }

    @Test
    fun `beatAt 按绝对时间递增`() {
        val clock = BeatClock()
        clock.start(1_000L, 80L)
        assertEquals(1_160L, clock.beatAt(2))
        assertEquals(1_800L, clock.beatAt(10))
    }

    @Test
    fun `advanceTo 跳过已错过的拍而不补发`() {
        val clock = BeatClock()
        clock.start(1_000L, 100L)
        assertEquals(1_300L, clock.advanceTo(1_300L, 1_290L))
        // 已越过 1300 与 1400，直接跳到 1500，不补发积压拍
        assertEquals(1_500L, clock.advanceTo(1_300L, 1_450L))
        // 正好落在拍点上时顺延到下一拍
        assertEquals(1_600L, clock.advanceTo(1_500L, 1_500L))
    }

    @Test
    fun `每拍迟到 3ms 时 20 拍仍锁定绝对时间轴`() {
        val clock = BeatClock()
        clock.start(0L, 83L)
        var index = 1L
        var target = clock.beatAt(index)
        val targets = mutableListOf<Long>()
        repeat(20) {
            targets += target
            index++
            // 每拍实际迟到 3ms 才调用 advanceTo
            target = clock.advanceTo(clock.beatAt(index), target + 3L)
        }
        targets.zipWithNext().forEach { (a, b) ->
            assertTrue("绝对拍点间隔应保持 83ms，实际 ${b - a}", abs((b - a) - 83L) <= 5L)
        }
    }
}
