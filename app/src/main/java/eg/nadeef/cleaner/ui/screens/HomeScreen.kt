package eg.nadeef.cleaner.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eg.nadeef.cleaner.domain.SizeFormat
import eg.nadeef.cleaner.domain.slices
import eg.nadeef.cleaner.ui.LocalT
import eg.nadeef.cleaner.ui.Screen
import eg.nadeef.cleaner.ui.components.LegendDot
import eg.nadeef.cleaner.ui.components.Note
import eg.nadeef.cleaner.ui.components.SectionCard
import eg.nadeef.cleaner.ui.components.StackedBar
import eg.nadeef.cleaner.vm.AppViewModel

@Composable
fun HomeScreen(vm: AppViewModel, onOpen: (Screen) -> Unit, onRequestPermission: () -> Unit) {
    val t = LocalT.current
    val lang = t.lang
    val summary by vm.storage.collectAsStateWithLifecycle()
    val dupes by vm.dupes.collectAsStateWithLifecycle()
    val large by vm.large.collectAsStateWithLifecycle()
    val junk by vm.junk.collectAsStateWithLifecycle()
    val battery by vm.battery.collectAsStateWithLifecycle()
    val hasPermission by vm.hasPermission.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.ensureScanned()
        vm.refreshStorage()
        vm.refreshBattery()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = t["tagline"],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionCard(title = t["home_storage_title"]) {
            val s = summary
            if (s == null || s.totalBytes <= 0L) {
                Text(t["scanning"], style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    text = t.f(
                        "home_used_of",
                        SizeFormat.bytes(s.usedBytes, lang),
                        SizeFormat.bytes(s.totalBytes, lang)
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = t.f("home_free", SizeFormat.bytes(s.freeBytes, lang)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                StackedBar(s.slices())
                s.slices().filter { it.bytes > 0L }.forEach { slice ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LegendDot(Color(slice.colorArgb))
                        Spacer(Modifier.width(8.dp))
                        Text(t[slice.labelKey], style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            SizeFormat.bytes(slice.bytes, lang),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Text(
            text = t["home_tools"],
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        ToolCard(
            icon = Icons.Outlined.ContentCopy,
            title = t["card_dupes"],
            subtitle = t["card_dupes_sub"],
            trailing = when {
                dupes.scanning -> t["scanning"]
                dupes.scanned -> SizeFormat.bytes(dupes.wasted, lang)
                else -> null
            },
            onClick = { onOpen(Screen.Duplicates) }
        )
        ToolCard(
            icon = Icons.Outlined.Folder,
            title = t["card_large"],
            subtitle = t["card_large_sub"],
            trailing = if (large.scanned) large.files.size.toString() else null,
            onClick = { onOpen(Screen.Large) }
        )
        ToolCard(
            icon = Icons.Outlined.CleaningServices,
            title = t["card_junk"],
            subtitle = t["card_junk_sub"],
            trailing = if (junk.scanned) {
                SizeFormat.bytes(
                    junk.cacheBytes + junk.emptyFiles.sumOf { it.size } + junk.tempFiles.sumOf { it.size },
                    lang
                )
            } else null,
            onClick = { onOpen(Screen.Junk) }
        )
        ToolCard(
            icon = Icons.Outlined.BatteryFull,
            title = t["card_battery"],
            subtitle = t["card_battery_sub"],
            trailing = battery?.let { "${it.levelPercent}%" },
            onClick = { onOpen(Screen.Battery) }
        )
        ToolCard(
            icon = Icons.Outlined.HelpOutline,
            title = t["card_why"],
            subtitle = t["card_why_sub"],
            trailing = null,
            onClick = { onOpen(Screen.Why) }
        )

        if (!hasPermission) {
            SectionCard {
                Text(t["permission_needed"], style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onRequestPermission) { Text(t["permission_btn"]) }
            }
        }

        Note(t["bat_note"])
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ToolCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailing != null) {
                Text(
                    trailing,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
