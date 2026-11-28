package com.example.jam

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.widget.RemoteViews
import java.util.Calendar

/**
 * Widget jam. Gambar jam diperbarui sekali per menit lewat alarm.
 * Jam digital (TextClock) dan stopwatch (Chronometer) digerakkan sistem sendiri.
 */
class JamWidget : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        cancel(context)
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        renderAll(context)
        scheduleNext(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent) // APPWIDGET_UPDATE diteruskan ke onUpdate
        when (intent.action) {
            ACTION_TICK -> {
                // Layar mati: lewati menggambar ulang untuk hemat baterai.
                // Layar menyala lagi: tampilan bisa telat paling lama 1 menit.
                if (isInteractive(context)) renderAll(context)
                scheduleNext(context)
            }
            ACTION_SW_TOGGLE -> {
                Stopwatch.toggle(context)
                updateStopwatchOnly(context)
            }
            ACTION_SW_RESET -> {
                Stopwatch.reset(context)
                updateStopwatchOnly(context)
            }
            Intent.ACTION_BOOT_COMPLETED -> {
                Stopwatch.reset(context) // elapsedRealtime kembali ke nol setelah restart
                renderAll(context)
                scheduleNext(context)
            }
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED -> {
                renderAll(context)
                scheduleNext(context)
            }
        }
    }

    companion object {
        const val ACTION_TICK = "com.example.jam.TICK"
        const val ACTION_SW_TOGGLE = "com.example.jam.SW_TOGGLE"
        const val ACTION_SW_RESET = "com.example.jam.SW_RESET"

        private val HARI = arrayOf("Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
        private val BULAN = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
            "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
        )

        private fun widgetIds(ctx: Context): IntArray =
            AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, JamWidget::class.java))

        /** Dipanggil dari layar pengaturan setelah warna berubah. */
        fun updateAll(ctx: Context) {
            renderAll(ctx)
        }

        fun renderAll(ctx: Context) {
            val ids = widgetIds(ctx)
            if (ids.isEmpty()) return
            AppWidgetManager.getInstance(ctx).updateAppWidget(ids, build(ctx))
        }

        /** Tombol stopwatch: hanya ubah Chronometer dan label tombol, tidak menggambar ulang jam. */
        private fun updateStopwatchOnly(ctx: Context) {
            val ids = widgetIds(ctx)
            if (ids.isEmpty()) return
            val rv = RemoteViews(ctx.packageName, R.layout.widget_jam)
            applyStopwatch(ctx, rv)
            AppWidgetManager.getInstance(ctx).partiallyUpdateAppWidget(ids, rv)
        }

        private fun isInteractive(ctx: Context): Boolean {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            return pm.isInteractive
        }

        private fun flags() = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        private fun broadcastPi(ctx: Context, code: Int, action: String): PendingIntent =
            PendingIntent.getBroadcast(
                ctx, code,
                Intent(ctx, JamWidget::class.java).setAction(action),
                flags()
            )

        /**
         * Jadwalkan tick berikutnya tepat di pergantian menit.
         * - Layar menyala: alarm membangunkan (RTC_WAKEUP).
         * - Layar mati: alarm tidak membangunkan HP (RTC). Alarm baru dijalankan saat HP
         *   bangun lagi, jadi tidak ada bangun tiap menit semalaman.
         * Alarm tepat tidak butuh izin khusus di Android 11; di Android 12+ dipakai
         * jika diizinkan, kalau tidak, memakai alarm yang boleh sedikit melenceng.
         */
        fun scheduleNext(ctx: Context) {
            if (widgetIds(ctx).isEmpty()) {
                cancel(ctx)
                return
            }
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val now = System.currentTimeMillis()
            val at = (now / 60000L + 1) * 60000L + 150L
            val type = if (isInteractive(ctx)) AlarmManager.RTC_WAKEUP else AlarmManager.RTC
            val pi = broadcastPi(ctx, 0, ACTION_TICK)
            try {
                if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                    am.setAndAllowWhileIdle(type, at, pi)
                } else {
                    am.setExactAndAllowWhileIdle(type, at, pi)
                }
            } catch (e: SecurityException) {
                am.set(type, at, pi)
            }
        }

        fun cancel(ctx: Context) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(broadcastPi(ctx, 0, ACTION_TICK))
        }

        private fun dateText(cal: Calendar): String {
            val hari = HARI[cal.get(Calendar.DAY_OF_WEEK) - 1]
            val bulan = BULAN[cal.get(Calendar.MONTH)]
            val yy = String.format("%02d", cal.get(Calendar.YEAR) % 100)
            return "$hari, ${cal.get(Calendar.DAY_OF_MONTH)} $bulan '$yy"
        }

        private fun applyStopwatch(ctx: Context, rv: RemoteViews) {
            val running = Stopwatch.isRunning(ctx)
            // Saat jeda, started=false menampilkan waktu terkumpul; saat jalan, bergerak sendiri.
            rv.setChronometer(R.id.sw_time, Stopwatch.displayBase(ctx), null, running)
            val label = when {
                running -> "Jeda"
                Stopwatch.accumulated(ctx) > 0L -> "Lanjut"
                else -> "Start"
            }
            rv.setTextViewText(R.id.btn_start, label)
        }

        private fun build(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_jam)
            val cal = Calendar.getInstance()

            val face = Prefs.color(ctx, Prefs.FACE)
            val hand = Prefs.color(ctx, Prefs.HAND)
            val pie = Prefs.color(ctx, Prefs.PIE)
            val text = Prefs.color(ctx, Prefs.TEXT)
            val battColor = Prefs.color(ctx, Prefs.BATT)

            // wajah analog
            rv.setImageViewBitmap(R.id.face, ClockRenderer.draw(face, hand, pie, text, cal))

            // jam digital (digerakkan sistem) dan tanggal
            rv.setTextColor(R.id.digital, text)
            rv.setTextViewText(R.id.date, dateText(cal))
            rv.setTextColor(R.id.date, text)

            // baterai
            val bi = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = bi?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val status = bi?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val pct = if (level >= 0 && scale > 0) level * 100 / scale else -1
            rv.setTextViewText(
                R.id.battery,
                if (pct < 0) "--" else (if (charging) "⚡ " else "") + pct + "%"
            )
            rv.setTextColor(R.id.battery, if (pct in 0..19 && !charging) Color.parseColor("#EF5350") else battColor)

            // stopwatch
            rv.setTextColor(R.id.sw_time, text)
            rv.setTextColor(R.id.btn_start, text)
            rv.setTextColor(R.id.btn_reset, text)
            applyStopwatch(ctx, rv)

            // sentuhan
            rv.setOnClickPendingIntent(R.id.btn_start, broadcastPi(ctx, 1, ACTION_SW_TOGGLE))
            rv.setOnClickPendingIntent(R.id.btn_reset, broadcastPi(ctx, 2, ACTION_SW_RESET))
            rv.setOnClickPendingIntent(
                R.id.btn_settings,
                PendingIntent.getActivity(ctx, 3, Intent(ctx, ConfigActivity::class.java), flags())
            )
            return rv
        }
    }
}
