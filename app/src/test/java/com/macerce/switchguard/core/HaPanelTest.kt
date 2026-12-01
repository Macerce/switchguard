package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gerçek Home Assistant 2026.11.3 yanıtlarıyla (test/resources/ha) panel ayrıştırıcıları. */
class HaPanelTest {
    private fun res(name: String): String = javaClass.classLoader!!.getResource("ha/$name")!!.readText()

    @Test
    fun registryGroupsDevicesByArea() {
        val areas = HaRegistry.parseAreas(res("areas.json"))
        assertEquals(listOf("Salon", "Yatak odası"), areas.map { it.name })
        val devices = HaRegistry.parseDevices(res("devices.json"))
        val entities = HaRegistry.parseEntities(res("entities.json"))
        assertEquals(5, devices.size)
        val snap = HaRegistry.Snapshot(areas, devices, entities, emptyMap())
        val groups = snap.byArea()
        assertEquals(listOf("Salon", "Yatak odası", null), groups.map { it.first })
        assertEquals(listOf("Hvac"), groups[0].second.map { it.device.name })
        assertEquals(listOf("Bed Light"), groups[1].second.map { it.device.name })
        // Varlığın kendi alanı cihazınkinden önce gelir.
        val battery = entities.single { it.entityId == "sensor.outside_temperature_battery" }
        assertEquals("salon", snap.areaOf(battery))
        assertEquals("yatak_odasi", snap.areaOf(entities.single { it.entityId == "light.bed_light" }))
        // Ad: kayıtta ad yok → cihaz adı; has_entity_name → "Cihaz Varlık"; kısa adda cihaz adı atılır.
        assertEquals("Bed Light", snap.nameOf(entities.single { it.entityId == "light.bed_light" }))
        assertEquals("Outside Temperature Battery", snap.nameOf(battery))
        assertEquals("Battery", snap.shortNameOf(battery))
        // Arama
        assertEquals(listOf("Hvac"), snap.byArea("hvac").flatMap { it.second }.map { it.device.name })
        assertTrue(snap.byArea("yok-boyle-bir-sey").isEmpty())
        assertEquals(listOf("person.test", "todo.shopping_list"), snap.loose().map { it.entityId })
    }

    @Test
    fun statesAndHistory() {
        val state = HaRegistry.parseState(
            """{"entity_id":"climate.hvac","state":"cool","attributes":{"friendly_name":"Hvac","supported_features":943,"current_temperature":22},"last_changed":"2026-12-01T21:43:49+00:00"}""",
        )!!
        assertEquals("Hvac", state.friendlyName)
        assertEquals(943, state.supportedFeatures)
        assertTrue(state.available)
        val h = HaRegistry.parseHistory(
            """[[{"entity_id":"sensor.outside_temperature","state":"15.6","attributes":{},"last_changed":"2026-12-01T21:35:24+00:00"},{"state":"15.8","last_changed":"2026-12-01T21:40:00+00:00"}],[]]""",
        )
        assertEquals(listOf("15.6", "15.8"), h["sensor.outside_temperature"]!!.map { it.state })
        assertEquals(1, h.size)
    }

