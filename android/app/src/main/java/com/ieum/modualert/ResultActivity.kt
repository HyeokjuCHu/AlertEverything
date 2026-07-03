package com.ieum.modualert

import android.app.AlertDialog
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.util.Locale

class ResultActivity : AppCompatActivity() {
    private lateinit var result: AnalyzeResult
    private var tts: TextToSpeech? = null
    private var largeText = false

    private lateinit var summaryText: TextView
    private lateinit var actionsText: TextView
    private lateinit var sourceTextView: TextView
    private lateinit var warningBanner: TextView
    private lateinit var documentTypeBadge: TextView
    private lateinit var fieldsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_result)

        val resultJson = intent.getStringExtra(EXTRA_RESULT_JSON)
        val sourceText = intent.getStringExtra(EXTRA_SOURCE_TEXT).orEmpty()
        if (resultJson == null) {
            finish()
            return
        }
        result = AnalyzeResult.fromJson(JSONObject(resultJson))

        documentTypeBadge = findViewById(R.id.documentTypeBadge)
        summaryText = findViewById(R.id.summaryText)
        actionsText = findViewById(R.id.actionsText)
        sourceTextView = findViewById(R.id.sourceText)
        warningBanner = findViewById(R.id.warningBanner)
        fieldsContainer = findViewById(R.id.fieldsContainer)

        documentTypeBadge.text = result.documentType
        summaryText.text = result.summary
        actionsText.text = result.actions.mapIndexed { i, a -> "${i + 1}. $a" }.joinToString("\n")
        sourceTextView.text = "원문\n$sourceText"

        if (result.validation.status == "warning") {
            warningBanner.visibility = android.view.View.VISIBLE
            warningBanner.text = "검증 경고\n" +
                result.validation.warnings.joinToString("\n") { "- ${it.message}" }
        }

        addFieldCard("대상", result.target)
        addFieldCard("기한", result.deadline)
        addFieldCard("장소", result.location)
        addFieldCard("금액", result.money)
        addFieldCard("연락처", result.contact)
        if (result.requiredDocuments.isNotEmpty()) {
            addSimpleCard("준비물 / 제출 서류", result.requiredDocuments.joinToString("\n") { "- $it" })
        }

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) tts?.language = Locale.KOREAN
        }

        findViewById<Button>(R.id.largeTextToggle).setOnClickListener {
            largeText = !largeText
            applyTextScale()
        }
        findViewById<Button>(R.id.readAloudButton).setOnClickListener {
            val toSpeak = (listOf(result.summary) + result.actions).joinToString(". ")
            tts?.speak(toSpeak, TextToSpeech.QUEUE_FLUSH, null, "modu_alert_tts")
        }
    }

    private fun addFieldCard(label: String, field: ExtractedField?) {
        if (field == null) return
        addSimpleCard(label, field.text, field.source?.let { source ->
            buildString {
                if (source.page != null) append("${source.page}페이지\n")
                append(source.text)
            }
        })
    }

    private fun addSimpleCard(label: String, value: String, sourceDetail: String? = null) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 20, 24, 20)
            setBackgroundResource(R.drawable.badge_background)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = 16 }
        }
        val labelView = TextView(this).apply {
            text = label
            setTextColor(getColor(R.color.brand_blue_dark))
            textSize = 14f
        }
        val valueView = TextView(this).apply {
            text = value
            setTextColor(getColor(R.color.on_background))
            textSize = 18f
            setPadding(0, 8, 0, 0)
        }
        card.addView(labelView)
        card.addView(valueView)

        if (sourceDetail != null) {
            val sourceButton = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
                text = getString(R.string.show_source)
                gravity = Gravity.START
                setPadding(0, 8, 0, 0)
                setOnClickListener {
                    AlertDialog.Builder(this@ResultActivity)
                        .setTitle("$label - 원문 근거")
                        .setMessage(sourceDetail)
                        .setPositiveButton("닫기", null)
                        .show()
                }
            }
            card.addView(sourceButton)
        }

        fieldsContainer.addView(card)
    }

    private fun applyTextScale() {
        val scale = if (largeText) 1.4f else 1f
        summaryText.textSize = 20f * scale
        actionsText.textSize = 18f * scale
        sourceTextView.textSize = 14f * scale
        for (i in 0 until fieldsContainer.childCount) {
            val card = fieldsContainer.getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until card.childCount) {
                val view = card.getChildAt(j)
                if (view is TextView && view.textSize > 0) {
                    view.textSize = if (view.currentTextColor == getColor(R.color.brand_blue_dark)) {
                        14f * scale
                    } else {
                        18f * scale
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_RESULT_JSON = "extra_result_json"
        const val EXTRA_SOURCE_TEXT = "extra_source_text"
    }
}
