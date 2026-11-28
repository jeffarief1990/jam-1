package com.example.jam

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

/** Layar pengaturan warna. Perubahan langsung terlihat di widget. */
class ConfigActivity : Activity() {

    private class Sw(val view: View, val color: Int)

    private val swatches = HashMap<String, MutableList<Sw>>()
    private val fields = HashMap<String, EditText>()
    private var silent = false
    private lateinit var preview: ImageView

    private val items = listOf(
        Prefs.FACE to "Warna wajah jam",
        Prefs.HAND to "Warna jarum",
        Prefs.PIE to "Warna irisan menit",
        Prefs.TEXT to "Warna angka, jam digital, dan stopwatch",
        Prefs.BATT to "Warna baterai"
    )

    private val palette = listOf(
        0xFFFFFFFFL, 0xFFE0E0E0L, 0xFF9E9E9EL, 0xFF202325L, 0xFF000000L,
        0xFF3C5FAFL, 0xFF1E88E5L, 0xFF26A69AL, 0xFF66BB6AL, 0xFFFFCA28L,
        0xFFFB8C00L, 0xFFEF5350L, 0xFFAB47BCL
    )

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Supaya widget tetap terpasang walau layar ini ditutup dengan tombol kembali.
        val widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        }

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(0xFF121212.toInt())
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(24), dp(20), dp(32))
        scroll.addView(col)

        val title = TextView(this)
        title.text = "Pengaturan Jam"
        title.setTextColor(Color.WHITE)
        title.textSize = 22f
        title.setPadding(0, 0, 0, dp(4))
        col.addView(title)

        val hint = TextView(this)
        hint.text = "Perubahan langsung terlihat di widget. Pilih warna atau ketik kode, mis. #3C5FAF."
        hint.setTextColor(0xFF9E9E9E.toInt())
        hint.textSize = 13f
        hint.setPadding(0, 0, 0, dp(12))
        col.addView(hint)

        preview = ImageView(this)
        val plp = LinearLayout.LayoutParams(dp(220), dp(220))
        plp.gravity = Gravity.CENTER_HORIZONTAL
        preview.layoutParams = plp
        col.addView(preview)

        for ((key, label) in items) addColorRow(col, key, label)

        val btnRow = LinearLayout(this)
        btnRow.orientation = LinearLayout.HORIZONTAL
        btnRow.setPadding(0, dp(24), 0, 0)

        val reset = Button(this)
        reset.text = "Reset bawaan"
        reset.setOnClickListener {
            Prefs.resetColors(this)
            for ((key, _) in items) setColor(key, Prefs.color(this, key), false)
        }
        val done = Button(this)
        done.text = "Selesai"
        done.setOnClickListener { finish() }

        val blp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        btnRow.addView(reset, blp)
        btnRow.addView(done, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(btnRow)

        setContentView(scroll)
        JamWidget.scheduleNext(this) // pastikan alarm per menit jalan sejak widget pertama dipasang

        for ((key, _) in items) updateSwatches(key)
        refresh()
    }

    private fun addColorRow(parent: LinearLayout, key: String, label: String) {
        val tv = TextView(this)
        tv.text = label
        tv.setTextColor(Color.WHITE)
        tv.textSize = 15f
        tv.setPadding(0, dp(16), 0, dp(4))
        parent.addView(tv)

        val hs = HorizontalScrollView(this)
        hs.isHorizontalScrollBarEnabled = false
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL

        val list = ArrayList<Sw>()
        for (cl in palette) {
            val colInt = cl.toInt()
            val v = View(this)
            val lp = LinearLayout.LayoutParams(dp(34), dp(34))
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            v.layoutParams = lp
            v.setOnClickListener { setColor(key, colInt, false) }
            row.addView(v)
            list.add(Sw(v, colInt))
        }
        swatches[key] = list
        hs.addView(row)
        parent.addView(hs)

        val et = EditText(this)
        et.setText(hex(Prefs.color(this, key)))
        et.setTextColor(Color.WHITE)
        et.textSize = 14f
        et.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
            InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        et.filters = arrayOf(InputFilter.LengthFilter(9))
        et.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (silent) return
                val parsed = parseHex(s?.toString() ?: "") ?: return
                setColor(key, parsed, true)
            }
        })
        fields[key] = et
        parent.addView(et)
    }

    private fun setColor(key: String, color: Int, fromField: Boolean) {
        Prefs.setColor(this, key, color)
        if (!fromField) {
            silent = true
            fields[key]?.setText(hex(color))
            silent = false
        }
        updateSwatches(key)
        refresh()
    }

    private fun updateSwatches(key: String) {
        val cur = Prefs.color(this, key)
        for (sw in swatches[key] ?: return) {
            val selected = sw.color == cur
            val gd = GradientDrawable()
            gd.shape = GradientDrawable.OVAL
            gd.setColor(sw.color)
            gd.setStroke(
                if (selected) dp(3) else dp(1),
                if (selected) 0xFF4FC3F7.toInt() else 0xFF666666.toInt()
            )
            sw.view.background = gd
        }
    }

    private fun refresh() {
        preview.setImageBitmap(
            ClockRenderer.draw(
                Prefs.color(this, Prefs.FACE),
                Prefs.color(this, Prefs.HAND),
                Prefs.color(this, Prefs.PIE),
                Prefs.color(this, Prefs.TEXT),
                Calendar.getInstance()
            )
        )
        JamWidget.updateAll(this)
    }

    private fun hex(color: Int): String = String.format("#%06X", color and 0xFFFFFF)

    private fun parseHex(raw: String): Int? {
        val s = raw.trim().removePrefix("#")
        return try {
            when (s.length) {
                6 -> (0xFF000000L or s.toLong(16)).toInt()
                8 -> s.toLong(16).toInt()
                else -> null
            }
        } catch (e: NumberFormatException) {
            null
        }
    }
}
