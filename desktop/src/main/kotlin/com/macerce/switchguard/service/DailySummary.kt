package com.macerce.switchguard.service

import java.util.Locale

/** Telefondaki DailySummary'nin taşınan ekranların kullandığı kısmı. */
object DailySummary {
    fun formatKwh(kwh: Double): String =
        if (kwh < 1) String.format(Locale.getDefault(), "%.0f Wh", kwh * 1000)
        else String.format(Locale.getDefault(), "%.2f kWh", kwh)
}
