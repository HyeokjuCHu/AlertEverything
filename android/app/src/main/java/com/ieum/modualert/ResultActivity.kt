package com.ieum.modualert

import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import org.json.JSONObject
import java.util.Locale

class ResultActivity : AppCompatActivity() {
    private lateinit var result: AnalyzeResult
    private var tts: TextToSpeech? = null
    private var largeText = false

    private lateinit var summaryText: TextView
    private lateinit var sourceTextView: TextView
    private lateinit var documentTypeBadge: TextView
    private lateinit var fieldsContainer: LinearLayout
    private lateinit var actionsContainer: LinearLayout

    private val scalableTexts = mutableListOf<Pair<TextView, Float>>()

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
        sourceTextView = findViewById(R.id.sourceText)
        fieldsContainer = findViewById(R.id.fieldsContainer)
        actionsContainer = findViewById(R.id.actionsContainer)

        documentTypeBadge.text = result.documentType
        styleBadge(result.documentType)
        summaryText.text = result.summary
        sourceTextView.text = sourceText

        registerScalable(summaryText, 22f)
        registerScalable(sourceTextView, 15f)

        renderWarnings()
        renderActions()

        addFieldCard("대상", result.target)
        addFieldCard("기한", result.deadline)
        addFieldCard("장소", result.location)
        addFieldCard("금액", result.money)
        addFieldCard("연락처", result.contact)
        if (result.requiredDocuments.isNotEmpty()) {
            addFieldCard(
                "준비물 / 제출 서류",
                ExtractedField(
                    text = result.requiredDocuments.joinToString("\n") { "• $it" },
                    source = null,
                ),
            )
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

    private fun styleBadge(documentType: String) {
        val (bg, fg) = when {
            documentType.contains("재난") -> R.color.badge_disaster_bg to R.color.badge_disaster_text
            documentType.contains("복지") -> R.color.badge_welfare_bg to R.color.badge_welfare_text
            else -> R.color.badge_generic_bg to R.color.badge_generic_text
        }
        documentTypeBadge.background.setTint(getColor(bg))
        documentTypeBadge.setTextColor(getColor(fg))
    }

    private fun renderWarnings() {
        if (result.validation.status != "warning") return
        findViewById<MaterialCardView>(R.id.warningCard).visibility = android.view.View.VISIBLE
        val body = findViewById<TextView>(R.id.warningBody)
        body.text = result.validation.warnings.joinToString("\n") { "• ${it.message}" }
        registerScalable(body, 16f)
    }

    private fun renderActions() {
        result.actions.forEachIndexed { index, action ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(14), 0, 0)
            }
            val number = TextView(this).apply {
                text = (index + 1).toString()
                setTextColor(getColor(android.R.color.white))
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_step_number)
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            }
            val label = TextView(this).apply {
                text = action
                textSize = 17f
                setTextColor(getColor(R.color.on_background))
                setPadding(dp(12), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f,
                )
            }
            registerScalable(label, 17f)
            row.addView(number)
            row.addView(label)
            actionsContainer.addView(row)
        }
        if (result.actions.isEmpty()) {
            findViewById<MaterialCardView>(R.id.actionsCard).visibility = android.view.View.GONE
        }
    }

    private fun addFieldCard(label: String, field: ExtractedField?) {
        if (field == null) return

        val card = MaterialCardView(this).apply {
            radius = dp(20).toFloat()
            cardElevation = 0f
            strokeColor = getColor(R.color.surface_stroke)
            strokeWidth = dp(1)
            setCardBackgroundColor(getColor(R.color.surface))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) }
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }

        val labelView = TextView(this).apply {
            text = label
            setTextColor(getColor(R.color.text_secondary))
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
        }
        val valueView = TextView(this).apply {
            text = field.text
            setTextColor(getColor(R.color.on_background))
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(6), 0, 0)
        }
        registerScalable(valueView, 19f)
        inner.addView(labelView)
        inner.addView(valueView)

        val source = field.source
        if (source != null) {
            val sourceDetail = buildString {
                if (source.page != null) append("${source.page}페이지\n\n")
                append(source.text)
            }
            val sourceButton = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
                text = getString(R.string.show_source)
                textSize = 15f
                setTextColor(getColor(R.color.brand_blue_dark))
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, 0)
                minHeight = dp(40)
                setOnClickListener {
                    AlertDialog.Builder(this@ResultActivity)
                        .setTitle("$label — 원문 근거")
                        .setMessage(sourceDetail)
                        .setPositiveButton("닫기", null)
                        .show()
                }
            }
            inner.addView(sourceButton)
        }

        card.addView(inner)
        fieldsContainer.addView(card)
    }

    private fun registerScalable(view: TextView, baseSize: Float) {
        scalableTexts.add(view to baseSize)
    }

    private fun applyTextScale() {
        val scale = if (largeText) 1.35f else 1f
        for ((view, base) in scalableTexts) {
            view.textSize = base * scale
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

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
