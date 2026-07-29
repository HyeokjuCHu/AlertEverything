package com.ieum.modualert

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var permissionStatus: TextView
    private lateinit var permissionIcon: ImageView
    private lateinit var grantPermissionButton: Button
    private lateinit var serverUrlInput: EditText
    private lateinit var historyContainer: LinearLayout
    private lateinit var testAlertButton: Button

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val sampleAlertText =
        "[안전안내문자] 오늘 낮 최고기온 35도로 폭염특보가 발효되었습니다. 밤사이 열대야가 " +
            "이어지고, 건조한 날씨로 화재위험경보가 발령되었으니 불씨 관리에 유의하시기 바랍니다."

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        permissionStatus = findViewById(R.id.permissionStatus)
        permissionIcon = findViewById(R.id.permissionIcon)
        grantPermissionButton = findViewById(R.id.grantPermissionButton)
        serverUrlInput = findViewById(R.id.serverUrlInput)
        historyContainer = findViewById(R.id.historyContainer)
        testAlertButton = findViewById(R.id.testAlertButton)

        serverUrlInput.setText(Prefs.getServerUrl(this))

        grantPermissionButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<Button>(R.id.saveServerUrlButton).setOnClickListener {
            Prefs.setServerUrl(this, serverUrlInput.text.toString())
            Toast.makeText(this, "서버 주소를 저장했습니다.", Toast.LENGTH_SHORT).show()
        }

        findViewById<MaterialSwitch>(R.id.autoReadAloudSwitch).apply {
            isChecked = Prefs.isAutoReadAloudEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                Prefs.setAutoReadAloudEnabled(this@MainActivity, checked)
            }
        }

        testAlertButton.setOnClickListener { runTestAlert() }

        findViewById<Button>(R.id.openDocumentInputButton).setOnClickListener {
            startActivity(Intent(this, DocumentInputActivity::class.java))
        }

        val devSection = findViewById<LinearLayout>(R.id.devSettingsSection)
        findViewById<TextView>(R.id.devSettingsToggle).setOnClickListener {
            devSection.visibility =
                if (devSection.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }

        renderHowItWorks()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        NotificationHelper.ensureChannel(this)
        VoiceReader.warmUp(this)
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatus()
        renderHistory()
    }

    private fun updatePermissionStatus() {
        val enabled = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        permissionStatus.text = getString(
            if (enabled) R.string.permission_granted else R.string.permission_not_granted,
        )
        permissionIcon.setImageResource(
            if (enabled) R.drawable.ic_check_circle else R.drawable.ic_error_circle,
        )
        grantPermissionButton.visibility = if (enabled) View.GONE else View.VISIBLE
    }

    private fun renderHowItWorks() {
        val steps = listOf(
            getString(R.string.step_1),
            getString(R.string.step_2),
            getString(R.string.step_3),
            getString(R.string.step_4),
        )
        val container = findViewById<LinearLayout>(R.id.howItWorksSteps)
        container.removeAllViews()
        steps.forEachIndexed { index, step ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, 14, 0, 0)
            }
            val number = TextView(this).apply {
                text = (index + 1).toString()
                setTextColor(getColor(android.R.color.white))
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = android.view.Gravity.CENTER
                setBackgroundResource(R.drawable.bg_step_number)
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            }
            val label = TextView(this).apply {
                text = step
                textSize = 17f
                setTextColor(getColor(R.color.on_background))
                setPadding(dp(12), 0, 0, 0)
            }
            row.addView(number)
            row.addView(label)
            container.addView(row)
        }
    }

    private fun runTestAlert() {
        testAlertButton.isEnabled = false
        lifecycleScope.launch {
            val result = AlertProcessor.process(this@MainActivity, sampleAlertText)
            testAlertButton.isEnabled = true
            result.onSuccess {
                Toast.makeText(this@MainActivity, "분석 완료! 알림을 확인하세요.", Toast.LENGTH_SHORT).show()
                renderHistory()
            }.onFailure {
                Toast.makeText(
                    this@MainActivity,
                    "분석 실패: ${it.message ?: "서버에 연결할 수 없습니다."}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun renderHistory() {
        historyContainer.removeAllViews()
        val entries = HistoryStore.getAll(this)
        if (entries.isEmpty()) {
            val empty = TextView(this).apply {
                text = getString(R.string.empty_history)
                textSize = 16f
                setTextColor(getColor(R.color.text_secondary))
                setPadding(0, dp(12), 0, 0)
            }
            historyContainer.addView(empty)
            return
        }

        val inflater = LayoutInflater.from(this)
        for (entry in entries) {
            val card = inflater.inflate(R.layout.item_history, historyContainer, false)

            val badge = card.findViewById<TextView>(R.id.historyBadge)
            val time = card.findViewById<TextView>(R.id.historyTime)
            val summary = card.findViewById<TextView>(R.id.historySummary)

            val (documentType, summaryText) = try {
                val json = JSONObject(entry.resultJson)
                json.optString("document_type", "공공 안내문") to
                    json.optString("summary", entry.sourceText)
            } catch (_: Exception) {
                "공공 안내문" to entry.sourceText
            }

            badge.text = documentType
            styleBadge(badge, documentType)
            time.text = DateFormat.format("MM/dd HH:mm", entry.timestampMillis)
            summary.text = summaryText

            card.setOnClickListener {
                val intent = Intent(this, ResultActivity::class.java).apply {
                    putExtra(ResultActivity.EXTRA_RESULT_JSON, entry.resultJson)
                    putExtra(ResultActivity.EXTRA_SOURCE_TEXT, entry.sourceText)
                }
                startActivity(intent)
            }
            historyContainer.addView(card)
        }
    }

    private fun styleBadge(badge: TextView, documentType: String) {
        val (bg, fg) = when {
            documentType.contains("재난") -> R.color.badge_disaster_bg to R.color.badge_disaster_text
            documentType.contains("복지") -> R.color.badge_welfare_bg to R.color.badge_welfare_text
            else -> R.color.badge_generic_bg to R.color.badge_generic_text
        }
        badge.background.setTint(getColor(bg))
        badge.setTextColor(getColor(fg))
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
