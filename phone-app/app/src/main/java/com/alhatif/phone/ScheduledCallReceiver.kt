package com.alhatif.phone

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

class ScheduledCallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name=intent.getStringExtra("person_name") ?: "جهة اتصال"
        val number=intent.getStringExtra("person_number") ?: ""
        val channel="scheduled_calls"
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(NotificationChannel(channel,"المكالمات التجريبية",NotificationManager.IMPORTANCE_HIGH))
        val open=Intent(context,MainActivity::class.java).apply {
            flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("scheduled_incoming",true); putExtra("scheduled_name",name); putExtra("scheduled_number",number)
        }
        val pi=PendingIntent.getActivity(context,number.hashCode(),open,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification=NotificationCompat.Builder(context,channel)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("مكالمة واردة تجريبية")
            .setContentText("$name  $number")
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setFullScreenIntent(pi,true)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        manager.notify(number.hashCode(),notification)
    }
}
