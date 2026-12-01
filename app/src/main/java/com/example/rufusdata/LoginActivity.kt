package com.example.rufusdata

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.lifecycle.lifecycleScope
import com.example.rufusdata.auth.AuthConfig
import com.example.rufusdata.auth.AuthManager
import com.example.rufusdata.auth.GraphQLAuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginActivity : ComponentActivity() {

    private val green = Color.rgb(145, 179, 66)
    private val bgColor = Color.rgb(244, 244, 244)
    private val textColor = Color.rgb(35, 35, 35)
    private val secondaryColor = Color.rgb(105, 105, 105)

    private val authRepository by lazy {
        GraphQLAuthRepository(AuthConfig.GRAPHQL_URL)
    }

    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var statusText: TextView
    private lateinit var loginButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createScreen()
        tryAutoLogin()
    }

    private fun createScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(32))
            setBackgroundColor(bgColor)
        }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bgColor)
            addView(root)
        }

        val title = TextView(this).apply {
            text = "RufusData"
            textSize = 30f
            setTextColor(green)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(6), 0, dp(6))
        }

        val subtitle = TextView(this).apply {
            text = "Entre com sua conta para continuar"
            textSize = 16f
            setTextColor(textColor)
            setPadding(0, dp(6), 0, dp(6))
        }

        root.addView(title)
        root.addView(subtitle)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(20))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(20).toFloat()
            }
            elevation = dp(3).toFloat()
        }

        val emailLabel = TextView(this).apply {
            text = "E-mail"
            textSize = 15f
            setTextColor(textColor)
            setTypeface(null, Typeface.BOLD)
        }

        emailInput = EditText(this).apply {
            hint = "seu@email.com"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setTextColor(textColor)
            setHintTextColor(secondaryColor)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(1), green)
                cornerRadius = dp(12).toFloat()
            }
        }

        val passwordLabel = TextView(this).apply {
            text = "Senha"
            textSize = 15f
            setTextColor(textColor)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(12), 0, 0)
        }

        passwordInput = EditText(this).apply {
            hint = "Sua senha"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(textColor)
            setHintTextColor(secondaryColor)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(1), green)
                cornerRadius = dp(12).toFloat()
            }
        }

        statusText = TextView(this).apply {
            text = "Informe seu e-mail e senha."
            textSize = 14f
            setTextColor(secondaryColor)
            setPadding(0, dp(16), 0, dp(6))
        }

        loginButton = Button(this).apply {
            text = "Entrar"
            textSize = 15f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(green)
                cornerRadius = dp(28).toFloat()
            }
            setOnClickListener {
                doLogin()
            }
        }

        card.addView(emailLabel)
        card.addView(emailInput)
        card.addView(passwordLabel)
        card.addView(passwordInput)
        card.addView(statusText)
        card.addView(
            loginButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(52)
            ).apply {
                topMargin = dp(10)
            }
        )

        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(22)
            }
        )

        setContentView(scroll)

        ViewCompat.requestApplyInsets(root)
    }

    private fun tryAutoLogin() {
        val token = AuthManager.getToken(this) ?: return

        statusText.text = "Verificando sessão salva..."

        lifecycleScope.launch {
            try {
                val user = withContext(Dispatchers.IO) {
                    authRepository.me(token)
                }

                AuthManager.saveSession(
                    this@LoginActivity,
                    token = token,
                    name = user.name,
                    email = user.email
                )

                openMain()

            } catch (_: Exception) {
                AuthManager.clear(this@LoginActivity)
                statusText.text = "Sessão expirada. Faça login novamente."
            }
        }
    }

    private fun doLogin() {
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString()

        if (email.isBlank() || password.isBlank()) {
            statusText.text = "Preencha e-mail e senha."
            return
        }

        loginButton.isEnabled = false
        statusText.text = "Entrando..."

        lifecycleScope.launch {
            try {
                statusText.text = "Autenticando..."

                val token = withContext(Dispatchers.IO) {
                    authRepository.login(email, password)
                }

                statusText.text = "Login realizado. Validando usuário..."

                val user = withContext(Dispatchers.IO) {
                    authRepository.me(token)
                }

                statusText.text = "Autenticação concluída!"

                AuthManager.saveSession(
                    this@LoginActivity,
                    token = token,
                    name = user.name,
                    email = user.email
                )

                openMain()

            } catch (e: Exception) {
                statusText.text = e.message ?: "Falha no login."
                loginButton.isEnabled = true
            }
        }
    }

    private fun openMain() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
        finish()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}