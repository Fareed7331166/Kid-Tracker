package com.aura.kidtrack.feature.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aura.kidtrack.core.theme.AuraTheme
import com.aura.kidtrack.domain.model.RoleShell
import com.aura.kidtrack.domain.model.shell
import com.aura.kidtrack.domain.repository.AuthRepository
import com.aura.kidtrack.domain.repository.AuthState
import com.aura.kidtrack.feature.auth.LoginScreen
import com.aura.kidtrack.feature.driver.DriverHomeScreen
import com.aura.kidtrack.feature.parent.ParentHomeScreen
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Entry point for both phones. Each role lands in its own shell; data access is still enforced by rules. */
@Composable
fun AuraApp() {
    AuraTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val auth = koinInject<AuthRepository>()
            val state by auth.authState.collectAsState(AuthState.Loading)
            val scope = rememberCoroutineScope()
            val signOut: () -> Unit = { scope.launch { auth.signOut() } }

            when (val s = state) {
                AuthState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                AuthState.SignedOut -> LoginScreen(auth)
                is AuthState.SignedIn -> when (s.session.shell()) {
                    RoleShell.DRIVER -> DriverHomeScreen(s.session, signOut)
                    RoleShell.PARENT -> ParentHomeScreen(s.session, signOut)
                    RoleShell.SCHOOL_ADMIN, RoleShell.TRANSPORT_MANAGER, RoleShell.SCHOOL_STAFF, RoleShell.SUPER_ADMIN ->
                        MessageScreen(
                            "School accounts use the web portal",
                            "Sign in on a computer to manage students, buses, routes and live trips.",
                            signOut,
                        )
                    RoleShell.BLOCKED -> MessageScreen(
                        "Your account isn't set up yet",
                        "The school hasn't given this account a role. Once they do, tap Check again.",
                        signOut,
                        onRetry = { scope.launch { auth.refreshClaims() } },
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageScreen(title: String, body: String, onSignOut: () -> Unit, onRetry: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, style = MaterialTheme.typography.bodyLarge)
        onRetry?.let { Button(onClick = it) { Text("Check again") } }
        OutlinedButton(onClick = onSignOut) { Text("Sign out") }
    }
}
