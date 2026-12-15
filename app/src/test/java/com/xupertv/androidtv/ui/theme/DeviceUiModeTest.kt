package com.xupertv.androidtv.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceUiModeTest {

    @Test
    fun phonePortrait_isPhoneAndCompactPhone() {
        val mode = computeDeviceUiMode(
            isTvDevice = false,
            screenWidthDp = 360,
            screenHeightDp = 800,
            smallestScreenWidthDp = 360
        )
        assertFalse(mode.isTv)
        assertTrue(mode.isPhone)
        assertFalse(mode.isLandscape)
        assertTrue(mode.isCompactWidth)
        assertTrue(mode.isCompactPhone)
    }

    @Test
    fun phoneLandscape_remainsPhoneAndNeverSwitchesToTv() {
        val mode = computeDeviceUiMode(
            isTvDevice = false,
            screenWidthDp = 800,
            screenHeightDp = 360,
            smallestScreenWidthDp = 360
        )
        assertFalse(mode.isTv)
        assertTrue(mode.isPhone)
        assertTrue(mode.isLandscape)
        assertFalse(mode.isCompactWidth)
        assertFalse(mode.isCompactPhone)
    }

    @Test
    fun tabletPortrait_isNotTvAndNotCompactPhone() {
        val mode = computeDeviceUiMode(
            isTvDevice = false,
            screenWidthDp = 768,
            screenHeightDp = 1024,
            smallestScreenWidthDp = 768
        )
        assertFalse(mode.isTv)
        assertTrue(mode.isPhone)
        assertFalse(mode.isLandscape)
        assertFalse(mode.isCompactWidth)
        assertFalse(mode.isCompactPhone)
    }

    @Test
    fun androidTv_720p_isTvAndNotPhone() {
        val mode = computeDeviceUiMode(
            isTvDevice = true,
            screenWidthDp = 960,
            screenHeightDp = 540,
            smallestScreenWidthDp = 540
        )
        assertTrue(mode.isTv)
        assertFalse(mode.isPhone)
        assertTrue(mode.isLandscape)
        assertFalse(mode.isCompactWidth)
        assertFalse(mode.isCompactPhone)
    }
}
