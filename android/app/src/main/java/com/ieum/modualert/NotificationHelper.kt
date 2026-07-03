package com.ieum.modualert

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlin.random.Random

object NotificationHelper {
    private const val CHANNEL_ID = "modu_alert_simplified"
    private const val CHANNEL_NAME = "쉬운 안내 알림"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "복잡한 재난문자/복지 공고를 쉬운 말로 바꿔 보여드립니다."
        }
        manager?.createNotificationChannel(channel)
    }

    fun postSimplifiedAlert(
        context: Context,
        sourceText: String,
        resultJson: String,
        result: AnalyzeResult,
    ) {
        ensureChannel(context)

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPermission) return

        val intent = Intent(context, ResultActivity::class.java).apply {
            putExtra(ResultActivity.EXTRA_RESULT_JSON, resultJson)
            putExtra(ResultActivity.EXTRA_SOURCE_TEXT, sourceText)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            Random.nextInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val firstAction = result.actions.firstOrNull()
        val bigText = buildString {
            append(result.summary)
            if (firstAction != null) {
                append("\n\n지금 해야 할 일: ")
                append(firstAction)
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("[${result.documentType}] 쉬운 설명")
            .setContentText(result.summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(Random.nextInt(), notification)
    }
}
