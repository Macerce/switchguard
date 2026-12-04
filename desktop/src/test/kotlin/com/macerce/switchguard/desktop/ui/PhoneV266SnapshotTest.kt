package com.macerce.switchguard.desktop.ui

import androidx.compose.runtime.CompositionLocalProvider
import com.macerce.switchguard.core.AccessDevice
import com.macerce.switchguard.core.AccessKind
import com.macerce.switchguard.core.CameraBrand
import com.macerce.switchguard.core.CameraConfig
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.RelayRef
import com.macerce.switchguard.core.Site
import com.macerce.switchguard.core.SiteKind
import com.macerce.switchguard.core.SiteTemplates
import com.macerce.switchguard.desktop.AppGraph
import com.macerce.switchguard.desktop.i18n.Strings
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files

/**
 * Telefon 2.62–2.66'dan taşınan ekranların görsel örnekleri (TR, açık + koyu): cihazlar (mekân/kamera/panjur
 * şeritleri), mekân planı (izometrik 3B), kameralar, cihaz sayfası (Nereden çalışır). `build/snapshots/v266-*.png`.
 */
class PhoneV266SnapshotTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var graph: AppGraph
    private val tr = Strings.load("tr")
    private lateinit var siteId: String

    @Before
    fun setUp() {
        graph = AppGraph(tmp.root.toPath())
        val store = graph.store
        store.language = "tr"
        store.enableDemo(tr.demoNames())
        var site = Site("s1", "Ev", SiteKind.HOME)
        val t = SiteTemplates.of(SiteKind.HOME)!!
        var n = 0
        val (s, cats) = SiteTemplates.build(t, site, { graph.strings()[com.macerce.switchguard.RKeys.key(com.macerce.switchguard.ui.roomName(it))] }, { "c" + (n++) })
        site = s
        store.deviceLayout = cats.fold(store.deviceLayout) { l, c -> l.addCategory(c) }
        // Demo ışığını ilk odaya koy: planda simgesi görünsün.
        store.deviceLayout = store.deviceLayout.let { l -> l.copy(categoryOf = l.categoryOf + (Demo.LIGHT to cats.first().id)) }
        store.saveSite(site)
        siteId = site.id
        store.saveCamera(CameraConfig("cam1", "Bahçe kamerası", CameraBrand.HIKVISION, "192.168.1.64"), "x")
        store.saveAccess(AccessDevice("a1", "Salon panjuru", AccessKind.SHUTTER, RelayRef(Demo.PUMPS, 0), RelayRef(Demo.PUMPS, 1), travelSec = 20))
    }

    @After
    fun tearDown() = graph.shutdown()

    private fun shot(name: String, w: Int, h: Int, content: @androidx.compose.runtime.Composable () -> Unit) {
        for (dark in listOf(false, true)) {
            val out = SettledSnapshots.render("v266-$name-" + if (dark) "dark" else "light", w, h, dark) {
                CompositionLocalProvider(LocalStrings provides graph.strings()) { content() }
            }
            assertTrue(Files.size(out) > 1000)
        }
    }

    @Test
    fun devicesWithSitesCamerasAccess() = shot("devices", 1300, 1700) { DevicesScreen(graph, graph.strings()) }

    @Test
    fun sitePlan() = shot("site", 1200, 800) {
        com.macerce.switchguard.ui.SiteScreen(siteId, onBack = {}, onOpenArea = {}, onOpenDevice = {})
    }

    @Test
    fun cameras() = shot("cameras", 1100, 700) { com.macerce.switchguard.ui.CamerasScreen(onBack = {}) }

    @Test
    fun detailReach() = shot("detail", 1100, 1300) { DeviceDetailScreen(graph, Demo.FREEZER, onBack = {}) }
}
