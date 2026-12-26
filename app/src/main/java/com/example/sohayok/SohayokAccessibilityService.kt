package com.example.sohayok

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.Locale

class SohayokAccessibilityService : AccessibilityService(), TextToSpeech.OnInitListener {

    private lateinit var windowManager: WindowManager
    private var floatingButton: TextView? = null
    private lateinit var tts: TextToSpeech
    private var isTtsReady = false

    private lateinit var enToBnTranslator: Translator
    private var isTranslatorReady = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        tts = TextToSpeech(this, this)
        setupOfflineTranslator()
        setupFloatingButton()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts.setLanguage(Locale("bn", "BD"))
            isTtsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                         result != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    private fun setupOfflineTranslator() {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.BENGALI)
            .build()

        enToBnTranslator = Translation.getClient(options)

        val conditions = DownloadConditions.Builder().build()
        enToBnTranslator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                isTranslatorReady = true
            }
            .addOnFailureListener {
                isTranslatorReady = false
            }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupFloatingButton() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val btn = TextView(this).apply {
            text = "এটা কী?"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(36, 24, 36, 24)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 60f
                setColor(Color.parseColor("#0D6EFD"))
                setStroke(4, Color.WHITE)
            }
            elevation = 12f
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 300
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        btn.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(btn, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (Math.abs(event.rawX - initialTouchX) < 15 &&
                        Math.abs(event.rawY - initialTouchY) < 15) {
                        analyzeCurrentScreenOffline()
                    }
                    true
                }
                else -> false
            }
        }

        windowManager.addView(btn, params)
        floatingButton = btn
    }

    private fun analyzeCurrentScreenOffline() {
        val rootNode = rootInActiveWindow
        if (rootNode == null) {
            speakAndShow("দুঃখিত, এই স্ক্রিনটি পড়া যাচ্ছে না।")
            return
        }

        val extractedText = StringBuilder()
        extractTextFromNode(rootNode, extractedText)

        val screenText = extractedText.toString().trim()
        if (screenText.isEmpty()) {
            speakAndShow("স্ক্রিনে পড়ার মতো কোনো লেখা পাওয়া যায়নি।")
            return
        }

        val scamAlert = checkScamPatterns(screenText)
        if (scamAlert != null) {
            speakAndShow(scamAlert)
            return
        }

        val commonHelp = checkCommonPhoneMenus(screenText)
        if (commonHelp != null) {
            speakAndShow(commonHelp)
            return
        }

        val hasBengali = screenText.any { it in '\u0980'..'\u09FF' }
        val hasEnglish = screenText.any { it in 'a'..'z' || it in 'A'..'Z' }

        if (hasBengali && !hasEnglish) {
            val shortText = screenText.take(250)
            speakAndShow("স্ক্রিনে লেখা আছে: $shortText")
        } else if (isTranslatorReady) {
            val textToTranslate = screenText.take(400)
            enToBnTranslator.translate(textToTranslate)
                .addOnSuccessListener { bengaliText ->
                    speakAndShow("এখানে লেখা আছে: $bengaliText")
                }
                .addOnFailureListener {
                    speakAndShow("লেখাটি অনুবাদ করা যায়নি।")
                }
        } else {
            speakAndShow("অনুবাদ ফাইল এখনো ডাউনলোড হচ্ছে। দয়া করে একবার ইন্টারনেট চালু রেখে একটু অপেক্ষা করুন।")
        }
    }

    private fun checkScamPatterns(rawText: String): String? {
        val text = rawText.lowercase()

        val otpOrPinKeywords = listOf("otp", "pin", "verification code", "পিন", "ওটিপি", "গোপন নম্বর", "ভেরিফিকেশন কোড")
        val financialKeywords = listOf("bkash", "nagad", "rocket", "বিকাশ", "নগদ", "রকেট", "upay", "bank", "ব্যাংক")
        val lureKeywords = listOf("lottery", "winner", "prize", "won", "reward", "claim", "লটারি", "জিতেছেন", "পুরস্কার", "টাকা পাবেন", "ফ্রি", "বোনাস")
        val threatKeywords = listOf("blocked", "suspended", "deactivate", "বন্ধ হয়ে যাবে", "বাতিল", "এজেন্ট", "কাস্টমার কেয়ার")
        val hasSuspiciousLink = Regex("(http://|https://|bit\\.ly|tinyurl|\\.xyz|\\.top|\\.tk)").containsMatchIn(text)

        val hasOtp = otpOrPinKeywords.any { text.contains(it) }
        val hasFinance = financialKeywords.any { text.contains(it) }
        val hasLure = lureKeywords.any { text.contains(it) }
        val hasThreat = threatKeywords.any { text.contains(it) }

        return when {
            (hasFinance && hasOtp) ->
                "সাবধান! এখানে টাকা বা পিন এবং ওটিপি কোড চাওয়া হচ্ছে। কাউকে কখনো আপনার পিন বা গোপন কোড দেবেন না।"
            (hasLure && (hasFinance || hasSuspiciousLink)) ->
                "সাবধান! এটি একটি প্রতারণার লটারি বা ভুয়া পুরস্কারের মেসেজ হতে পারে। কোনো লিংকে চাপ দেবেন না।"
            (hasThreat && (hasFinance || hasSuspiciousLink)) ->
                "সাবধান! একাউন্ট বন্ধ হওয়ার ভয় দেখিয়ে প্রতারণা করা হতে পারে। কোনো লিংকে চাপ দেবেন না বা কাউকে পিন বলবেন না।"
            hasOtp ->
                "সতর্কতা! এটি একটি গোপন কোড বা ওটিপি। এই নম্বরটি কখনোই অন্য কাউকে ফোনে বলবেন না।"
            else -> null
        }
    }

    private fun checkCommonPhoneMenus(rawText: String): String? {
        val text = rawText.lowercase()
        return when {
            text.contains("storage") && (text.contains("full") || text.contains("low") || text.contains("space")) ->
                "আপনার ফোনের মেমোরি ভরে গেছে। কিছু অপ্রয়োজনীয় ছবি বা ভিডিও মুছে ফেলতে পারেন।"
            text.contains("update") && (text.contains("available") || text.contains("install") || text.contains("system")) ->
                "এটি অ্যাপ বা ফোনের নতুন আপডেট আসার নোটিশ। চাইলে আপডেট বাটনে চাপ দিতে পারেন।"
            text.contains("allow") && text.contains("access") ->
                "এই অ্যাপটি আপনার ফোনের ছবি, ক্যামেরা বা মাইক্রোফোন ব্যবহারের অনুমতি চাইছে। বিশ্বাসযোগ্য অ্যাপ হলে অ্যালাউ বাটনে চাপ দিন।"
            text.contains("battery") && text.contains("low") ->
                "আপনার ফোনের চার্জ কমে গেছে। ফোনটি চার্জে লাগান।"
            text.contains("no internet") || text.contains("offline") || text.contains("check your connection") ->
                "আপনার ফোনে ইন্টারনেট সংযোগ নেই। ওয়াই-ফাই বা মোবাইল ডেটা চালু আছে কি না দেখুন।"
            else -> null
        }
    }

    private fun extractTextFromNode(node: AccessibilityNodeInfo?, builder: StringBuilder) {
        if (node == null || node.isPassword) return

        val text = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()

        if (!text.isNullOrEmpty()) {
            builder.append(text).append(". ")
        } else if (!desc.isNullOrEmpty()) {
            builder.append(desc).append(". ")
        }

        for (i in 0 until node.childCount) {
            extractTextFromNode(node.getChild(i), builder)
        }
    }

    private fun speakAndShow(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        if (isTtsReady) {
            tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "sohayok_tts")
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        if (::tts.isInitialized) {
            tts.stop()
            tts.shutdown()
        }
        if (::enToBnTranslator.isInitialized) {
            enToBnTranslator.close()
        }
        try {
            floatingButton?.let { windowManager.removeView(it) }
        } catch (_: Exception) {}
    }
}
