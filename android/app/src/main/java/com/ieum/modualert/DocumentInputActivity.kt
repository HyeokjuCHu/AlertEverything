package com.ieum.modualert

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Manual "공문 넣어서 확인하기" path: paste text or attach a PDF and get the
 * same analysis a captured notification would produce (section: 수동 경로).
 * Reuses the existing backend endpoints, no separate pipeline.
 */
class DocumentInputActivity : AppCompatActivity() {
    private lateinit var textInput: EditText
    private lateinit var selectedFileName: TextView
    private lateinit var analyzeButton: Button
    private lateinit var progressBar: LinearProgressIndicator
    private var selectedPdfUri: Uri? = null

    private val pickPdf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        selectedPdfUri = uri
        selectedFileName.text = queryFileName(uri)
        selectedFileName.visibility = android.view.View.VISIBLE
        textInput.text.clear()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_document_input)

        textInput = findViewById(R.id.documentTextInput)
        selectedFileName = findViewById(R.id.selectedFileName)
        analyzeButton = findViewById(R.id.analyzeButton)
        progressBar = findViewById(R.id.progressBar)

        findViewById<Button>(R.id.attachPdfButton).setOnClickListener {
            pickPdf.launch(arrayOf("application/pdf"))
        }

        analyzeButton.setOnClickListener { runAnalysis() }
    }

    private fun queryFileName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0 && cursor.moveToFirst()) return cursor.getString(nameIndex)
        }
        return uri.lastPathSegment ?: "document.pdf"
    }

    private fun runAnalysis() {
        val pdfUri = selectedPdfUri
        val text = textInput.text.toString().trim()
        if (pdfUri == null && text.isEmpty()) {
            Toast.makeText(this, "문장을 입력하거나 PDF를 첨부해주세요.", Toast.LENGTH_SHORT).show()
            return
        }

        analyzeButton.isEnabled = false
        analyzeButton.text = getString(R.string.analyzing)
        progressBar.visibility = android.view.View.VISIBLE

        lifecycleScope.launch {
            try {
                val baseUrl = Prefs.getServerUrl(this@DocumentInputActivity)
                val (rawJson, sourceLabel) = if (pdfUri != null) {
                    val bytes = contentResolver.openInputStream(pdfUri)?.use { it.readBytes() }
                        ?: throw java.io.IOException("파일을 읽을 수 없습니다.")
                    val name = queryFileName(pdfUri)
                    ApiClient.analyzePdf(baseUrl, bytes, name) to "PDF 문서: $name"
                } else {
                    ApiClient.analyzeText(baseUrl, text) to text
                }

                HistoryStore.add(this@DocumentInputActivity, sourceLabel, rawJson)
                AnalyzeResult.fromJson(JSONObject(rawJson)) // validate shape before navigating

                val intent = Intent(this@DocumentInputActivity, ResultActivity::class.java).apply {
                    putExtra(ResultActivity.EXTRA_RESULT_JSON, rawJson)
                    putExtra(ResultActivity.EXTRA_SOURCE_TEXT, sourceLabel)
                }
                startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(
                    this@DocumentInputActivity,
                    "분석 실패: ${e.message ?: "서버에 연결할 수 없습니다."}",
                    Toast.LENGTH_LONG,
                ).show()
            } finally {
                analyzeButton.isEnabled = true
                analyzeButton.text = getString(R.string.analyze_now)
                progressBar.visibility = android.view.View.GONE
            }
        }
    }
}
