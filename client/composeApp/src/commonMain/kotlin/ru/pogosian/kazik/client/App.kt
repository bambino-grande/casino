package ru.pogosian.kazik.client

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.svg.SvgDecoder
import ru.pogosian.kazik.client.business.settings.ThemeMode
import ru.pogosian.kazik.client.presentation.MainNavigation
import ru.pogosian.kazik.client.presentation.auth.LoginScreen
import ru.pogosian.kazik.client.presentation.auth.LoginViewModel
import ru.pogosian.kazik.client.presentation.components.KazikTheme

@Composable
fun App(container: AppContainer, onTheme: (ThemeMode, Boolean) -> Unit = { _, _ -> }) {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context).components { add(SvgDecoder.Factory()) }.build()
    }
    val settings by container.settingsService.settings.collectAsStateWithLifecycle()
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    LaunchedEffect(settings.theme, dark) { onTheme(settings.theme, dark) }
    KazikTheme(dark) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val session by container.authService.session.collectAsStateWithLifecycle()
            val username = session?.username
            if (username == null) {
                LoginScreen(viewModel { LoginViewModel(container.authService) })
            } else {
                key(username) { MainNavigation(container, username) }
            }
        }
    }
}
