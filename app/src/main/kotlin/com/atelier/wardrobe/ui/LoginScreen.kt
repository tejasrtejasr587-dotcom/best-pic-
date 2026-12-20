package com.atelier.wardrobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atelier.wardrobe.R
import com.atelier.wardrobe.auth.ActiveSession
import com.atelier.wardrobe.data.UserProfileDao
import com.atelier.wardrobe.data.UserProfileEntity
import kotlinx.coroutines.flow.Flow

/**
 * Login screen: Sign In / Create Account, saved local profile pills, one-tap
 * "Explore Demo Closet", privacy pill. All local, nothing leaves the device.
 */
@Composable
fun LoginScreen(
    profiles: Flow<List<UserProfileEntity>>,
    activeSession: Flow<ActiveSession?>,
    onCreateAccount: (name: String, email: String, password: String, profileType: String) -> Unit,
    onSignIn: (email: String, password: String, onResult: (Boolean) -> Unit) -> Unit,
    onExploreDemo: () -> Unit,
    hasher: com.atelier.wardrobe.auth.PasswordHasher
) {
    val allProfiles by profiles.collectAsStateWithLifecycle(initialValue = emptyList())
    var mode by remember { mutableStateOf("signin") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(72.dp))
        Text("ATELIER", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
        Text(
            "Your wardrobe, styled. Everything stays on this device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Sign In", mode == "signin") { mode = "signin" }
            Pill("Create Account", mode == "create") { mode = "create" }
        }
        Spacer(Modifier.height(20.dp))
        Surface(shape = RoundedCornerShape(LargeRadius), color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column(Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (mode == "create") {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium) }
                PrimaryButton(if (mode == "create") "Create Account" else "Sign In", onClick = {
                    when {
                        email.isBlank() || !email.contains('@') -> error = "Enter a valid email."
                        password.length < 6 -> error = "Password needs at least 6 characters."
                        else -> {
                            error = null
                            if (mode == "create") onCreateAccount(name, email.trim(), password, "UNISEX")
                            else onSignIn(email.trim(), password) { ok ->
                                if (!ok) error = "Invalid email or password."
                            }
                        }
                    }
                })
            }
        }
        Spacer(Modifier.height(20.dp))
        if (allProfiles.isNotEmpty()) {
            Text("Saved profiles", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                allProfiles.take(3).forEach { p ->
                    Pill(p.name.ifBlank { p.email }, email == p.email) {
                        email = p.email
                        password = ""
                        error = null
                        mode = "signin"
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        PrimaryButton("Explore Demo Closet", onExploreDemo, color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(16.dp))
        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Text(
                stringResource(R.string.privacy_note),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
        Spacer(Modifier.height(32.dp))
    }
}
