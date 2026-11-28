package com.example.jam

import android.content.Context
import android.os.SystemClock

/**
 * Logika stopwatch. Angka yang bergerak ditampilkan oleh komponen Chronometer
 * bawaan di widget, jadi aplikasi tidak perlu memperbarui tiap detik.
 */
object Stopwatch {

    fun isRunning(ctx: Context): Boolean {
        if (!Prefs.swRunning(ctx)) return false
        // Setelah HP restart, elapsedRealtime mulai dari nol lagi: base lama tidak valid.
        if (Prefs.swBase(ctx) > SystemClock.elapsedRealtime()) {
            reset(ctx)
            return false
        }
        return true
    }

    fun accumulated(ctx: Context): Long = Prefs.swAccum(ctx)

    fun toggle(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        if (isRunning(ctx)) {
            val accum = now - Prefs.swBase(ctx)
            Prefs.swSave(ctx, false, now - accum, accum)
        } else {
            val accum = Prefs.swAccum(ctx)
            Prefs.swSave(ctx, true, now - accum, accum)
        }
    }

    fun reset(ctx: Context) {
        Prefs.swSave(ctx, false, SystemClock.elapsedRealtime(), 0L)
    }

    /** Nilai base untuk Chronometer: saat jalan memakai base asli, saat jeda dihitung dari waktu terkumpul. */
    fun displayBase(ctx: Context): Long {
        return if (isRunning(ctx)) {
            Prefs.swBase(ctx)
        } else {
            SystemClock.elapsedRealtime() - Prefs.swAccum(ctx)
        }
    }
}
