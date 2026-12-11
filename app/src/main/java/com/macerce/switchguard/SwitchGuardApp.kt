package com.macerce.switchguard

import android.app.Application
import android.content.Context
import com.macerce.switchguard.core.AppLanguage
import com.macerce.switchguard.data.CrashLog

/** Android 12 ve altında seçili dili uygulama bağlamına uygular; çökmeleri yerel olarak kaydeder; arka planda belleği bırakır. */
class SwitchGuardApp : Application() {
    override fun attachBaseContext(base: Context) = super.attachBaseContext(AppLanguage.wrap(base))

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        com.macerce.switchguard.api.LocalLan.network = { com.macerce.switchguard.ui.currentSsid(this) }
    }

    /** Arayüz gizlenince (ve bellek baskısında) yalnız ekran için tutulan önbellekleri bırak; servis çalışmaya devam eder. */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) com.macerce.switchguard.ui.clearTileCache()
    }
}
