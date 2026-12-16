package com.example.mistareas

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.Timestamp
import java.util.Calendar

/** Formulario para crear una tarea nueva o editar una existente. */
class TaskEditActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ID = "taskId"

        /** Minutos antes de la hora límite. Mismo orden que @array/reminders. */
        private val REMINDER_VALUES = intArrayOf(-1, 0, 5, 15, 30, 60, 1440)

        private val QUICK_DURATIONS = listOf(15, 30, 45, 60, 90, 120)
    }

    private var task = Task()
    private var dueCal: Calendar? = null   // fecha y hora elegidas (null = sin fecha)

    private lateinit var toolbar: MaterialToolbar
    private lateinit var tilTitle: TextInputLayout
    private lateinit var etTitle: TextInputEditText
    private lateinit var etDescription: TextInputEditText
    private lateinit var btnDate: MaterialButton
    private lateinit var btnTime: MaterialButton
    private lateinit var btnClearDate: MaterialButton
    private lateinit var tilDuration: TextInputLayout
    private lateinit var etDuration: TextInputEditText
    private lateinit var tvDurationHuman: TextView
    private lateinit var rgPriority: RadioGroup
    private lateinit var spCategory: Spinner
    private lateinit var spReminder: Spinner
    private lateinit var btnSave: MaterialButton
    private lateinit var btnDelete: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_task_edit)

        toolbar = findViewById(R.id.toolbar)
        tilTitle = findViewById(R.id.tilTitle)
        etTitle = findViewById(R.id.etTitle)
        etDescription = findViewById(R.id.etDescription)
        btnDate = findViewById(R.id.btnDate)
        btnTime = findViewById(R.id.btnTime)
        btnClearDate = findViewById(R.id.btnClearDate)
        tilDuration = findViewById(R.id.tilDuration)
        etDuration = findViewById(R.id.etDuration)
        tvDurationHuman = findViewById(R.id.tvDurationHuman)
        rgPriority = findViewById(R.id.rgPriority)
        spCategory = findViewById(R.id.spCategory)
        spReminder = findViewById(R.id.spReminder)
        btnSave = findViewById(R.id.btnSave)
        btnDelete = findViewById(R.id.btnDelete)

        toolbar.setNavigationOnClickListener { finish() }

        // Botones rápidos de duración: 15 min, 30 min, 45 min, 1 h, 1 h 30 min, 2 h
        val chips = findViewById<ChipGroup>(R.id.chipsDuration)
        for (minutes in QUICK_DURATIONS) {
            val chip = Chip(this).apply {
                text = Format.minutes(minutes)
                setOnClickListener { etDuration.setText(minutes.toString()) }
            }
            chips.addView(chip)
        }
        etDuration.doOnTextChanged { text, _, _, _ ->
            tvDurationHuman.text = text?.toString()?.toIntOrNull()?.let { "≈ ${Format.minutes(it)}" } ?: ""
        }

        btnDate.setOnClickListener { pickDate() }
        btnTime.setOnClickListener { pickTime() }
        btnClearDate.setOnClickListener {
            dueCal = null
            updateDateViews()
        }
        btnSave.setOnClickListener { save() }
        btnDelete.setOnClickListener { confirmDelete() }

        val id = intent.getStringExtra(EXTRA_ID)
        if (id == null) {
            toolbar.title = getString(R.string.new_task)
            etDuration.setText(task.durationMinutes.toString())
            updateDateViews()
        } else {
            toolbar.title = getString(R.string.edit_task)
            btnDelete.isVisible = true
            btnSave.isEnabled = false // hasta que cargue la tarea
            TaskRepository.get(
                id,
                onResult = { loaded ->
                    if (loaded == null) {
                        toast("La tarea ya no existe")
                        finish()
                    } else {
                        task = loaded
                        fillForm()
                        btnSave.isEnabled = true
                    }
                },
                onError = {
                    toast("No se pudo cargar la tarea")
                    finish()
                }
            )
        }
    }

    /** Pone los datos de la tarea en el formulario. */
    private fun fillForm() {
        etTitle.setText(task.title)
        etDescription.setText(task.description)
        etDuration.setText(task.durationMinutes.toString())

        dueCal = task.dueDate?.let { ts -> Calendar.getInstance().apply { time = ts.toDate() } }
        updateDateViews()

        rgPriority.check(
            when (task.priority) {
                Task.LOW -> R.id.rbLow
                Task.HIGH -> R.id.rbHigh
                else -> R.id.rbMedium
            }
        )

        val categories = resources.getStringArray(R.array.categories)
        spCategory.setSelection(categories.indexOf(task.category).coerceAtLeast(0))
        spReminder.setSelection(REMINDER_VALUES.indexOf(task.reminderMinutesBefore).coerceAtLeast(0))

        // Tiempo dedicado con el cronómetro vs. tiempo estimado
        val spent = task.currentSpentSeconds()
        if (spent > 0) {
            findViewById<LinearLayout>(R.id.lySpent).isVisible = true
            findViewById<TextView>(R.id.tvSpent).text = Format.clock(spent)
            val estimated = task.durationMinutes * 60L
            val percent = if (estimated > 0) spent * 100 / estimated else 0
            findViewById<TextView>(R.id.tvSpentInfo).text =
                "$percent% de ${Format.minutes(task.durationMinutes)} estimados" +
                        if (task.isRunning) " · cronómetro en marcha" else ""
        }
    }

    // ---------------------------------------------------------------- fecha y hora

    private fun pickDate() {
        val base = dueCal ?: Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                val hadTime = dueCal != null
                val cal = dueCal ?: Calendar.getInstance().apply {
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                cal.set(year, month, day)
                dueCal = cal
                updateDateViews()
                if (!hadTime) pickTime() // primera vez: pedimos también la hora
            },
            base.get(Calendar.YEAR),
            base.get(Calendar.MONTH),
            base.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun pickTime() {
        val base = dueCal ?: Calendar.getInstance()
        TimePickerDialog(
            this,
            { _, hour, minute ->
                val cal = dueCal ?: Calendar.getInstance()
                cal.set(Calendar.HOUR_OF_DAY, hour)
                cal.set(Calendar.MINUTE, minute)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                dueCal = cal
                updateDateViews()
            },
            base.get(Calendar.HOUR_OF_DAY),
            base.get(Calendar.MINUTE),
            true
        ).show()
    }

    private fun updateDateViews() {
        val date = dueCal?.time
        btnDate.text = date?.let { Format.shortDate(it) } ?: getString(R.string.pick_date)
        btnTime.text = date?.let { Format.time(it) } ?: getString(R.string.pick_time)
        btnClearDate.isVisible = date != null
    }

    // ---------------------------------------------------------------- guardar / borrar

    private fun save() {
        val title = etTitle.text.toString().trim()
        if (title.isEmpty()) {
            tilTitle.error = "Escribe un título"
            return
        }
        tilTitle.error = null

        val duration = etDuration.text.toString().toIntOrNull()
        if (duration == null || duration !in 1..1440) {
            tilDuration.error = "Entre 1 y 1440"
            return
        }
        tilDuration.error = null

        val reminder = REMINDER_VALUES[spReminder.selectedItemPosition]
        if (reminder >= 0 && dueCal == null) {
            toast("Para usar un recordatorio elige fecha y hora")
            return
        }

        task.title = title
        task.description = etDescription.text.toString().trim()
        task.dueDate = dueCal?.let { Timestamp(it.time) }
        task.durationMinutes = duration
        task.priority = when (rgPriority.checkedRadioButtonId) {
            R.id.rbLow -> Task.LOW
            R.id.rbHigh -> Task.HIGH
            else -> Task.MEDIUM
        }
        task.category = spCategory.selectedItem.toString()
        task.reminderMinutesBefore = reminder

        TaskRepository.save(task)  // si es nueva, aquí recibe su id
        val scheduled = ReminderWorker.schedule(this, task)
        if (reminder >= 0 && !task.completed && !scheduled) {
            toast("Guardada. El recordatorio no se programó porque esa hora ya pasó")
        }
        finish()
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Eliminar tarea")
            .setMessage("¿Eliminar «${task.title}»? No se puede deshacer.")
            .setPositiveButton(R.string.delete) { _, _ ->
                TaskRepository.delete(task.id)
                ReminderWorker.cancel(this, task.id)
                finish()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
