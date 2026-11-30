package com.macerce.switchguard.service

import com.macerce.switchguard.core.Helper
import com.macerce.switchguard.core.Helpers
import com.macerce.switchguard.ui.PhoneShim

/**
 * Yardımcıların (sanal anahtar, sayaç, zamanlayıcı) tek değiştirme yolu; telefondaki HelperControl'ün masaüstü
 * karşılığı: değişiklik izleme motorunun iş parçacığında yapılır ([com.macerce.switchguard.desktop.engine.MonitorEngine.updateHelpers]).
 */
object HelperControl {
    fun update(context: Any?, transform: (List<Helper>) -> List<Helper>) = PhoneShim.graph.engine.updateHelpers(transform)

    fun switch(context: Any?, deviceId: String, on: Boolean) = update(context) { list ->
        val now = System.currentTimeMillis()
        list.map { if (it.deviceId == deviceId) Helpers.switch(it, on, now) else it }
    }

    fun count(context: Any?, deviceId: String, add: Int? = null, set: Int? = null) = update(context) { list ->
        list.map { if (it.deviceId == deviceId) Helpers.count(it, add, set) else it }
    }

    fun save(context: Any?, h: Helper) = update(context) { list ->
        if (list.any { it.id == h.id }) list.map { if (it.id == h.id) h else it } else list + h
    }

    fun delete(context: Any?, id: String) = update(context) { list -> list.filterNot { it.id == id } }
}
