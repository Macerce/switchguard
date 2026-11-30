package com.macerce.switchguard.desktop.ui.automations

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.macerce.switchguard.core.ActionKind
import com.macerce.switchguard.core.AutoAction
import com.macerce.switchguard.core.Automation
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.Trigger
import com.macerce.switchguard.core.TriggerKind
import com.macerce.switchguard.desktop.AppGraph
import com.macerce.switchguard.desktop.ui.LocalStrings
import com.macerce.switchguard.desktop.ui.SwitchGuardTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Otomasyon sekmesi: yalnızca cihaz açan/kapatan kayıtlar; düzenleyici otomasyon modunda. */
class AutomationsScreenTest {
    @get:Rule val tmp = TemporaryFolder()
    @get:Rule val compose = createComposeRule()

    private lateinit var graph: AppGraph

    @Before
    fun setUp() {
        graph = AppGraph(tmp.root.toPath())
        graph.store.language = "en"
        graph.store.enableDemo(graph.strings().demoNames())
        graph.store.automations = emptyList() // demo kendi örnek otomasyonlarını ekler; boş listeden başla
    }

    @After
    fun tearDown() = graph.shutdown()

    private fun show() = compose.setContent {
        SwitchGuardTheme("light") {
            CompositionLocalProvider(LocalStrings provides graph.strings()) { AutomationsScreen(graph, graph.strings()) }
        }
    }

    @Test
    fun emptyListShowsExamples() {
        show()

        compose.onNodeWithText("No automations yet").assertExists()
        compose.onNodeWithText(graph.strings()["automations_empty_desc"]).assertExists()
    }

    @Test
    fun alertsAreNotListedHere() {
        // Alarm/bildirim veren kayıt Uyarılar sekmesinde; burada yalnızca cihazı açan/kapatan.
        graph.store.automations = listOf(sample(), sample().copy(id = "n1", name = "Ring me", action = AutoAction(ActionKind.ALARM)))
        show()

        compose.onNodeWithText("Long on").assertExists()
        compose.onNodeWithText("Ring me").assertDoesNotExist()
    }

    /** Telefon 2.54+: "Ekle" önce şablon seçtirir; "Boş kural" telefondaki düzenleyiciyi açar. */
    @Test
    fun addingAnAutomationSavesIt() {
        show()
        val s = graph.strings()

        compose.onNodeWithTag("add-automation").performClick()
        compose.onNodeWithText(s["template_blank"]).performClick()
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Pump off at night")
        compose.onNodeWithText(s["action_save"]).performScrollTo().performClick()

        compose.waitUntil(5_000) { graph.store.automations.size == 1 }
        val a = graph.store.automations.single()
        assertEquals("Pump off at night", a.name)
        assertEquals(ActionKind.TURN_ON, a.action.kind)
        assertEquals(true, a.enabled)
    }

    @Test
    fun theSwitchOnTheCardTurnsAnAutomationOff() {
        val a = sample()
        graph.store.automations = listOf(a)
        show()

        compose.onAllNodes(isToggleable())[0].performClick()

        compose.waitUntil(5_000) { graph.store.automations.single().enabled == false }
    }

    @Test
    fun deleteAsksFirst() {
        val a = sample()
        graph.store.automations = listOf(a)
        show()
        val s = graph.strings()

        compose.onNodeWithText(a.name).performClick()
        compose.onNodeWithContentDescription(s["action_delete"]).performClick()
        compose.onNodeWithText(s["automation_delete_title"]).assertExists()
        compose.onNodeWithText(s["action_delete"]).performClick()

        compose.waitUntil(5_000) { graph.store.automations.isEmpty() }
    }

    private fun sample(): Automation {
        val device = graph.store.snapshots.first()
        return Automation(
            id = "a1", name = "Long on", enabled = true,
            trigger = Trigger(TriggerKind.STAYED_ON, device.id, channel = 0, minutes = 30),
            action = AutoAction(ActionKind.TURN_OFF, device.id),
        )
    }
}