    @Test
    fun servicesForLightAndClimate() {
        val all = HaServices.parse(res("services.json"))
        val light = JSONObject("""{"supported_features":44,"supported_color_modes":["hs","color_temp"],"effect_list":["rainbow"]}""")
        val forLight = HaServices.forEntity(all, "light.bed_light", light).map { it.domain + "." + it.service }
        assertTrue(forLight.containsAll(listOf("light.turn_on", "light.turn_off", "light.toggle")))
        assertFalse(forLight.any { it.startsWith("climate.") || it.startsWith("switch.") })
        val turnOn = all.single { it.domain == "light" && it.service == "turn_on" }
        val visible = HaServices.visibleFields(turnOn, light).map { it.name }
        // transition: supported_features 32 → 44 & 32 = 32 görünür; brightness_pct renk kipine göre görünür.
        assertTrue(visible.contains("transition"))
        assertTrue(visible.contains("brightness_pct"))
        val onOff = JSONObject("""{"supported_features":0,"supported_color_modes":["onoff"]}""")
        val plain = HaServices.visibleFields(turnOn, onOff).map { it.name }
        assertFalse(plain.contains("transition"))
        assertFalse(plain.contains("brightness_pct"))
        // Seçici türleri
        val brightness = turnOn.fields.single { it.name == "brightness_pct" }.kind as HaForm.Kind.Number
        assertEquals(100.0, brightness.max!!, 0.0)
        assertEquals("%", brightness.unit)
        assertTrue(turnOn.fields.single { it.name == "rgb_color" }.kind is HaForm.Kind.ColorRgb)
        assertTrue(turnOn.fields.any { it.kind is HaForm.Kind.Section })

        val climate = all.single { it.domain == "climate" && it.service == "set_temperature" }
        val hvac = JSONObject("""{"supported_features":943}""")
        assertTrue(HaServices.appliesTo(climate, "climate.hvac", hvac))
        // 943 = 0b1110101111: 1 var, 2 var → hedef koşulu tutar; aralık alanları da görünür.
        val names = HaServices.visibleFields(climate, hvac).flatMap { f -> (f.kind as? HaForm.Kind.Section)?.fields?.map { it.name } ?: listOf(f.name) }
        assertTrue(names.containsAll(listOf("temperature", "target_temp_high", "target_temp_low", "hvac_mode")))
        assertFalse(HaServices.appliesTo(climate, "climate.x", JSONObject("""{"supported_features":0}""")))

        // Çağrı gövdesi: bölümler düzleşir, boş isteğe bağlı alan gitmez, sayılar sayı olur.
        val body = HaServices.body("climate.hvac", HaServices.visibleFields(climate, hvac), mapOf("temperature" to "21,5", "target_temp_high" to "", "hvac_mode" to "cool"))
        assertEquals(21.5, body.getDouble("temperature"), 0.0)
        assertEquals("cool", body.getString("hvac_mode"))
        assertEquals("climate.hvac", body.getString("entity_id"))
        assertFalse(body.has("target_temp_high"))
        assertEquals(3, body.length())
    }

    @Test
    fun stateSelectorOptionsFromEntity() {
        val all = HaServices.parse(res("services.json"))
        val climateAttrs = JSONObject("""{"supported_features":943,"hvac_modes":["off","heat","cool"],"fan_modes":["on_low","auto_low"]}""")
        val hvac = all.single { it.domain == "climate" && it.service == "set_hvac_mode" }
        val f = HaForm.resolveStates(HaServices.visibleFields(hvac, climateAttrs), "climate", climateAttrs).single { it.name == "hvac_mode" }
        assertEquals(listOf("off", "heat", "cool"), (f.kind as HaForm.Kind.Select).options.map { it.value })
        val fan = all.single { it.domain == "climate" && it.service == "set_fan_mode" }
        val ff = HaForm.resolveStates(HaServices.visibleFields(fan, climateAttrs), "climate", climateAttrs).single { it.name == "fan_mode" }
        assertEquals(listOf("on_low", "auto_low"), (ff.kind as HaForm.Kind.Select).options.map { it.value })
        // Seçenek yoksa metin
        assertTrue(HaForm.resolveStates(listOf(HaForm.Field("x", true, kind = HaForm.Kind.StatePick("effect"))), "light", JSONObject()).single().kind is HaForm.Kind.Text)
    }

    @Test
    fun markdownDescriptions() {
        val r = HaFlow.markdown("Select **Submit** and accept the pairing request on your TV.\n\n![Image](/static/images/config_webos.png)")
        assertEquals("Select Submit and accept the pairing request on your TV.", r.text)
        assertEquals(listOf(7 until 13), r.bold)
        assertEquals("See the docs now", HaFlow.markdown("See [the docs](https://x.y) now").text)
        assertEquals("a ** b", HaFlow.markdown("a ** b").text)
    }

