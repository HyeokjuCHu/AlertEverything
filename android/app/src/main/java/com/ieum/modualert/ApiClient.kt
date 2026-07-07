package com.ieum.modualert

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object ApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val pdfMediaType = "application/pdf".toMediaType()

    /** Calls POST {baseUrl}/api/analyze/text (backend/api/main.py) and returns the raw JSON body. */
    suspend fun analyzeText(baseUrl: String, text: String): String {
        val body = JSONObject().put("text", text).toString().toRequestBody(jsonMediaType)
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/api/analyze/text")
            .post(body)
            .build()
        return execute(request)
    }

    /** Calls POST {baseUrl}/api/analyze/pdf (backend/api/main.py) and returns the raw JSON body. */
    suspend fun analyzePdf(baseUrl: String, pdfBytes: ByteArray, filename: String): String {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", filename, pdfBytes.toRequestBody(pdfMediaType))
            .build()
        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/api/analyze/pdf")
            .post(body)
            .build()
        return execute(request)
    }

    private suspend fun execute(request: Request): String {
        return suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: okhttp3.Response) {
                    response.use {
                        val bodyString = it.body?.string().orEmpty()
                        if (!it.isSuccessful) {
                            continuation.resumeWithException(
                                IOException("서버 오류 (${it.code}): $bodyString")
                            )
                            return
                        }
                        continuation.resume(bodyString)
                    }
                }
            })
        }
    }
}
