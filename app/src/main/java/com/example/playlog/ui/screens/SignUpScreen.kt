package com.example.playlog.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.playlog.data.AppContainer
import com.example.playlog.ui.components.PlayLogTopBar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val usernameRegex = Regex("^[A-Za-z0-9_]{3,20}$")

/**
 * Checks the sign-up form before sending it.
 *
 * @param username username typed
 * @param password password typed
 * @return the first problem found, or null if the form is fine
 */
private fun validate(username: String, password: String): String? = when {
    !usernameRegex.matches(username) -> "Username: 3 to 20 letters, digits or _"
    password.length < 6 -> "Password: at least 6 characters"
    else -> null
}

/**
 * Create an account with a username and a password. The username is also what you log in with.
 *
 * @param onSignedUp called once the account exists
 * @param onBack called when the back arrow is tapped
 */
@Composable
fun SignUpScreen(onSignedUp: () -> Unit, onBack: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(topBar = { PlayLogTopBar("Create account", onBack = onBack) }) { padding ->
        Column(
            Modifier.padding(padding).padding(24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text("Username") },
                supportingText = { Text("3 to 20 letters, digits or _") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                supportingText = { Text("At least 6 characters") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    error = validate(username.trim(), password)
                    if (error == null) {
                        scope.launch {
                            busy = true
                            try {
                                AppContainer.auth.signUp(username.trim(), password)
                                onSignedUp()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message ?: "Sign up failed"
                            }
                            busy = false
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("Sign up")
            }
        }
    }
}
