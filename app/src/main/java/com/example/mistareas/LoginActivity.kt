package com.example.mistareas

import android.content.Intent
import android.os.Bundle
import android.text.TextUtils
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doOnTextChanged
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.properties.Delegates

/**
 * PANTALLA 1 — Inicio de sesión, como en los capítulos 15 y 16.
 *  - Correo y contraseña, con registro en el mismo botón (cap. 15)
 *  - Recuperar contraseña (cap. 15)
 *  - Google con GoogleSignIn y onActivityResult (cap. 16)
 */
@Suppress("DEPRECATION") // el manual usa GoogleSignIn, startActivityForResult y onBackPressed
class LoginActivity : AppCompatActivity() {

    companion object {
        lateinit var useremail: String
        lateinit var providerSession: String
    }

    private var email by Delegates.notNull<String>()
    private var password by Delegates.notNull<String>()
    private lateinit var etEmail: EditText
    private lateinit var etPassword: EditText
    private lateinit var lyTerms: LinearLayout
    private lateinit var mAuth: FirebaseAuth

    private val RESULT_CODE_GOOGLE_SIGN_IN = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        lyTerms = findViewById(R.id.lyTerms)
        lyTerms.visibility = View.INVISIBLE

        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        mAuth = FirebaseAuth.getInstance()

        manageButtonLogin()
        etEmail.doOnTextChanged { _, _, _, _ -> manageButtonLogin() }
        etPassword.doOnTextChanged { _, _, _, _ -> manageButtonLogin() }
    }

    /** Sesión persistente. */
    override fun onStart() {
        super.onStart()
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            goHome(currentUser.email.toString(), currentUser.providerId)
        }
    }

    /** "Atrás" en el login lleva a la pantalla de inicio del teléfono. */
    @Deprecated("Como en el cap. 15")
    override fun onBackPressed() {
        val startMain = Intent(Intent.ACTION_MAIN)
        startMain.addCategory(Intent.CATEGORY_HOME)
        startMain.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        startActivity(startMain)
    }

    // ---------------------------------------------------------------- correo

    fun login(view: View) {
        loginUser()
    }

    private fun loginUser() {
        email = etEmail.text.toString().trim()
        password = etPassword.text.toString()

        mAuth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    goHome(email, "email")
                } else {
                    if (lyTerms.visibility == View.INVISIBLE) {
                        lyTerms.visibility = View.VISIBLE
                    } else {
                        val cbAcept = findViewById<CheckBox>(R.id.cbTerms)
                        if (cbAcept.isChecked) {
                            register()
                        }
                    }
                }
            }
    }

    private fun register() {
        email = etEmail.text.toString().trim()
        password = etPassword.text.toString()

        FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val dateRegister = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
                    // Firebase devuelve el correo en minúsculas; las reglas comparan con ese valor
                    val userId = task.result.user?.email ?: email
                    val dbRegister = FirebaseFirestore.getInstance()
                    dbRegister.collection("users").document(userId).set(
                        hashMapOf(
                            "user" to userId,
                            "dateRegister" to dateRegister
                        )
                    )
                    goHome(userId, "email")
                } else {
                    Toast.makeText(this, "Error, algo ha ido mal :(", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun goHome(email: String, provider: String) {
        useremail = email
        providerSession = provider
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    // ---------------------------------------------------------------- recuperar contraseña

    fun forgotPassword(view: View) {
        resetPassword()
    }

    private fun resetPassword() {
        val email = etEmail.text.toString().trim()
        if (!TextUtils.isEmpty(email)) {
            mAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(this, "Email enviado a $email", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "No se encontró el usuario con este correo", Toast.LENGTH_SHORT).show()
                    }
                }
        } else {
            Toast.makeText(this, "Indica un email", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------------------------------------------------------- validación y términos

    private fun manageButtonLogin() {
        val btnLogin = findViewById<View>(R.id.btnLogin)
        email = etEmail.text.toString().trim()
        password = etPassword.text.toString()
        btnLogin.isEnabled = !TextUtils.isEmpty(password) && ValidateEmail.isEmail(email)
    }

    fun goTerms(view: View) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.terms_title)
            .setMessage(R.string.terms_text)
            .setPositiveButton("Acepto") { _, _ -> findViewById<TextView>(R.id.cbTerms).let { (it as CheckBox).isChecked = true } }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---------------------------------------------------------------- Google

    fun callSignInGoogle(view: View) {
        signInGoogle()
    }

    private fun signInGoogle() {
        // default_web_client_id se genera solo al añadir google-services.json
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        val googleSignInClient = GoogleSignIn.getClient(this, gso)
        googleSignInClient.signOut() // Cierra la sesión previa para forzar la selección de cuenta
        startActivityForResult(googleSignInClient.signInIntent, RESULT_CODE_GOOGLE_SIGN_IN)
    }

    @Deprecated("Como en el cap. 16")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == RESULT_CODE_GOOGLE_SIGN_IN) {
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                val account = task.getResult(ApiException::class.java)!!
                email = account.email!!
                val credential = GoogleAuthProvider.getCredential(account.idToken, null)
                mAuth.signInWithCredential(credential).addOnCompleteListener { result ->
                    if (result.isSuccessful) {
                        goHome(email, "Google")
                    } else {
                        showError("Google")
                    }
                }
            } catch (e: ApiException) {
                showError("Google")
            }
        }
    }

    private fun showError(provider: String) {
        Toast.makeText(this, "Error en la conexión con $provider", Toast.LENGTH_SHORT).show()
    }
}
