package com.example.jam

import android.content.Context
import android.os.SystemClock

/** Penyimpanan pengaturan warna dan status stopwatch. */
object Prefs {
    private const val FILE = "jam_prefs"

    const val FACE = "c_face"
    const val HAND = "c_hand"
    const val PIE = "c_pie"
    const val TEXT = "c_text"
    const val BATT = "c_batt"

    val KEYS = listOf(FACE, HAND, PIE, TEXT, BATT)

    private val DEFAULTS = mapOf(
        FACE to 0xFF202325L,
        HAND to 0xFFFFFFFFL,
        PIE to 0xFF3C5FAFL,
        TEXT to 0xFFFFFFFFL,
        BATT to 0xFFFFFFFFL
    )

    private fun sp(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun color(ctx: Context, key: String): Int =
        sp(ctx).getInt(key, (DEFAULTS[key] ?: 0xFFFFFFFFL).toInt())

    fun setColor(ctx: Context, key: String, value: Int) {
        sp(ctx).edit().putInt(key, value).apply()
    }

    fun resetColors(ctx: Context) {
        val e = sp(ctx).edit()
        for (k in KEYS) e.remove(k)
        e.apply()
    }

    // ---- status stopwatch ----
    private const val SW_RUNNING = "sw_running"
    private const val SW_BASE = "sw_base"     // elapsedRealtime saat dimulai (dikurangi waktu terkumpul)
    private const val SW_ACCUM = "sw_accum"   // milidetik terkumpul saat dijeda

    fun swRunning(ctx: Context) = sp(ctx).getBoolean(SW_RUNNING, false)
    fun swBase(ctx: Context) = sp(ctx).getLong(SW_BASE, SystemClock.elapsedRealtime())
    fun swAccum(ctx: Context) = sp(ctx).getLong(SW_ACCUM, 0L)

    fun swSave(ctx: Context, running: Boolean, base: Long, accum: Long) {
        sp(ctx).edit()
            .putBoolean(SW_RUNNING, running)
            .putLong(SW_BASE, base)
            .putLong(SW_ACCUM, accum)
            .apply()
    }
}
