package com.stormgrafx.emulator

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import android.system.Os
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import com.stormgrafx.emulator.data.GrafxPrefs
import com.stormgrafx.emulator.data.StormUserStorage
import com.stormgrafx.emulator.ui.theme.AppOrientationManager
import com.stormgrafx.emulator.ui.theme.AppThemeManager
import java.io.File

class StormGrafxApplication : Application() {
    companion object {
        const val NOTIFICATION_CHANNEL_ID_APP_UPDATES = "channel_app_updates"

        @Volatile
        lateinit var instance: StormGrafxApplication
            private set

        fun appString(@StringRes resId: Int, vararg formatArgs: Any): String {
            val ctx = localizedContext()
            return if (formatArgs.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *formatArgs)
        }

        fun localizedContext(): Context {
            val app = instance
            val appLocales = AppCompatDelegate.getApplicationLocales()
            val locale = if (!appLocales.isEmpty) appLocales[0] else null
            if (locale == null) return app
            val conf = Configuration(app.resources.configuration)
            conf.setLocales(LocaleList(locale))
            return app.createConfigurationContext(conf)
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        // Must execute BEFORE any native library or Vulkan driver loads (GRAFX-035)
        configureMesaAndPanvkEnvironment()
        GrafxPrefs.init(this)
        AppOrientationManager.registerLifecycleCallbacks(this)
        AppThemeManager.init(this)
        createNotificationChannels()
        StormUserStorage.ensureAndMigrateAsync(this)
    }

    private fun configureMesaAndPanvkEnvironment() {
        runCatching {
            val xdgCache = File(cacheDir, "mesa_cache").apply { mkdirs() }
            val homeDir = File(filesDir, "home").apply { mkdirs() }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                Os.setenv("HOME", homeDir.absolutePath, false)
                Os.setenv("XDG_CACHE_HOME", xdgCache.absolutePath, false)
                Os.setenv("MESA_SHADER_CACHE_DIR", xdgCache.absolutePath, false)
                Os.setenv("PAN_I_WANT_A_BROKEN_VULKAN_DRIVER", "1", false)
                Os.setenv("MESA_NO_ERROR", "1", false)
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val updatesChannel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID_APP_UPDATES,
                getString(R.string.update_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            manager.createNotificationChannel(updatesChannel)
        }
    }
}
