package com.example.mistareas

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch

/**
 * PANTALLA 1 — Inicio de sesión.
 *  - Correo y contraseña, con registro en el mismo botón (cap. 15)
 *  - Recuperar contraseña (cap. 15)
 *  - Google (cap. 16, con Credential Manager, que reemplaza a GoogleSignIn)
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPassword: TextInputEditText
    private lateinit var lyTerms: LinearLayout
    private lateinit var cbTerms: CheckBox
    private lateinit var btnLogin: MaterialButton
    private lateinit var btnGoogle: MaterialButton
    private lateinit var progress: ProgressBar

    private val credentialManager by lazy { CredentialManager.create(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        etEmail = findViewById(R.id.etEmail)
        etPassword = findViewById(R.id.etPassword)
        lyTerms = findViewById(R.id.lyTerms)
        cbTerms = findViewById(R.id.cbTerms)
        btnLogin = findViewById(R.id.btnLogin)
        btnGoogle = findViewById(R.id.btnGoogle)
        progress = findViewById(R.id.progress)

        // El botón solo se activa si el correo es válido y la contraseña tiene 6+ caracteres
        etEmail.doOnTextChanged { _, _, _, _ -> updateLoginButton() }
        etPassword.doOnTextChanged { _, _, _, _ -> updateLoginButton() }

        btnLogin.setOnClickListener { login() }
        btnGoogle.setOnClickListener { signInWithGoogle() }
        findViewById<TextView>(R.id.tvForgot).setOnClickListener { resetPassword() }
        findViewById<TextView>(R.id.tvTerms).setOnClickListener { showTerms() }
    }

    /** Sesión persistente: si ya hay un usuario conectado, va directo a la lista. */
    override fun onStart() {
        super.onStart()
        if (auth.currentUser != null) goHome()
    }

    // ---------------------------------------------------------------- correo

    private fun email() = etEmail.text.toString().trim()
    private fun password() = etPassword.text.toString()

    private fun isValidEmail(email: String) = Patterns.EMAIL_ADDRESS.matcher(email).matches()

    private fun updateLoginButton() {
        btnLogin.isEnabled = isValidEmail(email()) && password().length >= 6 && !progress.isVisible
    }

    /**
     * Mismo flujo que el cap. 15:
     *  1. Intenta iniciar sesión.
     *  2. Si falla, muestra los términos (puede ser un usuario nuevo).
     *  3. Si los acepta y vuelve a pulsar, se crea la cuenta.
     */
    private fun login() {
        setLoading(true)
        auth.signInWithEmailAndPassword(email(), password())
            .addOnCompleteListener(this) { task ->
                setLoading(false)
                if (task.isSuccessful) {
                    saveUserProfile("email")
                    goHome()
                } else if (!lyTerms.isVisible) {
                    lyTerms.visibility = View.VISIBLE
                    btnLogin.text = getString(R.string.login_or_register)
                    toast("¿Eres nuevo? Acepta los términos y pulsa de nuevo para crear tu cuenta. Si ya tienes cuenta, revisa la contraseña.")
                } else if (cbTerms.isChecked) {
                    register()
                } else {
                    toast("Acepta los términos para crear tu cuenta")
                }
            }
    }

    private fun register() {
        setLoading(true)
        auth.createUserWithEmailAndPassword(email(), password())
            .addOnCompleteListener(this) { task ->
                setLoading(false)
                if (task.isSuccessful) {
                    saveUserProfile("email", isNew = true)
                    toast("¡Cuenta creada!")
                    goHome()
                } else {
                    toast(
                        when (task.exception) {
                            is FirebaseAuthUserCollisionException ->
                                "Ese correo ya tiene cuenta: la contraseña es incorrecta"
                            is FirebaseAuthWeakPasswordException ->
                                "La contraseña debe tener al menos 6 caracteres"
                            else -> "No se pudo crear la cuenta: ${task.exception?.localizedMessage}"
                        }
                    )
                }
            }
    }

    /** Recuperar contraseña usando el correo que ya está escrito (mejora de UX del cap. 15). */
    private fun resetPassword() {
        val email = email()
        if (!isValidEmail(email)) {
            etEmail.error = "Escribe aquí tu correo y vuelve a pulsar"
            etEmail.requestFocus()
            return
        }
        auth.sendPasswordResetEmail(email)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    toast("Te enviamos un correo a $email para cambiar tu contraseña (revisa también spam)")
                } else {
                    toast("No se pudo enviar el correo: ${task.exception?.localizedMessage}")
                }
            }
    }

    // ---------------------------------------------------------------- Google

    private fun signInWithGoogle() {
        // default_web_client_id se genera solo al añadir google-services.json
        val googleOption = GetSignInWithGoogleOption
            .Builder(getString(R.string.default_web_client_id))
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()

        setLoading(true)
        lifecycleScope.launch {
            try {
                val result = credentialManager.getCredential(this@LoginActivity, request)
                val credential = result.credential

                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                    firebaseAuthWithGoogle(googleId.idToken)
                } else {
                    setLoading(false)
                    toast("Tipo de credencial no reconocido")
                }
            } catch (e: GetCredentialCancellationException) {
                setLoading(false) // el usuario cerró la ventana: no hacemos nada
            } catch (e: NoCredentialException) {
                setLoading(false)
                toast("No hay cuentas de Google en este dispositivo. Agrega una en Ajustes.")
            } catch (e: GetCredentialException) {
                setLoading(false)
                toast("Error con Google: ${e.localizedMessage}")
            } catch (e: Exception) {
                setLoading(false)
                toast("No se pudo leer la cuenta de Google: ${e.localizedMessage}")
            }
        }
    }

    /** Cambia el token de Google por una sesión de Firebase. */
    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                setLoading(false)
                if (task.isSuccessful) {
                    val isNew = task.result?.additionalUserInfo?.isNewUser == true
                    saveUserProfile("google", isNew)
                    goHome()
                } else {
                    toast("Error al conectar con Google: ${task.exception?.localizedMessage}")
                }
            }
    }

    // ---------------------------------------------------------------- comunes

    /** Guarda o actualiza users/{uid} en Firestore. */
    private fun saveUserProfile(provider: String, isNew: Boolean = false) {
        val user = auth.currentUser ?: return
        val data = hashMapOf<String, Any?>(
            "email" to user.email,
            "name" to user.displayName,
            "provider" to provider,
            "lastLogin" to Timestamp.now()
        )
        if (isNew) data["dateRegister"] = Timestamp.now()

        FirebaseFirestore.getInstance()
            .collection("users").document(user.uid)
            .set(data, SetOptions.merge())
    }

    private fun goHome() {
        startActivity(Intent(this, MainActivity::class.java))
        finish() // así el botón "Atrás" no vuelve al login
    }

    private fun showTerms() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.terms_title)
            .setMessage(R.string.terms_text)
            .setPositiveButton("Acepto") { _, _ -> cbTerms.isChecked = true }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setLoading(loading: Boolean) {
        progress.isVisible = loading
        btnGoogle.isEnabled = !loading
        updateLoginButton()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
