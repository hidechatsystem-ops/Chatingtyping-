package com.example.webrtc

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object NotificationHelper {
    private const val CHANNEL_MESSAGES = "chatingtyping_messages"
    private const val CHANNEL_CALLS = "chatingtyping_calls"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val msgChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                context.getString(R.string.notif_channel_messages),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Neon chat messages, reactions, and story replies"
            }
            val callChannel = NotificationChannel(
                CHANNEL_CALLS,
                context.getString(R.string.notif_channel_calls),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming WebRTC audio and video calls"
            }
            manager.createNotificationChannel(msgChannel)
            manager.createNotificationChannel(callChannel)
        }
    }

    fun showBrandedNotification(
        context: Context,
        title: String,
        body: String,
        isCall: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            if (isCall) 201 else 101,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeLogoBitmap = createBrandedNotificationBitmap(128)
        val notification = NotificationCompat.Builder(
            context,
            if (isCall) CHANNEL_CALLS else CHANNEL_MESSAGES
        )
            .setSmallIcon(R.drawable.ic_chatingtyping_notif)
            .setLargeIcon(largeLogoBitmap)
            .setContentTitle(title)
            .setContentText(body)
            .setColor(0xFF9D2BFF.toInt())
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(
            if (isCall) 9001 else (System.currentTimeMillis() % 10000).toInt(),
            notification
        )
        return true
    }

    private fun createBrandedNotificationBitmap(size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = size.toFloat()
        val h = size.toFloat()

        // Transparent background, glossy purple bubble + white eyes + golden crown
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w, h,
                intArrayOf(0xFFD54DFF.toInt(), 0xFF9D2BFF.toInt(), 0xFF5D0EC7.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        val rect = RectF(w * 0.10f, h * 0.22f, w * 0.82f, h * 0.82f)
        canvas.drawRoundRect(rect, w * 0.20f, w * 0.20f, bubblePaint)

        val tail = Path().apply {
            moveTo(w * 0.56f, h * 0.78f)
            lineTo(w * 0.85f, h * 0.92f)
            lineTo(w * 0.78f, h * 0.72f)
            close()
        }
        canvas.drawPath(tail, bubblePaint)

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        canvas.drawCircle(w * 0.36f, h * 0.52f, w * 0.068f, eyePaint)
        canvas.drawCircle(w * 0.56f, h * 0.52f, w * 0.068f, eyePaint)

        val crownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFD54F.toInt() }
        val crown = Path().apply {
            moveTo(w * 0.58f, h * 0.28f)
            lineTo(w * 0.62f, h * 0.10f)
            lineTo(w * 0.72f, h * 0.20f)
            lineTo(w * 0.81f, h * 0.07f)
            lineTo(w * 0.84f, h * 0.22f)
            lineTo(w * 0.95f, h * 0.16f)
            lineTo(w * 0.88f, h * 0.34f)
            close()
        }
        canvas.drawPath(crown, crownPaint)
        return bitmap
    }
}
