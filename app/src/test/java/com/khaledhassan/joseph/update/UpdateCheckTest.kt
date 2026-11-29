package com.khaledhassan.joseph.update

import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {

    /** WorkManager refuses a periodic job shorter than fifteen minutes and
     *  quietly raises it, so the number here must not claim less. */
    @Test
    fun theBackgroundLookIsNotShorterThanWorkManagerAllows() {
        assertTrue(UpdateCheck.EVERY_MINUTES >= 15L)
    }

    @Test
    fun theLookAtStartIsFresherThanTheBackgroundLook() {
        assertTrue(UpdateCheck.FRESH_MS < UpdateCheck.EVERY_MINUTES * 60_000L)
    }
}
