package eg.nadeef.cleaner.ui.screens

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eg.nadeef.cleaner.domain.DuplicateGroup
import eg.nadeef.cleaner.domain.SizeFormat
import eg.nadeef.cleaner.ui.LocalT
import eg.nadeef.cleaner.ui.components.ConfirmDialog
import eg.nadeef.cleaner.ui.components.Note
import eg.nadeef.cleaner.ui.components.SectionCard
import eg.nadeef.cleaner.ui.components.Thumb
import eg.nadeef.cleaner.vm.AppViewModel

@Composable
fun DuplicatesScreen(
    vm: AppViewModel,
    onRequestPermission: () -> Unit,
    onDelete: (List<Uri>) -> Unit
) {
    val t = LocalT.current
    val lang = t.lang
    val state by vm.dupes.collectAsStateWithLifecycle()
    val hasPermission by vm.hasPermission.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (hasPermission && !state.scanned && !state.scanning) vm.scanDuplicates()
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Note(t["dupes_intro"])
            Note(t.f("dupes_min_size_note", SizeFormat.bytes(32L * 1024, lang)))

            if (!hasPermission) {
                SectionCard {
                    Text(t["dupes_no_permission"], style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onRequestPermission) { Text(t["permission_btn"]) }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { vm.scanDuplicates() }, enabled = !state.scanning) {
                        Text(if (state.scanned) t["rescan"] else t["scan"])
                    }
                    if (state.groups.isNotEmpty()) {
                        OutlinedButton(onClick = { vm.selectExtras() }) { Text(t["dupes_pick_extra"]) }
                    }
                }

                if (state.scanning) {
                    val fraction = if (state.toHash > 0) {
                        state.hashed.toFloat() / state.toHash.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        t.f("dupes_scanning_files", "${state.hashed}/${state.toHash}"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (state.scanned && state.groups.isEmpty()) {
                    Note(t["nothing_found"])
                }

                if (state.groups.isNotEmpty()) {
                    Text(
                        t.f("dupes_groups_found", state.groups.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        t.f("dupes_wasted", SizeFormat.bytes(state.wasted, lang)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    state.groups.take(120).forEach { group ->
                        GroupCard(
                            group = group,
                            selected = state.selected,
                            onToggle = { vm.toggleSelected(it) }
                        )
                    }
                }
            }

            state.messageKey?.let { key ->
                val args: Array<String> = if (key == "junk_cache_cleared") {
                    state.messageArgs.map { SizeFormat.bytes(it.toLongOrNull() ?: 0L, lang) }.toTypedArray()
                } else {
                    state.messageArgs.toTypedArray()
                }
                Note(if (args.isEmpty()) t[key] else t.f(key, *args))
            }
            Spacer(Modifier.height(12.dp))
        }

        if (state.selected.isNotEmpty()) {
            Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            t.f("selected_n", state.selected.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            SizeFormat.bytes(state.selectedBytes, lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { vm.clearSelection() }) { Text(t["cancel"]) }
                    Spacer(Modifier.width(6.dp))
                    Button(onClick = { confirm = true }) { Text(t["delete"]) }
                }
            }
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = t["dupes_confirm_title"],
            text = t.f(
                "dupes_confirm_text",
                state.selected.size.toString(),
                SizeFormat.bytes(state.selectedBytes, lang)
            ),
            confirmLabel = t["dupes_delete_selected"],
            dismissLabel = t["cancel"],
            onConfirm = {
                confirm = false
                onDelete(vm.selectedUris())
            },
            onDismiss = { confirm = false }
        )
    }
}

@Composable
private fun GroupCard(
    group: DuplicateGroup,
    selected: Set<Long>,
    onToggle: (Long) -> Unit
) {
    val t = LocalT.current
    val lang = t.lang
    SectionCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                t.f("dupes_copies", group.items.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                t.f("dupes_wasted", SizeFormat.bytes(group.wasted, lang)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        group.items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(item.id) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = item.id in selected, onCheckedChange = { onToggle(item.id) })
                Thumb(uriString = item.uriString, mime = item.mime)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        SizeFormat.bytes(item.size, lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
