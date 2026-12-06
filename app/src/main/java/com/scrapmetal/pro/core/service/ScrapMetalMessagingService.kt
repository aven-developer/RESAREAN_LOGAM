package com.scrapmetal.pro.core.service

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.scrapmetal.pro.R
import com.scrapmetal.pro.presentation.main.MainActivity

/**
 * Firebase Cloud Messaging Service
 * Menangani notifikasi push untuk alert stok rendah, konfirmasi transaksi, dll.
 */
class ScrapMetalMessagingService : FirebaseMessagingService() {

    companion object {
        const val CHANNEL_ID_TRANSACTION = "channel_transaction"
        const val CHANNEL_ID_STOCK = "channel_stock"
        const val CHANNEL_ID_GENERAL = "channel_general"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        // Kirim token ke server / Firestore untuk update
        // TODO: simpan token ke user document di Firestore
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val title = message.notification?.title ?: message.data["title"] ?: "ScrapMetal Pro"
        val body = message.notification?.body ?: message.data["body"] ?: ""
        val type = message.data["type"] ?: "general"

        val channelId = when (type) {
            "transaction" -> CHANNEL_ID_TRANSACTION
            "stock_alert" -> CHANNEL_ID_STOCK
            else -> CHANNEL_ID_GENERAL
        }

        showNotification(title, body, channelId)
    }

    private fun showNotification(title: String, body: String, channelId: String) {
        createNotificationChannels()

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun createNotificationChannels() {
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channels = listOf(
            NotificationChannel(
                CHANNEL_ID_TRANSACTION,
                "Transaksi",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Notifikasi transaksi baru" },

            NotificationChannel(
                CHANNEL_ID_STOCK,
                "Peringatan Stok",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Peringatan stok menipis" },

            NotificationChannel(
                CHANNEL_ID_GENERAL,
                "Umum",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Notifikasi umum" }
        )

        channels.forEach { notificationManager.createNotificationChannel(it) }
    }
}
