package eg.nadeef.cleaner.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import eg.nadeef.cleaner.text.Lang
import eg.nadeef.cleaner.ui.LocalT
import eg.nadeef.cleaner.ui.components.SectionCard
import eg.nadeef.cleaner.vm.AppViewModel

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val t = LocalT.current
    val lang by vm.lang.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard(title = t["settings_lang"]) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = lang == Lang.AR, onClick = { vm.setLang(Lang.AR) }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = lang == Lang.AR, onClick = { vm.setLang(Lang.AR) })
                Text(t["settings_ar"], style = MaterialTheme.typography.bodyLarge)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = lang == Lang.EN, onClick = { vm.setLang(Lang.EN) }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = lang == Lang.EN, onClick = { vm.setLang(Lang.EN) })
                Text(t["settings_en"], style = MaterialTheme.typography.bodyLarge)
            }
        }

        SectionCard(title = t["settings_theme"]) {
            listOf(0 to "settings_system", 1 to "settings_light", 2 to "settings_dark").forEach { (value, key) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = theme == value, onClick = { vm.setTheme(value) }),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = theme == value, onClick = { vm.setTheme(value) })
                    Text(t[key], style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
