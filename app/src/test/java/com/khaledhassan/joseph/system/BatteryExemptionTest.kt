package com.khaledhassan.joseph.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryExemptionTest {
    @Test fun saidOnlyWhenKnownToBeOffTheAllowlistAndOn() {
        assertTrue(BatteryExemption.notice(granted = false, on = true))
        assertFalse(BatteryExemption.notice(granted = true, on = true))
        assertFalse(BatteryExemption.notice(granted = null, on = true))
        assertFalse(BatteryExemption.notice(granted = false, on = false))
    }
}
