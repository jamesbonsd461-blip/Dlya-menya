package com.neotype.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
            setBackgroundColor(0xFF07070D.toInt())
        }
        fun text(t: String, size: Float) = TextView(this).apply {
            text = t; textSize = size; setTextColor(0xFFEEF0FF.toInt()); setPadding(0, 0, 0, pad / 2)
        }
        fun button(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }
        root.addView(text("Samsung NeoType 2.0", 24f))
        root.addView(text("1. Включи клавиатуру в списке и подтверди.\n2. Нажми «Выбрать» и укажи NeoType.\n3. Проверь ввод в поле ниже.", 15f))
        root.addView(button("1. Включить клавиатуру") { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) })
        root.addView(button("2. Выбрать NeoType") {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })
        root.addView(EditText(this).apply {
            hint = "Проверка ввода"; setTextColor(0xFFFFFFFF.toInt()); setHintTextColor(0xFF8888AA.toInt())
        })
        setContentView(root)
    }
}
