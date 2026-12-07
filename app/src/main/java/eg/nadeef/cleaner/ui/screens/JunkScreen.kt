package eg.nadeef.cleaner.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eg.nadeef.cleaner.domain.SizeFormat
import eg.nadeef.cleaner.ui.LocalT
import eg.nadeef.cleaner.ui.components.ConfirmDialog
import eg.nadeef.cleaner.ui.components.Note
import eg.nadeef.cleaner.ui.components.SectionCard
import eg.nadeef.cleaner.ui.components.Thumb
import eg.nadeef.cleaner.vm.AppViewModel

@Composable
fun JunkScreen(
    vm: AppViewModel,
    onRequestPermission: () -> Unit,
    onDelete: (List<Uri>) -> Unit
) {
    val t = LocalT.current
    val lang = t.lang
    val state by vm.junk.collectAsStateWithLifecycle()
    val hasPermission by vm.hasPermission.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirmFiles by remember { mutableStateOf(false) }
    var confirmDirs by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            vm.findEmptyDirs(uri)
        }
    }

    LaunchedEffect(Unit) {
        if (!state.scanned && !state.scanning) vm.scanJunk()
    }

    val junkFiles = state.emptyFiles + state.tempFiles

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Note(t["junk_intro"])

        // Own cache: a real, complete clear.
        SectionCard(title = t["junk_cache"]) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    SizeFormat.bytes(state.cacheBytes, lang),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { vm.clearCache() }) { Text(t["junk_cache_clear"]) }
            }
        }

        if (!hasPermission) {
            SectionCard {
                Text(t["permission_needed"], style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onRequestPermission) { Text(t["permission_btn"]) }
            }
        }

        SectionCard(title = t["junk_empty_files"]) {
            if (state.emptyFiles.isEmpty()) {
                Note(t["nothing_found"])
            } else {
                state.emptyFiles.take(15).forEach { file ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Thumb(uriString = file.uri.toString(), mime = file.mime, size = 36.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            file.name,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        SectionCard(title = t["junk_temp_files"]) {
            if (state.tempFiles.isEmpty()) {
                Note(t["nothing_found"])
            } else {
                state.tempFiles.take(15).forEach { file ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Thumb(uriString = file.uri.toString(), mime = file.mime, size = 36.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            file.name,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            SizeFormat.bytes(file.size, lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (junkFiles.isNotEmpty()) {
                Button(onClick = { confirmFiles = true }) { Text(t["delete"]) }
            }
        }

        SectionCard(title = t["junk_folders_title"]) {
            Note(t["junk_folders_intro"])
            Button(onClick = { folderPicker.launch(null) }) { Text(t["junk_pick_folder"]) }
            if (state.foldersScanned) {
                Text(
                    t.f("junk_folders_found", state.emptyDirs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                state.emptyDirs.take(15).forEach { dir ->
                    Text(
                        "· ${dir.name ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.emptyDirs.isNotEmpty()) {
                    Button(onClick = { confirmDirs = true }) { Text(t["delete"]) }
                }
            }
        }

        SectionCard(title = t["junk_other_apps"]) {
            Note(t["junk_other_apps_note"])
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }) { Text(t["junk_open_settings"]) }
        }

        state.messageKey?.let { key ->
            val args: Array<String> = when (key) {
                "junk_cache_cleared" -> state.messageArgs
                    .map { SizeFormat.bytes(it.toLongOrNull() ?: 0L, lang) }
                    .toTypedArray()
                else -> state.messageArgs.toTypedArray()
            }
            Note(if (args.isEmpty()) t[key] else t.f(key, *args))
        }
        Spacer(Modifier.height(12.dp))
    }

    if (confirmFiles) {
        val total = junkFiles.sumOf { it.size }
        ConfirmDialog(
            title = t["dupes_confirm_title"],
            text = t.f("dupes_confirm_text", junkFiles.size.toString(), SizeFormat.bytes(total, lang)),
            confirmLabel = t["delete"],
            dismissLabel = t["cancel"],
            onConfirm = {
                confirmFiles = false
                onDelete(vm.junkUris())
            },
            onDismiss = { confirmFiles = false }
        )
    }

    if (confirmDirs) {
        ConfirmDialog(
            title = t["dupes_confirm_title"],
            text = t.f("junk_folders_found", state.emptyDirs.size),
            confirmLabel = t["delete"],
            dismissLabel = t["cancel"],
            onConfirm = {
                confirmDirs = false
                vm.deleteEmptyDirs()
            },
            onDismiss = { confirmDirs = false }
        )
    }
}
