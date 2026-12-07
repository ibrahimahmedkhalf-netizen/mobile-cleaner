package eg.nadeef.cleaner.data

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Process
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import eg.nadeef.cleaner.domain.BatteryHealth
import eg.nadeef.cleaner.domain.BatteryReading
import eg.nadeef.cleaner.domain.ChargeSource
import eg.nadeef.cleaner.domain.ChargeStatus

/** Real battery facts only: what BatteryManager and the sticky battery intent report. */
class BatteryRepository(private val context: Context) {

    fun read(): BatteryReading? {
        val intent: Intent? = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
        val statusInt = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val voltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)

        val bm = context.getSystemService(BatteryManager::class.java)
        val chargeCounter = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            ?.takeIf { it > 0 }?.toLong()
        val currentNow = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            ?.takeIf { it != Long.MIN_VALUE && it != 0L }

        if (percent < 0) return null

        return BatteryReading(
            levelPercent = percent,
            status = when (statusInt) {
                BatteryManager.BATTERY_STATUS_CHARGING -> ChargeStatus.CHARGING
                BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargeStatus.DISCHARGING
                BatteryManager.BATTERY_STATUS_FULL -> ChargeStatus.FULL
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> ChargeStatus.NOT_CHARGING
                else -> ChargeStatus.UNKNOWN
            },
            source = when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> ChargeSource.AC
                BatteryManager.BATTERY_PLUGGED_USB -> ChargeSource.USB
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> ChargeSource.WIRELESS
                BatteryManager.BATTERY_PLUGGED_DOCK -> ChargeSource.DOCK
                else -> ChargeSource.NONE
            },
            temperatureC = if (tempTenths == Int.MIN_VALUE) 0f else tempTenths / 10f,
            voltageMv = voltage,
            health = when (healthInt) {
                BatteryManager.BATTERY_HEALTH_GOOD -> BatteryHealth.GOOD
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryHealth.OVERHEAT
                BatteryManager.BATTERY_HEALTH_COLD -> BatteryHealth.COLD
                BatteryManager.BATTERY_HEALTH_DEAD -> BatteryHealth.DEAD
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryHealth.OVER_VOLTAGE
                BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryHealth.UNSPECIFIED_FAILURE
                else -> BatteryHealth.UNKNOWN
            },
            technology = tech,
            chargeCounterUah = chargeCounter,
            currentNowUa = currentNow
        )
    }

    fun hasUsageAccess(): Boolean = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = ops.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
        )
        mode == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    /**
     * Screen-on time over the last 24 hours, summed from Android's own
     * screen-interactive events. Null when usage access was not granted.
     */
    fun screenOnMillis24h(): Long? {
        if (!hasUsageAccess()) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val end = System.currentTimeMillis()
        val begin = end - 24L * 60 * 60 * 1000
        val events = runCatching { usm.queryEvents(begin, end) }.getOrNull() ?: return null
        var total = 0L
        var since: Long? = null
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            when (event.eventType) {
                UsageEvents.Event.SCREEN_INTERACTIVE -> since = event.timeStamp
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    since?.let { total += (event.timeStamp - it).coerceAtLeast(0) }
                    since = null
                }
            }
        }
        since?.let { total += (System.currentTimeMillis() - it).coerceAtLeast(0) }
        return total
    }
}
