package com.example.chararchive

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.delay
import java.util.Locale

sealed interface Screen {
    data object Library : Screen
    data object Settings : Screen
    data class SectionInfo(val sectionId: Long) : Screen
    data class Characters(val sectionId: Long) : Screen
    data class Profile(val characterId: Long) : Screen
    data class Edit(val field: Field, val id: Long = 0) : Screen
}

enum class Field(val maxLength: Int, val required: Boolean) {
    NEW_SECTION(60, true),
    SECTION_TITLE(60, true),
    SECTION_DESCRIPTION(2000, false),
    NEW_CHARACTER(40, true),
    CHARACTER_NAME(40, true),
    CHARACTER_DESCRIPTION(2000, false),
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val repo = Repo(app)
    val stack = mutableStateListOf<Screen>(Screen.Library)
    var splash by mutableStateOf(true)
    var dark by mutableStateOf(prefs.getBoolean("dark", false))
        private set

    var version by mutableIntStateOf(0)
        private set

    val lang: String get() = prefs.getString("lang", "en")!!

    fun refresh() { version++ }
    fun open(screen: Screen) { stack.add(screen) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    fun changeDark(value: Boolean) {
        dark = value
        prefs.edit().putBoolean("dark", value).apply()
    }

    fun saveLang(value: String) {
        prefs.edit().putString("lang", value).commit()
    }
}

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        val lang = newBase.getSharedPreferences("settings", MODE_PRIVATE).getString("lang", "en")!!
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(Locale.forLanguageTag(lang))
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DisposableEffect(vm.dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { vm.dark },
                )
                onDispose {}
            }

            ArchiveTheme(vm.dark) {
                LaunchedEffect(Unit) {
                    if (vm.splash) {
                        delay(1000)
                        vm.splash = false
                    }
                }
                Crossfade(targetState = vm.splash, animationSpec = tween(300), label = "splash") { splash ->
                    if (splash) Splash() else AppContent(vm)
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun Splash() {
    Box(Modifier.fillMaxSize().background(colors.bg), contentAlignment = Alignment.Center) {
        Image(
            painterResource(R.drawable.splashscreen), "CharArchive",
            Modifier.fillMaxWidth(0.66f), contentScale = ContentScale.FillWidth,
        )
    }
}

@androidx.compose.runtime.Composable
private fun AppContent(vm: AppViewModel) {
    BackHandler(enabled = vm.stack.size > 1) { vm.back() }
    when (val screen = vm.stack.last()) {
        Screen.Library -> LibraryScreen(vm)
        Screen.Settings -> SettingsScreen(vm)
        is Screen.SectionInfo -> SectionScreen(vm, screen.sectionId)
        is Screen.Characters -> CharactersScreen(vm, screen.sectionId)
        is Screen.Profile -> ProfileScreen(vm, screen.characterId)
        is Screen.Edit -> EditScreen(vm, screen.field, screen.id)
    }
}