    @Test
    fun flowSteps() {
        val f = JSONObject(res("flows.json"))
        val form = HaFlow.parseStep("local_calendar", 200, f.getJSONObject("form").toString()) as HaFlow.Step.Form
        assertEquals("user", form.stepId)
        assertEquals(listOf("calendar_name", "import"), form.fields.map { it.name })
        assertTrue(form.fields[0].required)
        val imp = form.fields[1].kind as HaForm.Kind.Select
        assertEquals(listOf("create_empty", "import_ics_file"), imp.options.map { it.value })
        assertEquals("import", imp.translationKey)
        assertEquals("create_empty", form.fields[1].default)

        val menu = HaFlow.parseStep("group", 200, f.getJSONObject("menu").toString()) as HaFlow.Step.Menu
        assertTrue(menu.options.containsAll(listOf("light", "switch", "sensor")))

        val entityForm = HaFlow.parseStep("group", 200, f.getJSONObject("entityForm").toString()) as HaFlow.Step.Form
        val entities = entityForm.fields.single { it.name == "entities" }.kind as HaForm.Kind.EntityPick
        assertEquals(listOf("switch"), entities.domains)
        assertTrue(entities.multiple)
        assertTrue(entityForm.fields.single { it.name == "hide_members" }.kind is HaForm.Kind.Bool)
        assertEquals(true, entityForm.lastStep)

        val invalid = HaFlow.parseStep("group", f.getInt("invalidStatus"), f.getJSONObject("invalid").toString()) as HaFlow.Step.Invalid
        assertEquals(setOf("entities"), invalid.errors.keys)

        val country = HaFlow.parseStep("workday", 200, f.getJSONObject("country").toString()) as HaFlow.Step.Form
        assertTrue((country.fields.single().kind as HaForm.Kind.Select).options.any { it.value == "TR" })

        val tasmota = HaFlow.parseStep("tasmota", 200, f.getJSONObject("tasmota").toString()) as HaFlow.Step.Form
        assertEquals("tasmota/discovery", tasmota.fields.single().default)
        assertFalse(tasmota.fields.single().required)

        val abort = HaFlow.parseStep("sun", 200, f.getJSONObject("abort").toString()) as HaFlow.Step.Aborted
        assertEquals("single_instance_allowed", abort.reason)
        assertEquals("homeassistant", abort.translationDomain)

        val created = HaFlow.parseStep("group", 200, """{"type":"create_entry","flow_id":"x","handler":"group","title":"Test grubu","result":{"entry_id":"e"}}""")
        assertEquals("Test grubu", (created as HaFlow.Step.Created).title)
        assertTrue(HaFlow.parseStep("x", 0, null) is HaFlow.Step.Failed)
        assertTrue(HaFlow.parseStep("x", 404, """{"message":"Invalid handler specified"}""").let { it is HaFlow.Step.Failed && it.message == "Invalid handler specified" })
    }

