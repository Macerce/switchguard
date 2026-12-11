package com.macerce.switchguard.api

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraSampleSizeTest {
    @Test fun smallImageIsNotScaled() = assertEquals(1, CameraNet.sampleSize(1280, 720, 1920))
    @Test fun fourKToFullHd() = assertEquals(2, CameraNet.sampleSize(3840, 2160, 1920))
    @Test fun fourKToTile() = assertEquals(4, CameraNet.sampleSize(3840, 2160, 640))
    @Test fun portraitUsesLongSide() = assertEquals(4, CameraNet.sampleSize(2160, 3840, 640))
    @Test fun unknownBounds() = assertEquals(1, CameraNet.sampleSize(-1, -1, 640))
}
