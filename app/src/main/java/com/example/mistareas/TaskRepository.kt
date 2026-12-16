package com.example.mistareas

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Todo el acceso a Firestore está aquí (cap. 14).
 *
 * Estructura de la base de datos:
 *   users/{uid}                -> datos del usuario (email, proveedor, último acceso)
 *   users/{uid}/tasks/{taskId} -> cada tarea del usuario
 */
object TaskRepository {

    private const val TAG = "TaskRepository"

    private fun tasksRef(): CollectionReference {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
            ?: throw IllegalStateException("No hay sesión iniciada")
        return FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .collection("tasks")
    }

    /** Escucha la colección en tiempo real: cada cambio llama a onChange con la lista completa. */
    fun listen(
        onChange: (List<Task>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration =
        tasksRef().addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            onChange(snapshot?.toObjects(Task::class.java) ?: emptyList())
        }

    /** Lee una sola tarea (para la pantalla de edición). */
    fun get(id: String, onResult: (Task?) -> Unit, onError: (Exception) -> Unit) {
        tasksRef().document(id).get()
            .addOnSuccessListener { doc -> onResult(doc.toObject(Task::class.java)) }
            .addOnFailureListener(onError)
    }

    /**
     * Crea o actualiza una tarea. Si es nueva, se le asigna el id antes de guardar
     * (así se puede programar su recordatorio enseguida).
     * Firestore guarda primero en el teléfono y luego sincroniza, por eso no esperamos.
     */
    fun save(task: Task) {
        if (task.id.isEmpty()) {
            val doc = tasksRef().document()
            task.id = doc.id
            task.createdAt = Timestamp.now()
            doc.set(task).addOnFailureListener { Log.e(TAG, "Error al crear", it) }
        } else {
            tasksRef().document(task.id).set(task)
                .addOnFailureListener { Log.e(TAG, "Error al guardar", it) }
        }
    }

    fun delete(id: String) {
        tasksRef().document(id).delete()
            .addOnFailureListener { Log.e(TAG, "Error al eliminar", it) }
    }

    /** Vuelve a escribir una tarea borrada (botón "Deshacer"). */
    fun restore(task: Task) {
        tasksRef().document(task.id).set(task)
    }

    fun setCompleted(task: Task, done: Boolean) {
        val changes = hashMapOf<String, Any?>(
            "completed" to done,
            "completedAt" to if (done) Timestamp.now() else null
        )
        // Si se completa con el cronómetro corriendo, se detiene y se suma el tiempo
        if (done && task.isRunning) {
            changes["timeSpentSeconds"] = task.currentSpentSeconds()
            changes["timerStartedAt"] = null
        }
        tasksRef().document(task.id).update(changes)
    }

    /** Inicia o pausa el cronómetro de una tarea. */
    fun toggleTimer(task: Task) {
        val changes = if (task.isRunning) {
            hashMapOf<String, Any?>(
                "timeSpentSeconds" to task.currentSpentSeconds(),
                "timerStartedAt" to null
            )
        } else {
            hashMapOf<String, Any?>("timerStartedAt" to Timestamp.now())
        }
        tasksRef().document(task.id).update(changes)
    }
}
