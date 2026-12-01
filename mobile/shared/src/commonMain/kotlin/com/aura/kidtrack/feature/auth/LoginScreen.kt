package com.aura.kidtrack.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aura.kidtrack.domain.model.AuthError
import com.aura.kidtrack.domain.repository.AuthRepository
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(auth: AuthRepository) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Aura Kid Track", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text("Know. Track. Feel Safe.", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password, onValueChange = { password = it }, label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
            )
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    busy = true; message = null
                    scope.launch {
                        auth.signIn(email, password).onFailure { message = it.toMessage() }
                        busy = false
                    }
                },
                enabled = !busy && email.isNotBlank() && password.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { if (busy) CircularProgressIndicator(Modifier.padding(2.dp)) else Text("Sign in") }
            TextButton(
                onClick = {
                    scope.launch {
                        message = auth.sendPasswordReset(email).fold(
                            { "If an account exists for $email, a reset link is on its way." }, { it.toMessage() },
                        )
                    }
                },
                enabled = email.isNotBlank(),
            ) { Text("Forgot password") }
            Text(
                "Accounts are created by your school. Ask your school office if you don't have one.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun Throwable.toMessage(): String = when (this) {
    AuthError.InvalidCredentials -> "Email or password is incorrect."
    AuthError.UserDisabled -> "This account is disabled. Contact your school."
    AuthError.Network -> "No internet connection. Try again."
    AuthError.TooManyAttempts -> "Too many attempts. Wait a few minutes and try again."
    AuthError.NotConfigured -> "The app isn't connected to Firebase yet (missing config file)."
    else -> "Sign-in failed: ${message ?: "unknown error"}"
}
