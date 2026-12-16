package com.example.mistareas

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

/**
 * Muestra la notificación de recordatorio de una tarea.
 * WorkManager lo ejecuta cuando llega la hora programada, aunque la app esté cerrada.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val taskId = inputData.getString(KEY_ID) ?: return Result.success()
        val title = inputData.getString(KEY_TITLE) ?: return Result.success()
        val text = inputData.getString(KEY_TEXT) ?: ""
        showNotification(applicationContext, taskId, title, text)
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "recordatorios"
        private const val KEY_ID = "id"
        private const val KEY_TITLE = "title"
        private const val KEY_TEXT = "text"

        private fun workName(taskId: String) = "reminder_$taskId"

        fun createChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Recordatorios de tareas",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Avisos antes de la hora límite de tus tareas" }
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        /**
         * Programa (o reprograma) el recordatorio de una tarea.
         * Devuelve false si la tarea no lo necesita o si la hora ya pasó.
         */
        fun schedule(context: Context, task: Task): Boolean {
            cancel(context, task.id)
            val due = task.dueDate?.toDate() ?: return false
            if (task.completed || task.reminderMinutesBefore < 0) return false

            val triggerAt = due.time - task.reminderMinutesBefore * 60_000L
            val delay = triggerAt - System.currentTimeMillis()
            if (delay <= 0) return false

            val text = "Vence ${Format.dateTime(due)} · ${Format.minutes(task.durationMinutes)} estimados"
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(KEY_ID to task.id, KEY_TITLE to task.title, KEY_TEXT to text))
                .build()

            WorkManager.getInstance(context)
                .enqueueUniqueWork(workName(task.id), ExistingWorkPolicy.REPLACE, request)
            return true
        }

        fun cancel(context: Context, taskId: String) {
            if (taskId.isEmpty()) return
            WorkManager.getInstance(context).cancelUniqueWork(workName(taskId))
        }

        fun cancelAll(context: Context) {
            WorkManager.getInstance(context).cancelAllWork()
        }

        private fun showNotification(context: Context, taskId: String, title: String, text: String) {
            // En Android 13+ se necesita el permiso concedido por el usuario
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) return

            val openApp = PendingIntent.getActivity(
                context, 0,
                Intent(context, LoginActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_check)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()

            NotificationManagerCompat.from(context).notify(taskId.hashCode(), notification)
        }
    }
}
