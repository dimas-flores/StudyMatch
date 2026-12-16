package com.example.mistareas

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.setPadding
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

data class StudySession(
    val id: String,
    val topic: String,
    val course: String,
    val schedule: String,
    val place: String,
    val host: String,
    val creatorId: String
)

class MainActivity : AppCompatActivity() {
    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private lateinit var sessionList: LinearLayout
    private lateinit var emptyState: View
    private lateinit var emptyText: TextView
    private lateinit var emptyAction: View
    private lateinit var searchInput: EditText
    private lateinit var profileSummary: TextView
    private var sessions: List<StudySession> = emptyList()
    private var listener: ListenerRegistration? = null
    private var profileName = "Estudiante"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sessionList = findViewById(R.id.sessionList)
        emptyState = findViewById(R.id.emptyState)
        emptyText = findViewById(R.id.emptyText)
        emptyAction = findViewById(R.id.emptyAction)
        emptyAction.setOnClickListener { showCreateSessionDialog() }
        searchInput = findViewById(R.id.searchInput)
        profileSummary = findViewById(R.id.profileSummary)

        findViewById<MaterialButton>(R.id.profileButton).setOnClickListener { showProfileDialog() }
        findViewById<ExtendedFloatingActionButton>(R.id.addSessionButton).setOnClickListener {
            showCreateSessionDialog()
        }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = renderSessions()
            override fun afterTextChanged(s: Editable?) = Unit
        })
        loadProfile()
        listenForSessions()
        Toast.makeText(this, "Hola ${LoginActivity.useremail}", Toast.LENGTH_SHORT).show()
    }

    fun callSignOut(view: View) {
        signOut()
    }

    private fun signOut() {
        LoginActivity.useremail = ""
        FirebaseAuth.getInstance().signOut()
        startActivity(android.content.Intent(this, LoginActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        listener?.remove()
        super.onDestroy()
    }

    private fun loadProfile() {
        val user = auth.currentUser ?: return
        profileName = user.displayName?.takeIf { it.isNotBlank() } ?: user.email?.substringBefore('@') ?: "Estudiante"
        db.collection("users").document(user.uid).get().addOnSuccessListener { doc ->
            profileName = doc.getString("studyName")?.takeIf { it.isNotBlank() }
                ?: doc.getString("name")?.takeIf { it.isNotBlank() } ?: profileName
            val campus = doc.getString("campus").orEmpty()
            profileSummary.text = if (campus.isBlank()) "Completa tu perfil para conectar con estudiantes" else "Campus · $campus"
            renderSessions()
        }
    }

    private fun listenForSessions() {
        listener = db.collection("sessions")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "No se cargaron las sesiones: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
                    return@addSnapshotListener
                }
                sessions = snapshot?.documents.orEmpty().map { doc ->
                    StudySession(
                        id = doc.id,
                        topic = doc.getString("topic").orEmpty(),
                        course = doc.getString("course").orEmpty(),
                        schedule = doc.getString("schedule").orEmpty(),
                        place = doc.getString("place").orEmpty(),
                        host = doc.getString("host").orEmpty(),
                        creatorId = doc.getString("creatorId").orEmpty()
                    )
                }
                renderSessions()
            }
    }

    private fun renderSessions() {
        if (!::sessionList.isInitialized) return
        sessionList.removeAllViews()
        val query = searchInput.text?.toString()?.trim()?.lowercase().orEmpty()
        val filtered = sessions.filter {
            query.isBlank() || listOf(it.topic, it.course, it.place, it.host).any { text -> text.lowercase().contains(query) }
        }
        emptyState.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        // Una búsqueda sin resultados no es lo mismo que no tener sesiones
        emptyText.setText(if (query.isBlank()) R.string.empty_sessions else R.string.empty_search)
        emptyAction.visibility = if (query.isBlank()) View.VISIBLE else View.GONE
        filtered.forEach { sessionList.addView(sessionCard(it)) }
    }

    private fun sessionCard(session: StudySession): View {
        val card = MaterialCardView(this).apply {
            radius = dp(22).toFloat()
            cardElevation = dp(1).toFloat()
            strokeWidth = dp(1)
            strokeColor = getColor(R.color.match_line)
            setCardBackgroundColor(getColor(R.color.match_surface))
            useCompatPadding = true
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18))
        }
        val color = courseColor(session.course)
        val course = label(session.course.uppercase(), 12, R.color.white, true).apply {
            background = rounded(color, dp(12).toFloat())
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        content.addView(course, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(5) })
        content.addView(label(session.topic, 20, R.color.match_ink, true, top = 5))
        content.addView(label("◷  ${session.schedule.ifBlank { "Horario por coordinar" }}", 14, R.color.match_muted, false, top = 12))
        content.addView(label("⌖  ${session.place.ifBlank { "Lugar por coordinar" }}", 14, R.color.match_muted, false, top = 5))

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(15), 0, 0)
        }
        val hostName = session.host.ifBlank { "estudiante" }
        val initial = label(hostName.trim().take(1).uppercase(), 16, R.color.white, true).apply {
            gravity = Gravity.CENTER
            background = rounded(color, dp(18).toFloat())
        }
        footer.addView(initial, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(10) })
        val host = label("Con $hostName", 13, R.color.match_muted, false).apply { gravity = Gravity.CENTER_VERTICAL }
        footer.addView(host, LinearLayout.LayoutParams(0, dp(44), 1f))
        val join = MaterialButton(this).apply {
            text = if (session.creatorId == auth.currentUser?.uid) "Tu sesión" else "Me interesa"
            isEnabled = session.creatorId != auth.currentUser?.uid
            cornerRadius = dp(18)
            // Gris cuando es tu propia sesión, para que se note que está desactivado
            setBackgroundColor(getColor(if (isEnabled) R.color.match_green else R.color.match_muted))
            setTextColor(getColor(R.color.white))
            setOnClickListener { joinSession(session) }
        }
        footer.addView(join)
        content.addView(footer)
        card.addView(content)
        return card.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) } }
    }

    /** El mismo curso siempre recibe el mismo color, sin importar mayúsculas ni espacios. */
    private fun courseColor(course: String): Int {
        val colors = intArrayOf(
            R.color.course_green, R.color.course_blue, R.color.course_purple,
            R.color.course_terracotta, R.color.course_teal, R.color.course_rose
        )
        return getColor(colors[Math.floorMod(course.trim().lowercase().hashCode(), colors.size)])
    }

    private fun rounded(color: Int, radius: Float) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
    }

    private fun joinSession(session: StudySession) {
        val user = auth.currentUser ?: return
        val participant = db.collection("sessions").document(session.id)
            .collection("participants").document(user.uid)
        participant.get().addOnSuccessListener { doc ->
            if (doc.exists()) {
                Toast.makeText(this, "Ya estás en esta sesión", Toast.LENGTH_SHORT).show()
            } else {
                participant.set(mapOf("userId" to user.uid, "name" to profileName, "joinedAt" to Timestamp.now()))
                    .addOnSuccessListener { Toast.makeText(this, "¡Te uniste a ${session.course}!", Toast.LENGTH_SHORT).show() }
                    .addOnFailureListener { e -> Toast.makeText(this, e.localizedMessage ?: "No se pudo unir", Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun showProfileDialog() {
        val user = auth.currentUser ?: return
        val layout = formLayout()
        val name = field("Nombre para mostrar", profileName)
        val campus = field("Universidad o campus", "")
        val courses = field("Cursos que llevas", "")
        val availability = field("Horarios disponibles", "")
        layout.addView(name.first); layout.addView(campus.first); layout.addView(courses.first); layout.addView(availability.first)
        db.collection("users").document(user.uid).get().addOnSuccessListener { doc ->
            campus.second.setText(doc.getString("campus").orEmpty())
            courses.second.setText(doc.getString("courses").orEmpty())
            availability.second.setText(doc.getString("availability").orEmpty())
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Tu perfil de estudio")
            .setView(ScrollView(this).apply { addView(layout) })
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar") { _, _ ->
                val updatedName = name.second.text.toString().trim().ifBlank { "Estudiante" }
                val data = mapOf(
                    "studyName" to updatedName,
                    "campus" to campus.second.text.toString().trim(),
                    "courses" to courses.second.text.toString().trim(),
                    "availability" to availability.second.text.toString().trim(),
                    "email" to user.email,
                    "updatedAt" to Timestamp.now()
                )
                db.collection("users").document(user.uid).set(data, com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        profileName = updatedName
                        profileSummary.text = if (data["campus"].toString().isBlank()) "Completa tu perfil para conectar con estudiantes" else "Campus · ${data["campus"]}"
                        Toast.makeText(this, "Perfil guardado", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e -> Toast.makeText(this, e.localizedMessage ?: "No se pudo guardar", Toast.LENGTH_LONG).show() }
            }.show()
    }

    private fun showCreateSessionDialog() {
        val layout = formLayout()
        val topic = field("¿Qué van a estudiar?", "Repaso para el examen")
        val course = field("Curso", "Matemática")
        val schedule = field("Día y hora", "Jueves · 4:00 p. m.")
        val place = field("Campus o lugar", "Biblioteca central")
        layout.addView(topic.first); layout.addView(course.first); layout.addView(schedule.first); layout.addView(place.first)
        MaterialAlertDialogBuilder(this)
            .setTitle("Publicar sesión")
            .setView(ScrollView(this).apply { addView(layout) })
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Publicar") { _, _ ->
                val user = auth.currentUser ?: return@setPositiveButton
                val courseValue = course.second.text.toString().trim()
                val topicValue = topic.second.text.toString().trim()
                if (courseValue.isBlank() || topicValue.isBlank()) {
                    Toast.makeText(this, "Escribe el curso y el tema", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val data = hashMapOf<String, Any>(
                    "topic" to topicValue,
                    "course" to courseValue,
                    "schedule" to schedule.second.text.toString().trim(),
                    "place" to place.second.text.toString().trim(),
                    "host" to profileName,
                    "creatorId" to user.uid,
                    "createdAt" to Timestamp.now()
                )
                db.collection("sessions").add(data)
                    .addOnSuccessListener { Toast.makeText(this, "Sesión publicada", Toast.LENGTH_SHORT).show() }
                    .addOnFailureListener { e -> Toast.makeText(this, e.localizedMessage ?: "No se pudo publicar", Toast.LENGTH_LONG).show() }
            }.show()
    }

    private fun formLayout() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(10), dp(20), dp(8))
    }

    private fun field(hint: String, value: String): Pair<TextInputLayout, TextInputEditText> {
        val input = TextInputEditText(this).apply {
            setText(value)
            textSize = 16f
            setSingleLine(true)
        }
        val wrapper = TextInputLayout(this).apply {
            this.hint = hint
            addView(input)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
        }
        return wrapper to input
    }

    private fun label(text: String, size: Int, color: Int, bold: Boolean, top: Int = 0) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(getColor(color))
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        if (top > 0) setPadding(0, dp(top), 0, 0)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
