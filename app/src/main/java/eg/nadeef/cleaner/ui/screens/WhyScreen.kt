package eg.nadeef.cleaner.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import eg.nadeef.cleaner.BuildConfig
import eg.nadeef.cleaner.ui.LocalT
import eg.nadeef.cleaner.ui.components.Note
import eg.nadeef.cleaner.ui.components.SectionCard

@Composable
fun WhyScreen() {
    val t = LocalT.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(title = t["why_title"]) {
            listOf("why_1", "why_2", "why_3", "why_4", "why_5", "why_6").forEach { key ->
                Text(
                    text = t[key],
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = t.f("why_version", BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
        Note(t["why_license"])
        Spacer(Modifier.height(12.dp))
    }
}
