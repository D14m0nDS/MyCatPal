package com.mycatpal.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ImageSizeTest {
    @Test
    fun `a landscape photo is scaled so its width is 1024`() {
        assertEquals(ImageSize(1024, 768), targetImageSize(ImageSize(4000, 3000)))
    }

    @Test
    fun `a portrait photo is scaled so its height is 1024`() {
        assertEquals(ImageSize(768, 1024), targetImageSize(ImageSize(3000, 4000)))
    }

    @Test
    fun `a square photo becomes 1024 by 1024`() {
        assertEquals(ImageSize(1024, 1024), targetImageSize(ImageSize(2048, 2048)))
    }

    @Test
    fun `the short side is rounded to the nearest pixel`() {
        // 1080 × 1024 / 1920 = 576; 1001 × 1024 / 3000 = 341.67 → 342
        assertEquals(ImageSize(1024, 576), targetImageSize(ImageSize(1920, 1080)))
        assertEquals(ImageSize(1024, 342), targetImageSize(ImageSize(3000, 1001)))
    }

    @Test
    fun `a photo at or below the limit keeps its size`() {
        assertEquals(ImageSize(1024, 700), targetImageSize(ImageSize(1024, 700)))
        assertEquals(ImageSize(640, 480), targetImageSize(ImageSize(640, 480)))
        assertEquals(ImageSize(1, 1), targetImageSize(ImageSize(1, 1)))
    }

    @Test
    fun `a photo just above the limit is scaled down`() {
        assertEquals(ImageSize(1024, 1023), targetImageSize(ImageSize(1025, 1024)))
    }

    @Test
    fun `a very narrow photo keeps at least one pixel`() {
        assertEquals(ImageSize(1, 1024), targetImageSize(ImageSize(1, 5000)))
        assertEquals(ImageSize(1024, 1), targetImageSize(ImageSize(9000, 2)))
    }

    @Test
    fun `a custom longest side is respected`() {
        assertEquals(ImageSize(256, 128), targetImageSize(ImageSize(1000, 500), maxLongSide = 256))
    }

    @Test
    fun `sizes must be positive`() {
        assertThrows(IllegalArgumentException::class.java) { ImageSize(0, 10) }
        assertThrows(IllegalArgumentException::class.java) { ImageSize(10, -1) }
        assertThrows(IllegalArgumentException::class.java) { targetImageSize(ImageSize(10, 10), maxLongSide = 0) }
    }
}