    @Test
    fun formValuesToJson() {
        val fields = listOf(
            HaForm.Field("name", true, kind = HaForm.Kind.Text()),
            HaForm.Field("entities", true, kind = HaForm.Kind.EntityPick(listOf("light"), multiple = true)),
            HaForm.Field("all", true, false, HaForm.Kind.Bool),
            HaForm.Field("port", false, kind = HaForm.Kind.Number(1.0, 65535.0, 1.0, integer = true)),
            HaForm.Field("adv", false, kind = HaForm.Kind.Section(listOf(HaForm.Field("delay", false, kind = HaForm.Kind.Duration)), collapsed = true)),
        )
        val values = mapOf("name" to "Grup", "entities" to listOf("light.a", "light.b"), "all" to true, "port" to "8080", "delay" to "1:30")
        val nested = HaForm.toJson(fields, values, nestSections = true)
        assertEquals("Grup", nested.getString("name"))
        assertEquals(JSONArray(listOf("light.a", "light.b")).toString(), nested.getJSONArray("entities").toString())
        assertEquals(8080L, nested.get("port"))
        assertEquals(30, nested.getJSONObject("adv").getJSONObject("delay").getInt("seconds"))
        assertEquals(1, nested.getJSONObject("adv").getJSONObject("delay").getInt("minutes"))
        val flat = HaForm.toJson(fields, values, nestSections = false)
        assertTrue(flat.has("delay"))
        assertEquals(listOf("name", "entities"), HaForm.missing(fields, mapOf("entities" to emptyList<String>())))
        assertTrue(HaForm.missing(fields, values).isEmpty())
        assertNull(HaForm.convert(HaForm.Field("c", false, kind = HaForm.Kind.ColorRgb), "300, 0, 0"))
        assertEquals("[255,0,10]", HaForm.convert(HaForm.Field("c", false, kind = HaForm.Kind.ColorRgb), "255, 0, 10").toString())
        assertEquals(mapOf("delay" to "0:00:05"), HaForm.defaults(listOf(HaForm.Field("delay", false, JSONObject("""{"hours":0,"minutes":0,"seconds":5}"""), HaForm.Kind.Duration))))
    }

    @Test
    fun integrationsDiscoveredEntriesAndTexts() {
        val json = """{"core":{"integration":{
            "tasmota":{"name":"Tasmota","integration_type":"hub","config_flow":true,"iot_class":"local_push"},
            "philips":{"name":"Philips","integrations":{"hue":{"integration_type":"hub","config_flow":true,"name":"Philips Hue"},"old":{"config_flow":false,"name":"Old"}}},
            "3_day_blinds":{"name":"3 Day Blinds","integration_type":"virtual","supported_by":"motion_blinds"},
            "yaml_only":{"name":"Yaml","integration_type":"hub"},
            "workday":{"integration_type":"service","config_flow":true}
            },"helper":{},"translated_name":["workday"]},"custom":{}}"""
        val list = HaFlow.parseIntegrations(json) { if (it == "workday") "İş günü" else null }
        assertEquals(listOf("3 Day Blinds", "İş günü", "Philips Hue", "Tasmota"), list.map { it.name })
        assertEquals("motion_blinds", list.first().domain)
        assertEquals("Philips", list.single { it.domain == "hue" }.brand)

        val discovered = HaFlow.parseDiscovered(
            """[{"flow_id":"f1","handler":"shelly","step_id":"confirm_discovery","context":{"source":"zeroconf","title_placeholders":{"name":"shellyplug-s"}}},
               {"flow_id":"f2","handler":"group","step_id":"user","context":{"source":"user"}}]""",
        )
        assertEquals(listOf(HaFlow.Discovered("f1", "shelly", "confirm_discovery", "zeroconf", "shellyplug-s")), discovered)

        val entries = HaFlow.parseEntries("""[{"entry_id":"e1","domain":"sun","title":"Sun","state":"loaded","source":"import","disabled_by":null}]""")
        assertEquals("loaded", entries.single().state)

        val t = HaFlow.Texts(HaFlow.parseTranslations("""{"resources":{"component.group.config.step.light.data.entities":"Üyeler","component.local_calendar.selector.import.options.create_empty":"Boş bir takvim oluştur"}}"""))
        assertEquals("Üyeler", t.field("group", "light", "entities"))
        assertEquals("Hide members", t.field("group", "light", "hide_members"))
        assertEquals("Boş bir takvim oluştur", t.option("local_calendar", "import", "create_empty", null))
        assertEquals("Single instance allowed", t.abort("sun", "single_instance_allowed", "homeassistant"))
        assertEquals("Merhaba Ev", HaFlow.fill("Merhaba {name}", mapOf("name" to "Ev")))
    }
}
