package com.ieum.modualert

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var permissionStatus: TextView
    private lateinit var serverUrlInput: EditText
    private lateinit var historyContainer: LinearLayout
    private lateinit var testAlertButton: Button

    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val sampleAlertText =
        "[재난문자] 오늘 오후 폭염특보가 발효되었습니다. 야외활동을 자제하여 주시기 바랍니다. " +
            "만 65세 이상 어르신 대상 무더위 쉼터 이용을 안내하며, 8월 20일까지 운영합니다."

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        permissionStatus = findViewById(R.id.permissionStatus)
        serverUrlInput = findViewById(R.id.serverUrlInput)
        historyContainer = findViewById(R.id.historyContainer)
        testAlertButton = findViewById(R.id.testAlertButton)

        serverUrlInput.setText(Prefs.getServerUrl(this))

        findViewById<Button>(R.id.grantPermissionButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<Button>(R.id.saveServerUrlButton).setOnClickListener {
            Prefs.setServerUrl(this, serverUrlInput.text.toString())
            Toast.makeText(this, "서버 주소를 저장했습니다.", Toast.LENGTH_SHORT).show()
        }

        testAlertButton.setOnClickListener { runTestAlert() }

        findViewById<Button>(R.id.openDocumentInputButton).setOnClickListener {
            startActivity(Intent(this, DocumentInputActivity::class.java))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        NotificationHelper.ensureChannel(this)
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
                textSize = 14f
            }
            historyContainer.addView(empty)
            return
        }

        for (entry in entries) {
            val card = TextView(this).apply {
                val time = DateFormat.format("MM/dd HH:mm", entry.timestampMillis)
                text = "$time  ${entry.sourceText.take(40)}"
                textSize = 15f
                setPadding(20, 20, 20, 20)
                setBackgroundResource(R.drawable.badge_background)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = 12 }
                setOnClickListener {
                    val intent = Intent(this@MainActivity, ResultActivity::class.java).apply {
                        putExtra(ResultActivity.EXTRA_RESULT_JSON, entry.resultJson)
                        putExtra(ResultActivity.EXTRA_SOURCE_TEXT, entry.sourceText)
                    }
                    startActivity(intent)
                }
            }
            historyContainer.addView(card)
        }
    }
}
