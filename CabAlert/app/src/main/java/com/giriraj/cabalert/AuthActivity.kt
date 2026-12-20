package com.giriraj.cabalert

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException

class AuthActivity : AppCompatActivity() {
    private val auth by lazy { FirebaseAuth.getInstance() }
    private lateinit var content: LinearLayout
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (auth.currentUser?.isEmailVerified == true) {
            openApp()
            return
        }
        buildScreen()
        if (auth.currentUser != null) showVerificationState()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(28), dp(24), dp(24))
            setBackgroundColor(0xFFF3F6FB.toInt())
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        content.addView(TextView(this).apply {
            text = "CAB ALERT"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFF172235.toInt())
            gravity = Gravity.CENTER
        }, params(bottom = 6))
        content.addView(TextView(this).apply {
            text = "Your personal employee commute companion"
            textSize = 14f
            setTextColor(0xFF5F6B7A.toInt())
            gravity = Gravity.CENTER
        }, params(bottom = 28))

        emailInput = EditText(this).apply {
            hint = "Email address"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setSingleLine(true)
            contentDescription = "Email address"
        }
        content.addView(emailInput, params(bottom = 12))
        passwordInput = EditText(this).apply {
            hint = "Password (minimum 6 characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            contentDescription = "Password"
        }
        content.addView(passwordInput, params(bottom = 16))
        status = TextView(this).apply {
            textSize = 13f
            setTextColor(0xFF9B2C2C.toInt())
            visibility = View.GONE
        }
        content.addView(status, params(bottom = 12))

        addButton("Log in") { login() }
        addButton("Create account", secondary = true) { register() }
        addButton("Forgot password? Send reset email", secondary = true) { resetPassword() }
        addButton("I've verified my email — check again", secondary = true) { checkVerification() }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun login() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (!validate(email)) return
        setBusy(true)
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this) { task ->
            if (!task.isSuccessful) {
                setBusy(false)
                showMessage(friendlyError(task.exception))
                return@addOnCompleteListener
            }
            val user = auth.currentUser
            user?.reload()?.addOnCompleteListener(this) {
                setBusy(false)
                if (auth.currentUser?.isEmailVerified == true) openApp()
                else showVerificationState()
            } ?: run {
                setBusy(false)
                showVerificationState()
            }
        }
    }

    private fun register() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (!validate(email)) return
        if (password.length < 6) {
            passwordInput.error = "Use at least 6 characters"
            return
        }
        setBusy(true)
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener(this) { task ->
            if (!task.isSuccessful) {
                setBusy(false)
                showMessage(friendlyError(task.exception))
                return@addOnCompleteListener
            }
            auth.currentUser?.sendEmailVerification()?.addOnCompleteListener(this) { mailTask ->
                setBusy(false)
                val message = if (mailTask.isSuccessful) {
                    "Verification email sent to $email. Open it, verify your address, then tap the check button here."
                } else {
                    "Account created, but the verification email could not be sent. Check your connection and tap resend."
                }
                showVerificationState(message)
            } ?: run {
                setBusy(false)
                showMessage("Account created. Please log in and verify your email.")
            }
        }
    }

    private fun resetPassword() {
        val email = emailInput.text.toString().trim()
        if (email.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.error = "Enter your registered email first"
            return
        }
        setBusy(true)
        auth.sendPasswordResetEmail(email).addOnCompleteListener(this) { task ->
            setBusy(false)
            showMessage(if (task.isSuccessful) {
                "If an account exists for this address, a password reset email has been sent."
            } else friendlyError(task.exception))
        }
    }

    private fun checkVerification() {
        val user = auth.currentUser
        if (user == null) {
            showMessage("Log in with your email and password first, then check verification.")
            return
        }
        setBusy(true)
        user.reload().addOnCompleteListener(this) { task ->
            setBusy(false)
            if (!task.isSuccessful) showMessage(friendlyError(task.exception))
            else if (auth.currentUser?.isEmailVerified == true) openApp()
            else showVerificationState("Your email is not verified yet. Check your inbox or spam folder.")
        }
    }

    private fun showVerificationState(message: String? = null) {
        emailInput.setText(auth.currentUser?.email.orEmpty())
        passwordInput.setText("")
        showMessage(message ?: "Verify your email using the link sent to your inbox. Then tap the check button.")
        if ((0 until content.childCount).none {
                (content.getChildAt(it) as? Button)?.text == "Resend verification email"
            }) {
            addButton("Resend verification email", secondary = true) {
                val user = auth.currentUser
                if (user == null) {
                    showMessage("Log in first to resend the verification email.")
                } else {
                    setBusy(true)
                    user.sendEmailVerification().addOnCompleteListener(this) { task ->
                        setBusy(false)
                        showMessage(if (task.isSuccessful) "Verification email sent again." else friendlyError(task.exception))
                    }
                }
            }
        }
    }

    private fun validate(email: String): Boolean {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.error = "Enter a valid email address"
            return false
        }
        if (passwordInput.text.isNullOrEmpty()) {
            passwordInput.error = "Enter your password"
            return false
        }
        return true
    }

    private fun setBusy(busy: Boolean) {
        for (index in 0 until content.childCount) content.getChildAt(index).isEnabled = !busy
    }

    private fun showMessage(message: String) {
        status.text = message
        status.visibility = View.VISIBLE
    }

    private fun friendlyError(error: Exception?): String {
        val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
        return when (code) {
            "ERROR_INVALID_EMAIL" -> "That email address is not valid."
            "ERROR_USER_NOT_FOUND", "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Email or password is incorrect."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already exists for this email. Try logging in."
            "ERROR_WEAK_PASSWORD" -> "Choose a stronger password with at least 6 characters."
            "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait and try again."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Network problem. Check your internet connection."
            else -> error?.localizedMessage ?: "Something went wrong. Please try again."
        }
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }

    private fun addButton(label: String, secondary: Boolean = false, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(if (secondary) 0xFF2852D6.toInt() else 0xFFFFFFFF.toInt())
            setBackgroundColor(if (secondary) 0xFFEAF0FF.toInt() else 0xFF2852D6.toInt())
            minHeight = dp(48)
            setOnClickListener { action() }
        }
        content.addView(button, params(bottom = 10))
    }

    private fun params(bottom: Int = 0) =
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(bottom) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
