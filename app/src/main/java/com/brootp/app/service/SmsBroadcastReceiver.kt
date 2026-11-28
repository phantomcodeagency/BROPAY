package com.brootp.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.brootp.app.BroOtpApplication
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val groupedBySender = LinkedHashMap<String, StringBuilder>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: "Unknown"
            val bodyPart = sms.displayMessageBody ?: sms.messageBody ?: ""
            groupedBySender.getOrPut(sender) { StringBuilder() }.append(bodyPart)
        }

        val pendingResult = goAsync()
        val app = context.applicationContext as BroOtpApplication
        app.applicationScope.launch {
            try {
                for ((sender, bodyBuilder) in groupedBySender) {
                    app.repository.processIncomingSms(
                        sender = sender,
                        body = bodyBuilder.toString()
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
