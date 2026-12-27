package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.data.CadenceAiService
import com.example.data.CadenceRepository
import com.example.data.ThemeMode
import com.example.data.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CadenceAppShell
import com.example.ui.theme.CadenceTheme
import com.example.ui.viewmodel.CadenceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CadenceRoot()
        }
    }
}

@Composable
private fun CadenceRoot() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        CadenceTheme(themeMode = ThemeMode.OBSIDIAN) {
            AuthScreen(
                onAuthSuccess = { /* AuthStateListener transitions automatically */ }
            )
        }
    } else {
        val uid = user.uid
        val displayName = user.displayName.orEmpty().ifBlank {
            user.email?.substringBefore("@").orEmpty().ifBlank { "Cadence User" }
        }
        key(uid) {
            val viewModel: CadenceViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        CadenceViewModel(
                            repository = CadenceRepository(db, auth),
                            aiService = CadenceAiService(),
                            currentUserId = uid,
                            initialDisplayName = displayName
                        )
                    }
                }
            )
            val profileState by viewModel.profileState.collectAsStateWithLifecycle()
            val themeMode = ThemeMode.fromWire((profileState as? UiState.Success)?.data?.themePref)

            CadenceTheme(themeMode = themeMode) {
                CadenceAppShell(
                    viewModel = viewModel,
                    initialDisplayName = displayName,
                    themeMode = themeMode,
                    onSignOutComplete = { /* AuthStateListener returns to AuthScreen */ }
                )
            }
        }
    }
}
