package ru.pogosian.kazik.client

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import ru.pogosian.kazik.client.business.settings.ThemeMode
import ru.pogosian.kazik.client.infrastructure.repository.KeyValueStore

private class UserDefaultsStore : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun get(key: String): String? = defaults.stringForKey(key)

    override fun set(key: String, value: String?) {
        if (value == null) defaults.removeObjectForKey(key) else defaults.setObject(value, forKey = key)
    }
}

private val container by lazy { AppContainer(UserDefaultsStore(), host = "localhost", player = IosSoundPlayer()) }

@Suppress("ktlint:standard:function-naming")
fun MainViewController(): UIViewController = ComposeUIViewController { App(container) { theme, _ -> applyTheme(theme) } }

private fun applyTheme(theme: ThemeMode) {
    val style = when (theme) {
        ThemeMode.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
        ThemeMode.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
        ThemeMode.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
    }
    UIApplication.sharedApplication.windows.forEach { (it as UIWindow).overrideUserInterfaceStyle = style }
}
