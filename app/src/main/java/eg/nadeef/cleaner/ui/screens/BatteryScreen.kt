package eg.nadeef.cleaner.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eg.nadeef.cleaner.domain.BatteryInsight
import eg.nadeef.cleaner.domain.BatteryReading
import eg.nadeef.cleaner.domain.ChargeSource
import eg.nadeef.cleaner.domain.ChargeStatus
import eg.nadeef.cleaner.domain.Severity
import eg.nadeef.cleaner.text.Lang
import eg.nadeef.cleaner.text.T
import eg.nadeef.cleaner.ui.LocalT
import eg.nadeef.cleaner.ui.components.Note
import eg.nadeef.cleaner.ui.components.SectionCard
import eg.nadeef.cleaner.ui.components.StatRow
import eg.nadeef.cleaner.vm.AppViewModel

private fun durationText(ms: Long, lang: Lang): String {
    val minutes = ms / 60000
    val h = minutes / 60
    val m = minutes % 60
    return if (lang == Lang.EN) "${h}h ${m}m" else "${h}س ${m}د"
}

private fun statusText(t: T, reading: BatteryReading): String = when (reading.status) {
    ChargeStatus.CHARGING -> t["bat_charging"]
    ChargeStatus.DISCHARGING -> t["bat_discharging"]
    ChargeStatus.FULL -> t["bat_full"]
    ChargeStatus.NOT_CHARGING -> t["bat_not_charging"]
    ChargeStatus.UNKNOWN -> t["bat_unknown"]
}

private fun sourceText(t: T, reading: BatteryReading): String = when (reading.source) {
    ChargeSource.AC -> t["bat_source_ac"]
    ChargeSource.USB -> t["bat_source_usb"]
    ChargeSource.WIRELESS -> t["bat_source_wireless"]
    ChargeSource.DOCK -> t["bat_source_dock"]
    ChargeSource.NONE -> t["bat_source_none"]
}

private fun healthText(t: T, reading: BatteryReading): String = when (reading.health) {
    eg.nadeef.cleaner.domain.BatteryHealth.GOOD -> t["bat_health_good"]
    eg.nadeef.cleaner.domain.BatteryHealth.OVERHEAT -> t["bat_health_overheat"]
    eg.nadeef.cleaner.domain.BatteryHealth.COLD -> t["bat_health_cold"]
    eg.nadeef.cleaner.domain.BatteryHealth.DEAD -> t["bat_health_dead"]
    eg.nadeef.cleaner.domain.BatteryHealth.OVER_VOLTAGE -> t["bat_health_over_voltage"]
    eg.nadeef.cleaner.domain.BatteryHealth.UNSPECIFIED_FAILURE -> t["bat_health_failure"]
    eg.nadeef.cleaner.domain.BatteryHealth.FAILURE -> t["bat_health_failure"]
    eg.nadeef.cleaner.domain.BatteryHealth.UNKNOWN -> t["bat_health_unspecified"]
}

@Composable
fun BatteryScreen(vm: AppViewModel) {
    val t = LocalT.current
    val lang = t.lang
    val reading by vm.battery.collectAsStateWithLifecycle()
    val screenOn by vm.screenOnMillis.collectAsStateWithLifecycle()
    val usageAccess by vm.usageAccess.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.refreshBattery() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val r = reading
        if (r == null) {
            SectionCard { Text(t["bat_unknown"], style = MaterialTheme.typography.bodyMedium) }
        } else {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${r.levelPercent}%",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            statusText(t, r),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AssistChip(
                        onClick = { vm.refreshBattery() },
                        label = { Text(t["rescan"]) }
                    )
                }
                LinearProgressIndicator(
                    progress = { r.levelPercent / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionCard(title = t["bat_title"]) {
                StatRow(t["bat_level"], "${r.levelPercent}%")
                StatRow(t["bat_status"], statusText(t, r))
                StatRow(t["bat_source"], sourceText(t, r))
                StatRow(t["bat_temp"], "${BatteryInsight.temperatureText(r.temperatureC)} °C")
                StatRow(t["bat_voltage"], BatteryInsight.voltsText(r.voltageMv))
                StatRow(t["bat_health"], healthText(t, r))
                r.technology?.let { StatRow(t["bat_tech"], it) }
                StatRow(
                    t["bat_charge_counter"],
                    BatteryInsight.chargeCounterText(r.chargeCounterUah) ?: t["bat_unknown"]
                )
                StatRow(
                    t["bat_current"],
                    BatteryInsight.currentText(r.currentNowUa) ?: t["bat_unknown"]
                )
            }

            SectionCard(title = t["bat_screen_on"]) {
                if (usageAccess && screenOn != null) {
                    Text(
                        durationText(screenOn ?: 0L, lang),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Note(t["bat_screen_on_note"])
                } else {
                    Text(t["bat_unknown"], style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }) { Text(t["bat_grant_usage"]) }
                }
            }

            SectionCard(title = t["bat_advice"]) {
                BatteryInsight.interpret(r).forEach { advice ->
                    val color: Color = when (advice.severity) {
                        Severity.WARN -> MaterialTheme.colorScheme.error
                        Severity.GOOD -> MaterialTheme.colorScheme.primary
                        Severity.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = when (advice.id) {
                            "adv_heat", "adv_warm" ->
                                t.f(advice.id, BatteryInsight.temperatureText(r.temperatureC))
                            else -> t[advice.id]
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = color
                    )
                }
            }

            Note(t["bat_note"])
        }
        Spacer(Modifier.height(12.dp))
    }
}
