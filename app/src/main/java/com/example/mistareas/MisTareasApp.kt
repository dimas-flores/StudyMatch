package com.example.mistareas

import android.app.Application

/** Se ejecuta una vez al abrir la app: crea el canal de notificaciones. */
class MisTareasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ReminderWorker.createChannel(this)
    }
}
