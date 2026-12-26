package com.example.sohayok

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
            setBackgroundColor(Color.WHITE)
        }

        val title = TextView(this).apply {
            text = "সহায়ক"
            textSize = 32f
            setTextColor(Color.parseColor("#0D6EFD"))
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "ফোনের যেকোনো কঠিন লেখা সহজ বাংলায় শুনতে এবং প্রতারণা থেকে বাঁচতে নিচের বাটনে চাপ দিয়ে 'সহায়ক ভয়েস গাইড' চালু করুন।"
            textSize = 18f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 64)
        }

        val enableBtn = Button(this).apply {
            text = "সহায়ক চালু করুন"
            textSize = 20f
            setPadding(48, 32, 48, 32)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(enableBtn)
        setContentView(layout)
    }
}
