package eg.nadeef.cleaner.ui.screens

import android.content.Intent
import android.net.Uri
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
import eg.nadeef.cleaner.data.MediaFile
import eg.nadeef.cleaner.domain.SizeFormat
import eg.nadeef.cleaner.ui.LocalT
import eg.nadeef.cleaner.ui.components.ConfirmDialog
import eg.nadeef.cleaner.ui.components.Note
import eg.nadeef.cleaner.ui.components.SectionCard
import eg.nadeef.cleaner.ui.components.Thumb
import eg.nadeef.cleaner.vm.AppViewModel

@Composable
fun LargeFilesScreen(
    vm: AppViewModel,
    onRequestPermission: () -> Unit,
    onDelete: (List<Uri>) -> Unit
) {
    val t = LocalT.current
    val lang = t.lang
    val state by vm.large.collectAsStateWithLifecycle()
    val hasPermission by vm.hasPermission.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<MediaFile?>(null) }

    LaunchedEffect(Unit) {
        if (hasPermission && !state.scanned && !state.scanning) vm.scanLarge()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Note(t["large_intro"])

        if (!hasPermission) {
            SectionCard {
                Text(t["permission_needed"], style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onRequestPermission) { Text(t["permission_btn"]) }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { vm.scanLarge() }, enabled = !state.scanning) {
                    Text(if (state.scanned) t["rescan"] else t["scan"])
                }
            }
            if (state.scanning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (state.scanned && state.files.isEmpty()) Note(t["large_none"])

            state.files.forEach { file ->
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Thumb(uriString = file.uri.toString(), mime = file.mime)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                file.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${SizeFormat.bytes(file.size, lang)} · ${file.folder ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val mime = file.mime ?: "*/*"
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(file.uri, mime)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(intent) }
                        }) { Text(t["open"]) }
                        TextButton(onClick = { pendingDelete = file }) { Text(t["delete"]) }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    val target = pendingDelete
    if (target != null) {
        ConfirmDialog(
            title = t["dupes_confirm_title"],
            text = t.f("dupes_confirm_text", "1", SizeFormat.bytes(target.size, lang)),
            confirmLabel = t["delete"],
            dismissLabel = t["cancel"],
            onConfirm = {
                pendingDelete = null
                onDelete(listOf(target.uri))
            },
            onDismiss = { pendingDelete = null }
        )
    }
}
