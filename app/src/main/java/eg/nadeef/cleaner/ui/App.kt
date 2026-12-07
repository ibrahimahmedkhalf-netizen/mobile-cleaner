package eg.nadeef.cleaner.ui

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import eg.nadeef.cleaner.text.Lang
import eg.nadeef.cleaner.text.T
import eg.nadeef.cleaner.ui.screens.BatteryScreen
import eg.nadeef.cleaner.ui.screens.DuplicatesScreen
import eg.nadeef.cleaner.ui.screens.HomeScreen
import eg.nadeef.cleaner.ui.screens.JunkScreen
import eg.nadeef.cleaner.ui.screens.LargeFilesScreen
import eg.nadeef.cleaner.ui.screens.SettingsScreen
import eg.nadeef.cleaner.ui.screens.WhyScreen
import eg.nadeef.cleaner.ui.theme.NadeefTheme
import eg.nadeef.cleaner.vm.AppViewModel

enum class Screen { Home, Duplicates, Large, Junk, Battery, Why, Settings }

val LocalT = staticCompositionLocalOf { T(Lang.AR) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NadeefApp(vm: AppViewModel = viewModel()) {
    val lang by vm.lang.collectAsStateWithLifecycle()
    val themeMode by vm.theme.collectAsStateWithLifecycle()
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val t = remember(lang) { T(lang) }

    NadeefTheme(darkTheme = dark) {
        CompositionLocalProvider(
            LocalT provides t,
            LocalLayoutDirection provides if (lang == Lang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            var screen by remember { mutableStateOf(Screen.Home) }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { vm.onPermissionResult() }

            val trashLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartIntentSenderForResult()
            ) { result -> vm.onTrashResult(result.resultCode == Activity.RESULT_OK) }

            val deleteMedia: (List<Uri>) -> Unit = { uris ->
                val sender = vm.trashIntent(uris)
                if (sender != null) {
                    trashLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } else {
                    vm.deleteDirect(uris)
                }
            }

            BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

            val title = when (screen) {
                Screen.Home -> t["app_name"]
                Screen.Duplicates -> t["dupes_title"]
                Screen.Large -> t["large_title"]
                Screen.Junk -> t["junk_title"]
                Screen.Battery -> t["bat_title"]
                Screen.Why -> t["why_title"]
                Screen.Settings -> t["settings"]
            }

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(title, fontWeight = FontWeight.SemiBold) },
                        navigationIcon = {
                            if (screen != Screen.Home) {
                                IconButton(onClick = { screen = Screen.Home }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = t["back"])
                                }
                            }
                        },
                        actions = {
                            if (screen == Screen.Home) {
                                IconButton(onClick = { screen = Screen.Settings }) {
                                    Icon(Icons.Outlined.Settings, contentDescription = t["settings"])
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (screen) {
                        Screen.Home -> HomeScreen(
                            vm = vm,
                            onOpen = { screen = it },
                            onRequestPermission = { permissionLauncher.launch(vm.permissionsToRequest()) }
                        )
                        Screen.Duplicates -> DuplicatesScreen(
                            vm = vm,
                            onRequestPermission = { permissionLauncher.launch(vm.permissionsToRequest()) },
                            onDelete = deleteMedia
                        )
                        Screen.Large -> LargeFilesScreen(
                            vm = vm,
                            onRequestPermission = { permissionLauncher.launch(vm.permissionsToRequest()) },
                            onDelete = deleteMedia
                        )
                        Screen.Junk -> JunkScreen(
                            vm = vm,
                            onRequestPermission = { permissionLauncher.launch(vm.permissionsToRequest()) },
                            onDelete = deleteMedia
                        )
                        Screen.Battery -> BatteryScreen(vm = vm)
                        Screen.Why -> WhyScreen()
                        Screen.Settings -> SettingsScreen(vm = vm)
                    }
                }
            }
        }
    }
}
