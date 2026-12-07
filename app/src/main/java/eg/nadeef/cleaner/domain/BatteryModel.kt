package eg.nadeef.cleaner.domain

/**
 * Battery facts exactly as the system reports them, plus the advice rules.
 * interpret() is pure so the rules are unit-tested.
 */

enum class BatteryHealth { GOOD, OVERHEAT, COLD, DEAD, OVER_VOLTAGE, UNSPECIFIED_FAILURE, FAILURE, UNKNOWN }

enum class ChargeSource { NONE, AC, USB, WIRELESS, DOCK }

enum class ChargeStatus { CHARGING, DISCHARGING, FULL, NOT_CHARGING, UNKNOWN }

enum class Severity { GOOD, INFO, WARN }

data class Advice(val id: String, val severity: Severity)

data class BatteryReading(
    val levelPercent: Int,
    val status: ChargeStatus,
    val source: ChargeSource,
    val temperatureC: Float,
    val voltageMv: Int,
    val health: BatteryHealth,
    val technology: String?,
    val chargeCounterUah: Long?,
    val currentNowUa: Long?
)

object BatteryInsight {

    const val HOT_C = 43f
    const val WARM_C = 38f
    const val CHARGING_HOT_C = 40f
    const val LOW_PERCENT = 15

    fun interpret(r: BatteryReading): List<Advice> {
        val out = ArrayList<Advice>()
        val charging = r.status == ChargeStatus.CHARGING || r.status == ChargeStatus.FULL

        if (r.temperatureC >= HOT_C) {
            out.add(Advice("adv_heat", Severity.WARN))
        } else if (r.temperatureC >= WARM_C) {
            out.add(Advice("adv_warm", Severity.INFO))
        }

        when (r.health) {
            BatteryHealth.OVERHEAT, BatteryHealth.DEAD, BatteryHealth.FAILURE,
            BatteryHealth.OVER_VOLTAGE, BatteryHealth.UNSPECIFIED_FAILURE ->
                out.add(Advice("adv_health_bad", Severity.WARN))
            BatteryHealth.GOOD -> out.add(Advice("adv_health_ok", Severity.GOOD))
            BatteryHealth.COLD, BatteryHealth.UNKNOWN -> Unit
        }

        if (charging && r.levelPercent >= 100) {
            out.add(Advice("adv_unplug_full", Severity.INFO))
        }
        if (charging && r.temperatureC >= CHARGING_HOT_C && r.temperatureC < HOT_C) {
            out.add(Advice("adv_charging_hot", Severity.WARN))
        }
        if (!charging && r.levelPercent in 1..LOW_PERCENT) {
            out.add(Advice("adv_low_battery", Severity.INFO))
        }
        if (out.none { it.severity == Severity.WARN }) {
            out.add(Advice("adv_all_good", Severity.GOOD))
        }
        return out
    }

    fun temperatureText(c: Float): String = String.format(java.util.Locale.US, "%.1f", c)

    fun voltsText(mv: Int): String = String.format(java.util.Locale.US, "%.2f V", mv / 1000.0)

    fun chargeCounterText(uah: Long?): String? =
        uah?.takeIf { it > 0 }?.let { "${it / 1000} mAh" }

    fun currentText(ua: Long?): String? {
        if (ua == null || ua == 0L || ua == Long.MIN_VALUE) return null
        val ma = ua / 1000.0
        return String.format(java.util.Locale.US, "%.0f mA", ma)
    }
}
