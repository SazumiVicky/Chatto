package com.sazumi.chatto

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person as NoticePerson
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

object Notifier {
    private const val sazumi_channel = "messages"
    private const val sazumi_ring_channel = "calls"
    private const val sazumi_talk_channel = "talking"
    const val sazumi_chat_key = "chat"
    const val sazumi_reply_key = "reply"
    const val sazumi_answer_key = "answer"

    fun prepare(sazumi_context: Context) {
        sazumi_context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(sazumi_channel, "Messages", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(sazumi_ring_channel, "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(
                        Settings.System.DEFAULT_RINGTONE_URI,
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                    )
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 800, 700, 800, 700)
                },
                NotificationChannel(sazumi_talk_channel, "Ongoing calls", NotificationManager.IMPORTANCE_LOW),
            )
        )
    }

    private fun openCall(sazumi_context: Context, sazumi_action: String, sazumi_answer: String) = PendingIntent.getActivity(
        sazumi_context,
        sazumi_action.hashCode(),
        Intent(sazumi_context, MainActivity::class.java).setAction(sazumi_action).putExtra(sazumi_answer_key, sazumi_answer),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun endCall(sazumi_context: Context) = PendingIntent.getBroadcast(
        sazumi_context, 1, Intent(sazumi_context, CallReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun ring(sazumi_context: Context, sazumi_name: String, sazumi_id: String) {
        val sazumi_open = openCall(sazumi_context, "ring", "")
        val sazumi_notice = NotificationCompat.Builder(sazumi_context, sazumi_ring_channel)
            .setSmallIcon(R.drawable.icon_notice)
            .setColor(0xFFC2345F.toInt())
            .setContentTitle(sazumi_name)
            .setContentText("Incoming voice call")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setTimeoutAfter(50_000)
            .setContentIntent(sazumi_open)
            .setFullScreenIntent(sazumi_open, true)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    NoticePerson.Builder().setName(sazumi_name).setImportant(true).build(),
                    endCall(sazumi_context), openCall(sazumi_context, "answer", sazumi_id),
                )
            )
            .build()
        sazumi_notice.flags = sazumi_notice.flags or Notification.FLAG_INSISTENT
        try {
            NotificationManagerCompat.from(sazumi_context).notify("call", 2, sazumi_notice)
        } catch (sazumi_error: SecurityException) {
            return
        }
    }

    fun hush(sazumi_context: Context) = NotificationManagerCompat.from(sazumi_context).cancel("call", 2)

    fun talking(sazumi_context: Context): Notification = NotificationCompat.Builder(sazumi_context, sazumi_talk_channel)
        .setSmallIcon(R.drawable.icon_notice)
        .setColor(0xFFC2345F.toInt())
        .setContentTitle("Voice call")
        .setContentText("Tap to go back to your call")
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setOngoing(true)
        .setContentIntent(openCall(sazumi_context, "talk", ""))
        .addAction(R.drawable.icon_notice, "End call", endCall(sazumi_context))
        .build()

    fun preview(sazumi_type: String, sazumi_text: String, sazumi_seconds: Int) = when (sazumi_type) {
        "photo" -> "Photo"
        "voice" -> "Voice message, ${clock(sazumi_seconds)}"
        "call" -> if (sazumi_seconds > 0) "Voice call, ${clock(sazumi_seconds)}" else sazumi_text
        else -> sazumi_text
    }

    fun show(sazumi_context: Context, sazumi_engine: Engine, sazumi_messages: List<Message>) {
        val sazumi_dao = sazumi_engine.sazumi_dao
        if (sazumi_dao.setting("notifications") == "0" || !allowed(sazumi_context)) return
        sazumi_messages.groupBy { it.sazumi_chat }.forEach { (sazumi_id, sazumi_group) ->
            val sazumi_chat = sazumi_dao.chat(sazumi_id)
            if (sazumi_chat == null || sazumi_chat.sazumi_muted || sazumi_engine.sazumi_open_chat == sazumi_id) return@forEach
            val sazumi_active = NotificationManagerCompat.from(sazumi_context).activeNotifications
                .firstOrNull { it.tag == sazumi_id }?.notification
            val sazumi_style = sazumi_active?.let { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(it) }
                ?: NotificationCompat.MessagingStyle(NoticePerson.Builder().setName("You").build())
            if (sazumi_chat.sazumi_group) {
                sazumi_style.setConversationTitle(sazumi_chat.sazumi_name)
                sazumi_style.setGroupConversation(true)
            }
            sazumi_group.forEach {
                val sazumi_name = sazumi_dao.person(it.sazumi_sender)?.sazumi_title ?: "New person"
                sazumi_style.addMessage(
                    preview(it.sazumi_type, it.sazumi_text, it.sazumi_seconds),
                    it.sazumi_at,
                    NoticePerson.Builder().setName(sazumi_name).setKey(it.sazumi_sender).build(),
                )
            }
            post(sazumi_context, sazumi_chat, sazumi_style)
        }
    }

    private fun post(sazumi_context: Context, sazumi_chat: Chat, sazumi_style: NotificationCompat.MessagingStyle) {
        val sazumi_id = sazumi_chat.sazumi_id
        val sazumi_open = PendingIntent.getActivity(
            sazumi_context,
            sazumi_id.hashCode(),
            Intent(sazumi_context, MainActivity::class.java).setAction("open.$sazumi_id").putExtra(sazumi_chat_key, sazumi_id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val sazumi_builder = NotificationCompat.Builder(sazumi_context, sazumi_channel)
            .setSmallIcon(R.drawable.icon_notice)
            .setColor(0xFFC2345F.toInt())
            .setStyle(sazumi_style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(sazumi_open)
        if (sazumi_chat.sazumi_state == Chat.sazumi_active) {
            val sazumi_reply = PendingIntent.getBroadcast(
                sazumi_context,
                sazumi_id.hashCode(),
                Intent(sazumi_context, ReplyReceiver::class.java).setAction("reply.$sazumi_id").putExtra(sazumi_chat_key, sazumi_id),
                PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
            )
            sazumi_builder.addAction(
                NotificationCompat.Action.Builder(R.drawable.icon_notice, "Reply", sazumi_reply)
                    .addRemoteInput(RemoteInput.Builder(sazumi_reply_key).setLabel("Message").build())
                    .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
                    .build()
            )
        }
        try {
            NotificationManagerCompat.from(sazumi_context).notify(sazumi_id, 1, sazumi_builder.build())
        } catch (sazumi_error: SecurityException) {
            return
        }
    }

    fun allowed(sazumi_context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(sazumi_context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun clear(sazumi_context: Context, sazumi_chat: String) = NotificationManagerCompat.from(sazumi_context).cancel(sazumi_chat, 1)

    fun clearAll(sazumi_context: Context) = NotificationManagerCompat.from(sazumi_context).cancelAll()
}

class ReplyReceiver : BroadcastReceiver() {
    override fun onReceive(sazumi_context: Context, sazumi_intent: Intent) {
        val sazumi_chat = sazumi_intent.getStringExtra(Notifier.sazumi_chat_key) ?: return
        val sazumi_text = RemoteInput.getResultsFromIntent(sazumi_intent)?.getCharSequence(Notifier.sazumi_reply_key)?.toString()
        val sazumi_engine = (sazumi_context.applicationContext as App).sazumi_engine
        val sazumi_wait = goAsync()
        sazumi_engine.act {
            try {
                sazumi_engine.awaitReady()
                if (!sazumi_text.isNullOrBlank()) sazumi_engine.sendText(sazumi_chat, sazumi_text).join()
                sazumi_engine.seen(sazumi_chat).join()
                withTimeoutOrNull(8000) { sazumi_engine.sync() }
            } finally {
                sazumi_wait.finish()
            }
        }
    }
}

class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(sazumi_message: RemoteMessage) {
        SyncWorker.soon(applicationContext)
        runBlocking { withTimeoutOrNull(18_000) { (application as App).sazumi_engine.sync() } }
    }

    @Deprecated("Deprecated in Java")
    override fun onNewToken(sazumi_token: String) = SyncWorker.soon(applicationContext)
}
