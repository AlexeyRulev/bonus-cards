package ru.alexeyrulev.bonuscards.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class LumaRotatorTest {
    // Исходный кадр 2×3:  a b / c d / e f
    private val src = byteArrayOf(1, 2, 3, 4, 5, 6)

    @Test fun rotate90Clockwise() {
        val r = LumaRotator.rotate(src, 2, 3, 90)
        assertEquals(3, r.width)
        assertEquals(2, r.height)
        // e c a / f d b
        assertArrayEquals(byteArrayOf(5, 3, 1, 6, 4, 2), r.data)
    }

    @Test fun rotate180() {
        val r = LumaRotator.rotate(src, 2, 3, 180)
        assertEquals(2, r.width)
        assertEquals(3, r.height)
        assertArrayEquals(byteArrayOf(6, 5, 4, 3, 2, 1), r.data)
    }

    @Test fun rotate270Clockwise() {
        val r = LumaRotator.rotate(src, 2, 3, 270)
        assertEquals(3, r.width)
        assertEquals(2, r.height)
        // b d f / a c e
        assertArrayEquals(byteArrayOf(2, 4, 6, 1, 3, 5), r.data)
    }

    @Test fun rotateZeroAndNegative() {
        assertArrayEquals(src, LumaRotator.rotate(src, 2, 3, 0).data)
        assertArrayEquals(src, LumaRotator.rotate(src, 2, 3, 360).data)
        // -90 = 270
        assertArrayEquals(byteArrayOf(2, 4, 6, 1, 3, 5), LumaRotator.rotate(src, 2, 3, -90).data)
    }

    @Test fun invalidInputIsReturnedAsIs() {
        val r = LumaRotator.rotate(byteArrayOf(1), 2, 3, 90)
        assertEquals(2, r.width)
        assertEquals(3, r.height)
        assertArrayEquals(byteArrayOf(1), r.data)
    }
}
