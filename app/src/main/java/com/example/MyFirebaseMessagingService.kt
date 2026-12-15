package com.example

import android.util.Log
import com.example.webrtc.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MyFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "ChatingTypingFCM"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Refreshed FCM registration token")
        val uid = Firebase.auth.currentUser?.uid ?: return
        val dbId = runCatching { getString(R.string.firestore_database_id) }.getOrNull() ?: return
        serviceScope.launch {
            runCatching {
                FirebaseFirestore.getInstance(dbId)
                    .collection("users")
                    .document(uid)
                    .update(
                        mapOf(
                            "fcmToken" to token.take(512),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }.onFailure { err ->
                Log.w(TAG, "Unable to sync refreshed FCM token: ${err.message}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val title = remoteMessage.notification?.title?.takeIf { it.isNotBlank() }
            ?: remoteMessage.data["title"]?.takeIf { it.isNotBlank() }
            ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body?.takeIf { it.isNotBlank() }
            ?: remoteMessage.data["body"]?.takeIf { it.isNotBlank() }
            ?: remoteMessage.data["message"]?.takeIf { it.isNotBlank() }
            ?: return

        val type = remoteMessage.data["type"].orEmpty()
        val isCall = type.equals("CALL", ignoreCase = true) ||
            remoteMessage.data["isCall"].equals("true", ignoreCase = true)

        NotificationHelper.showBrandedNotification(
            context = applicationContext,
            title = title,
            body = body,
            isCall = isCall
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
