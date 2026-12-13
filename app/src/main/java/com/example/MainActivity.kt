package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firestore.BountyRepository
import com.example.data.remote.PublicBountyFeedClient
import com.example.domain.ai.MultiAiCoordinator
import com.example.domain.policy.PolicyParser
import com.example.domain.scanner.SafePassiveScanner
import com.example.domain.scope.ScopeAuthorizationEngine
import com.example.security.EncryptedKeyVault
import com.example.security.configureAppCheck
import com.example.security.isFirebaseInitialized
import com.example.ui.BountyScopeApp
import com.example.ui.DashboardViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.i18n.LanguagePreferenceStore
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.theme.BountyScopeTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            BountyScopeTheme(darkTheme = true) {
                BountyScopeRoot()
            }
        }
    }
}

@Composable
private fun BountyScopeRoot() {
    val context = LocalContext.current
    val languageStore = remember(context) { LanguagePreferenceStore(context) }
    val appLanguage by languageStore.language.collectAsStateWithLifecycle()
    val appStrings = remember(appLanguage) { stringsFor(appLanguage) }

    val firebaseReady = remember(context) { isFirebaseInitialized(context) }
    var currentUser by remember {
        mutableStateOf<FirebaseUser?>(
            if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
    }
    var localStandaloneUid by remember { mutableStateOf<String?>(null) }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            runCatching { Firebase.auth.addAuthStateListener(listener) }
            onDispose { runCatching { Firebase.auth.removeAuthStateListener(listener) } }
        }
    }

    CompositionLocalProvider(
        LocalAppLanguage provides appLanguage,
        LocalAppStrings provides appStrings
    ) {
        val effectiveUid = currentUser?.uid ?: localStandaloneUid
        if (effectiveUid == null) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
                },
                onSelectLanguage = languageStore::setLanguage,
                isFirebaseConfigured = firebaseReady,
                onContinueStandalone = { localStandaloneUid = "local_researcher" }
            )
        } else {
            val uid = effectiveUid
            key(uid) {
                val dashboardViewModel: DashboardViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val vault = EncryptedKeyVault(app)
                            val scopeEngine = ScopeAuthorizationEngine()
                            val coordinator = MultiAiCoordinator.createDefault(vault)
                            DashboardViewModel(
                                repository = BountyRepository(app),
                                scopeEngine = scopeEngine,
                                aiCoordinator = coordinator,
                                keyVault = vault,
                                feedClient = PublicBountyFeedClient(),
                                policyParser = PolicyParser(coordinator),
                                passiveScanner = SafePassiveScanner(scopeEngine),
                                currentUserId = uid
                            )
                        }
                    }
                )
                BountyScopeApp(
                    viewModel = dashboardViewModel,
                    userEmail = currentUser?.email ?: currentUser?.displayName ?: "Local Researcher",
                    context = context,
                    onSelectLanguage = languageStore::setLanguage,
                    onSignOutComplete = {
                        localStandaloneUid = null
                        currentUser = null
                    }
                )
            }
        }
    }
}
