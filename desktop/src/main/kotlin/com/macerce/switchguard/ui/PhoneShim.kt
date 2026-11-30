@file:Suppress("unused", "UNUSED_PARAMETER")

package com.macerce.switchguard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.staticCompositionLocalOf
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.desktop.AppGraph
import com.macerce.switchguard.desktop.ui.LocalStrings
import kotlinx.coroutines.flow.StateFlow

/**
 * Telefondan taşınan arayüz kodu (paket `com.macerce.switchguard.ui`) için Android karşılıkları. Böylece kural
 * düzenleyicisi, alanlar, yerel ağ ekleme gibi büyük ekranlar telefondakiyle aynı dosyadan gelir (bkz. SYNC.md):
 * `R.string.x` = metin anahtarı, `stringResource` = [LocalStrings], `Store.get(context)` = uygulamanın Store'u,
 * `MonitorService` / `HelperControl` = [com.macerce.switchguard.desktop.engine.MonitorEngine].
 */
object PhoneShim {
    @Volatile lateinit var graph: AppGraph
}

private fun k(id: Int): String = com.macerce.switchguard.RKeys.key(id)

/** Android `Context` yerine: masaüstünde tek uygulama örneği vardır. */
object DesktopContext {
    val applicationContext: DesktopContext get() = this
    val resources: DesktopResources get() = DesktopResources
    fun getString(id: Int): String = PhoneShim.graph.strings()[k(id)]
    fun getString(id: Int, vararg args: Any): String = PhoneShim.graph.strings().format(k(id), *args)
}

typealias Context = DesktopContext

object DesktopResources {
    fun getString(id: Int): String = PhoneShim.graph.strings()[k(id)]
    fun getString(id: Int, vararg args: Any): String = PhoneShim.graph.strings().format(k(id), *args)
    fun getQuantityString(id: Int, count: Int, vararg args: Any): String = PhoneShim.graph.strings().plural(k(id), count, *args)
    fun getStringArray(id: Int): Array<String> = PhoneShim.graph.strings().array(k(id)).toTypedArray()
}

val LocalContext = staticCompositionLocalOf { DesktopContext }
val LocalResources = staticCompositionLocalOf { DesktopResources }

fun Store.Companion.get(context: Any?): Store = PhoneShim.graph.store

@Composable
@ReadOnlyComposable
fun stringResource(id: Int): String = LocalStrings.current[k(id)]

@Composable
@ReadOnlyComposable
fun stringResource(id: Int, vararg args: Any): String = LocalStrings.current.format(k(id), *args)

@Composable
@ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int, vararg args: Any): String = LocalStrings.current.plural(k(id), count, *args)

@Composable
@ReadOnlyComposable
fun pluralStringResource(id: Int, count: Int): String = LocalStrings.current.plural(k(id), count, count)

@Composable
@ReadOnlyComposable
fun stringArrayResource(id: Int): Array<String> = LocalStrings.current.array(k(id)).toTypedArray()

@Composable
fun <T> StateFlow<T>.collectAsStateWithLifecycle(): State<T> = collectAsState()

/** Masaüstünde sistem "geri" tuşu yok; düzenleyicilerin kendi geri düğmesi ve Esc kullanılır. */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) = Unit

/** Kısa bilgi: masaüstünde tepsi bildirimi. */
object Toast {
    const val LENGTH_SHORT = 0
    const val LENGTH_LONG = 1
    class Msg(private val text: String) {
        fun show() = PhoneShim.graph.host.notify(text, null)
    }
    fun makeText(context: Any?, text: String, duration: Int) = Msg(text)
    fun makeText(context: Any?, id: Int, duration: Int) = Msg(PhoneShim.graph.strings()[k(id)])
}
