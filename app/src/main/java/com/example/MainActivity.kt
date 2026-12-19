package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppLang
import com.example.core.LanguagePreferences
import com.example.core.NetworkMonitor
import com.example.core.configureAppCheck
import com.example.data.AiRepository
import com.example.data.LabRepository
import com.example.data.PubChemRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainShell
import com.example.ui.theme.ChemLabTheme
import com.example.ui.viewmodel.WorkstationViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge full-bleed dark workstation UI
        enableEdgeToEdge()

        val langPrefs = LanguagePreferences(applicationContext)

        setContent {
            val lang by langPrefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLang.VI)
            val isOnline by remember { NetworkMonitor.observeOnline(applicationContext) }
                .collectAsStateWithLifecycle(initialValue = NetworkMonitor.isOnline(applicationContext))
            val scope = rememberCoroutineScope()

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            ChemLabTheme {
                val toggleLang: () -> Unit = {
                    val next = if (lang == AppLang.VI) AppLang.EN else AppLang.VI
                    scope.launch { langPrefs.setLanguage(next) }
                }

                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        lang = lang,
                        onToggleLang = toggleLang,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                    )
                } else {
                    val uid = user.uid
                    key(uid) {
                        val vm: WorkstationViewModel = viewModel(
                            key = uid,
                            factory = viewModelFactory {
                                initializer {
                                    WorkstationViewModel(
                                        userId = uid,
                                        labRepo = LabRepository(applicationContext),
                                        pubChemRepo = PubChemRepository(),
                                        aiRepo = AiRepository(),
                                        prefs = langPrefs
                                    )
                                }
                            }
                        )
                        MainShell(
                            vm = vm,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName ?: "Researcher",
                            lang = lang,
                            isOnline = isOnline,
                            onToggleLang = toggleLang,
                            onSignedOut = { currentUser = null }
                        )
                    }
                }
            }
        }
    }
}
