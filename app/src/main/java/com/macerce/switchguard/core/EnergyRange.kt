package com.macerce.switchguard.core

import java.util.Calendar
import java.util.TimeZone

/** Tarih seçicinin (UTC gece yarısı) günleriyle yerel saatteki rapor aralığı arasında çeviri. */
object EnergyRange {
    private val UTC = TimeZone.getTimeZone("UTC")

    /** Yerel [time] anının günü, seçicinin biçiminde (o günün UTC gece yarısı). */
    fun toPickerDay(time: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(zone).apply { timeInMillis = time }
        return Calendar.getInstance(UTC).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** Seçicideki [startDay]..[endDay] (ikisi de dahil) → yerel [ilk günün başı, son günün ertesi başı). */
    fun fromPicker(startDay: Long, endDay: Long, zone: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        fun localStart(day: Long, plusDays: Int): Long {
            val u = Calendar.getInstance(UTC).apply { timeInMillis = day }
            return Calendar.getInstance(zone).apply {
                clear()
                set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH))
                add(Calendar.DAY_OF_MONTH, plusDays)
            }.timeInMillis
        }
        val (a, b) = if (startDay <= endDay) startDay to endDay else endDay to startDay
        return localStart(a, 0) to localStart(b, 1)
    }
}
