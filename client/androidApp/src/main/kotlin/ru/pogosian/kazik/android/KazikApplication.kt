package ru.pogosian.kazik.android

import android.app.Application
import ru.pogosian.kazik.client.appContainer

class KazikApplication : Application() {
    val container by lazy { appContainer(this, BuildConfig.SERVER_HOST) }
}
