package com.example.mistareas

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton

/**
 * Adaptador del RecyclerView: convierte cada Task en una fila (item_task.xml).
 * ListAdapter + DiffUtil calculan qué filas cambiaron y solo redibujan esas.
 */
class TaskAdapter(
    private val onClick: (Task) -> Unit,
    private val onToggleDone: (Task, Boolean) -> Unit,
    private val onToggleTimer: (Task) -> Unit
) : ListAdapter<Task, TaskAdapter.TaskViewHolder>(DIFF) {

    companion object {
        /** Se usa cada segundo para refrescar solo el cronómetro, no toda la fila. */
        const val PAYLOAD_TICK = "tick"

        private val DIFF = object : DiffUtil.ItemCallback<Task>() {
            override fun areItemsTheSame(a: Task, b: Task) = a.id == b.id
            override fun areContentsTheSame(a: Task, b: Task) = a == b
        }
    }

    class TaskViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val viewPriority: View = view.findViewById(R.id.viewPriority)
        val cbDone: CheckBox = view.findViewById(R.id.cbDone)
        val tvTitle: TextView = view.findViewById(R.id.tvTitle)
        val tvDescription: TextView = view.findViewById(R.id.tvDescription)
        val tvDue: TextView = view.findViewById(R.id.tvDue)
        val tvDuration: TextView = view.findViewById(R.id.tvDuration)
        val tvCategory: TextView = view.findViewById(R.id.tvCategory)
        val btnTimer: MaterialButton = view.findViewById(R.id.btnTimer)
        val tvSpent: TextView = view.findViewById(R.id.tvSpent)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_task, parent, false)
        return TaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        bind(holder, getItem(position))
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_TICK)) {
            bindTimer(holder, getItem(position))
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    private fun bind(h: TaskViewHolder, task: Task) {
        val ctx = h.itemView.context
        fun color(res: Int) = ContextCompat.getColor(ctx, res)

        // Título (tachado si está completada)
        h.tvTitle.text = task.title
        h.tvTitle.paintFlags = if (task.completed)
            h.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        else
            h.tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        h.itemView.alpha = if (task.completed) 0.55f else 1f

        h.tvDescription.text = task.description
        h.tvDescription.isVisible = task.description.isNotBlank()

        // Fecha límite (en rojo si está vencida)
        val due = task.dueDate?.toDate()
        h.tvDue.text = when {
            due == null -> "Sin fecha"
            task.isOverdue -> "Vencida · ${Format.due(due)}"
            else -> Format.due(due)
        }
        h.tvDue.setTextColor(color(if (task.isOverdue) R.color.salmon_dark else R.color.gray_medium))

        h.tvDuration.text = Format.minutes(task.durationMinutes)
        h.tvCategory.text = task.category

        // Barra de prioridad
        h.viewPriority.setBackgroundColor(
            color(
                when (task.priority) {
                    Task.HIGH -> R.color.salmon_dark
                    Task.MEDIUM -> R.color.orange
                    else -> R.color.blue_light
                }
            )
        )

        // Checkbox: se quita el listener antes de marcarlo para no disparar el evento
        h.cbDone.setOnCheckedChangeListener(null)
        h.cbDone.isChecked = task.completed
        h.cbDone.setOnCheckedChangeListener { _, checked -> onToggleDone(task, checked) }

        h.itemView.setOnClickListener { onClick(task) }

        h.btnTimer.isVisible = !task.completed
        h.btnTimer.setOnClickListener { onToggleTimer(task) }

        bindTimer(h, task)
    }

    /** Dibuja el estado del cronómetro: icono play/pausa y tiempo acumulado. */
    private fun bindTimer(h: TaskViewHolder, task: Task) {
        val ctx = h.itemView.context
        val spent = task.currentSpentSeconds()
        val estimated = task.durationMinutes * 60L

        h.tvSpent.isVisible = spent > 0 || task.isRunning
        h.tvSpent.text = Format.clock(spent)
        h.tvSpent.setTextColor(
            ContextCompat.getColor(
                ctx,
                when {
                    estimated in 1 until spent -> R.color.salmon_dark  // se pasó del tiempo estimado
                    task.isRunning -> R.color.green
                    else -> R.color.gray_medium
                }
            )
        )
        h.btnTimer.setIconResource(if (task.isRunning) R.drawable.ic_pause else R.drawable.ic_play)
    }
}
