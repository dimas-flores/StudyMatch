package com.example.mistareas

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude

/**
 * Modelo de una tarea. Cada objeto se guarda como un documento en Firestore:
 *   users/{uid}/tasks/{id}
 *
 * Todos los campos tienen valor por defecto para que Firestore pueda
 * convertir el documento en objeto con toObject(Task::class.java).
 */
data class Task(
    @DocumentId var id: String = "",          // id del documento (no se guarda como campo)
    var title: String = "",
    var description: String = "",
    var dueDate: Timestamp? = null,           // fecha y hora límite
    var durationMinutes: Int = 30,            // duración estimada
    var priority: Int = MEDIUM,               // 0 baja, 1 media, 2 alta
    var category: String = "Personal",
    var completed: Boolean = false,
    var completedAt: Timestamp? = null,
    var timeSpentSeconds: Long = 0,           // tiempo real acumulado con el cronómetro
    var timerStartedAt: Timestamp? = null,    // != null si el cronómetro está corriendo
    var reminderMinutesBefore: Int = -1,      // -1 = sin recordatorio
    var createdAt: Timestamp? = null
) {
    companion object {
        const val LOW = 0
        const val MEDIUM = 1
        const val HIGH = 2
    }

    // Las propiedades marcadas con @Exclude se calculan y NO se guardan en Firestore.

    @get:Exclude
    val isRunning: Boolean
        get() = timerStartedAt != null

    @get:Exclude
    val isOverdue: Boolean
        get() = !completed && dueDate != null &&
                dueDate!!.toDate().time < System.currentTimeMillis()

    /** Segundos dedicados, incluyendo lo que lleva el cronómetro si está corriendo. */
    @Exclude
    fun currentSpentSeconds(now: Long = System.currentTimeMillis()): Long {
        val start = timerStartedAt ?: return timeSpentSeconds
        return timeSpentSeconds + (now - start.toDate().time) / 1000
    }
}
