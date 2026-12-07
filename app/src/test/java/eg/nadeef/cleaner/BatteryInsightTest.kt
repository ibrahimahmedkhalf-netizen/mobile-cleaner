package eg.nadeef.cleaner

import eg.nadeef.cleaner.domain.BatteryHealth
import eg.nadeef.cleaner.domain.BatteryInsight
import eg.nadeef.cleaner.domain.BatteryReading
import eg.nadeef.cleaner.domain.ChargeSource
import eg.nadeef.cleaner.domain.ChargeStatus
import eg.nadeef.cleaner.domain.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryInsightTest {

    private fun reading(
        level: Int = 60,
        status: ChargeStatus = ChargeStatus.DISCHARGING,
        source: ChargeSource = ChargeSource.NONE,
        temp: Float = 30f,
        health: BatteryHealth = BatteryHealth.GOOD
    ) = BatteryReading(
        levelPercent = level,
        status = status,
        source = source,
        temperatureC = temp,
        voltageMv = 4200,
        health = health,
        technology = "Li-ion",
        chargeCounterUah = 3_000_000,
        currentNowUa = -450_000
    )

    private fun ids(r: BatteryReading) = BatteryInsight.interpret(r).map { it.id }

    @Test
    fun healthyDischargingPhoneGetsOnlyPositiveAdvice() {
        val ids = ids(reading())
        assertTrue(ids.contains("adv_health_ok"))
        assertTrue(ids.contains("adv_all_good"))
        assertFalse(ids.contains("adv_heat"))
    }

    @Test
    fun hotBatteryWarnsAndSkipsTheAllGoodLine() {
        val advice = BatteryInsight.interpret(reading(temp = 44f))
        assertTrue(advice.any { it.id == "adv_heat" && it.severity == Severity.WARN })
        assertFalse(advice.any { it.id == "adv_all_good" })
    }

    @Test
    fun warmButSafeBatteryIsOnlyInformational() {
        val advice = BatteryInsight.interpret(reading(temp = 39f))
        assertTrue(advice.any { it.id == "adv_warm" && it.severity == Severity.INFO })
    }

    @Test
    fun degradedHealthPointsToARepairShop() {
        val advice = BatteryInsight.interpret(reading(health = BatteryHealth.OVERHEAT))
        assertTrue(advice.any { it.id == "adv_health_bad" && it.severity == Severity.WARN })
    }

    @Test
    fun fullAndPluggedInSuggestsUnplugging() {
        val advice = BatteryInsight.interpret(
            reading(level = 100, status = ChargeStatus.FULL, source = ChargeSource.AC)
        )
        assertTrue(advice.any { it.id == "adv_unplug_full" })
    }

    @Test
    fun chargingWhileHotIsFlagged() {
        val advice = BatteryInsight.interpret(
            reading(level = 40, status = ChargeStatus.CHARGING, source = ChargeSource.AC, temp = 41f)
        )
        assertTrue(advice.any { it.id == "adv_charging_hot" && it.severity == Severity.WARN })
    }

    @Test
    fun lowBatteryIsMentionedOnce() {
        val advice = BatteryInsight.interpret(reading(level = 10))
        assertEquals(1, advice.count { it.id == "adv_low_battery" })
    }

    @Test
    fun formattingHelpersMatchTheSystemUnits() {
        assertEquals("41.5", BatteryInsight.temperatureText(41.5f))
        assertEquals("4.20 V", BatteryInsight.voltsText(4200))
        assertEquals("3000 mAh", BatteryInsight.chargeCounterText(3_000_000))
        assertEquals("-450 mA", BatteryInsight.currentText(-450_000))
        assertEquals(null, BatteryInsight.currentText(0))
    }
}
