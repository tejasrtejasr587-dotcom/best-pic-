package com.atelier.wardrobe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atelier.wardrobe.ai.AdapterConfig
import com.atelier.wardrobe.auth.PasswordHasher
import com.atelier.wardrobe.auth.SessionStore
import com.atelier.wardrobe.auth.SignInVerifier
import com.atelier.wardrobe.data.DemoClosetSeeder
import com.atelier.wardrobe.data.GarmentEntity
import com.atelier.wardrobe.data.SavedOutfitEntity
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.data.WearLogEntity
import com.atelier.wardrobe.engine.WardrobeStylist
import com.atelier.wardrobe.taxonomy.WardrobeTaxonomy
import com.atelier.wardrobe.ui.*
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AtelierApp
        val db = app.database
        val sessionStore = SessionStore(this)
        val hasher = PasswordHasher()
        val seeder = DemoClosetSeeder(this)
        setContent {
            var theme by remember { mutableStateOf("SYSTEM") }
            val dark = when (theme) {
                "DARK" -> true
                "LIGHT" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            AtelierTheme(darkTheme = dark) {
                AtelierRoot(db, sessionStore, hasher, seeder, theme, onThemeChange = { theme = it })
            }
        }
    }
}

@Composable
fun AtelierRoot(
    db: com.atelier.wardrobe.data.AtelierDatabase,
    sessionStore: SessionStore,
    hasher: PasswordHasher,
    seeder: DemoClosetSeeder,
    theme: String,
    onThemeChange: (String) -> Unit
) {
    var session by remember { mutableStateOf<com.atelier.wardrobe.auth.ActiveSession?>(null) }
    var profiles by remember { mutableStateOf<List<UserProfileEntity>>(emptyList()) }
    var garments by remember { mutableStateOf<List<GarmentEntity>>(emptyList()) }
    var screen by remember { mutableStateOf("login") }   // login | onboarding | closet | add | lookbook | settings
    var editing by remember { mutableStateOf<GarmentEntity?>(null) }
    var selection by remember { mutableStateOf(LaneSelection()) }
    var contextChips by remember { mutableStateOf(StyleContextChips()) }
    var mode by remember { mutableStateOf("MIX_MATCH") }
    var adapterConfig by remember { mutableStateOf(AdapterConfig()) }
    var savedLooks by remember { mutableStateOf<List<SavedOutfitEntity>>(emptyList()) }
    var wearLog by remember { mutableStateOf<List<WearLogEntity>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val engine = remember { com.atelier.wardrobe.engine.StylistEngine() }

    LaunchedEffect(Unit) {
        session = sessionStore.current()
        if (session != null) screen = "closet"
    }
    LaunchedEffect(Unit) {
        db.userProfileDao().observeAll().collect { profiles = it }
    }
    LaunchedEffect(session?.email) {
        val email = session?.email
        if (email == null) {
            garments = emptyList()
            savedLooks = emptyList()
            wearLog = emptyList()
        } else {
            coroutineScope {
                launch { db.garmentDao().observeFor(email).collect { garments = it } }
                launch { db.savedOutfitDao().observeFor(email).collect { savedLooks = it } }
                launch { db.wearLogDao().observeFor(email).collect { wearLog = it } }
            }
        }
    }

    when (screen) {
        "login" -> LoginScreen(
            profiles = db.userProfileDao().observeAll(),
            activeSession = sessionStore.activeSession,
            hasher = hasher,
            onCreateAccount = { name, email, password, profileType ->
                scope.launch {
                    val salt = hasher.newSalt()
                    val hash = hasher.hash(password.toCharArray(), salt)
                    val (s, h) = hasher.encodeForStore(salt, hash)
                    db.userProfileDao().upsert(
                        UserProfileEntity(name = name, email = email, passwordSaltB64 = s, passwordHashB64 = h,
                            profileType = profileType, undertone = "NEUTRAL", laneOrder = "")
                    )
                    sessionStore.signIn(email)
                    session = sessionStore.current()
                    screen = "onboarding"
                }
            },
            onSignIn = { email, password, onResult ->
                scope.launch {
                    val profile = db.userProfileDao().byEmail(email)
                    if (SignInVerifier.verify(profile, password, hasher)) {
                        sessionStore.signIn(email)
                        session = sessionStore.current()
                        screen = "closet"
                        onResult(true)
                    } else {
                        onResult(false)
                    }
                }
            },
            onExploreDemo = {
                scope.launch {
                    val demoEmail = "demo@atelier.local"
                    if (db.userProfileDao().byEmail(demoEmail) == null) {
                        // Seed garments before the profile so an interrupted seed is retried on the next tap.
                        seeder.seedDemoCloset(db.garmentDao(), demoEmail)
                        db.userProfileDao().upsert(UserProfileEntity(
                            name = "Demo", email = demoEmail, passwordSaltB64 = "", passwordHashB64 = "",
                            profileType = "UNISEX", undertone = "NEUTRAL", laneOrder = ""
                        ))
                    }
                    sessionStore.signIn(demoEmail)
                    session = sessionStore.current()
                    screen = "closet"
                }
            }
        )

        "onboarding" -> OnboardingScreen(
            name = profiles.firstOrNull()?.name ?: "",
            onComplete = { profileType, undertone, laneOrder ->
                scope.launch {
                    session?.email?.let { email ->
                        db.userProfileDao().byEmail(email)?.let { p ->
                            db.userProfileDao().upsert(p.copy(profileType = profileType, undertone = undertone, laneOrder = laneOrder.joinToString(",")))
                        }
                    }
                    screen = "closet"
                }
            }
        )

        else -> {
            val profile = profiles.firstOrNull { it.email == session?.email }
            val lanes = WardrobeTaxonomy.reorder(
                WardrobeTaxonomy.lanesFor(
                    WardrobeTaxonomy.ProfileType.valueOf(profile?.profileType ?: "UNISEX")
                ),
                (profile?.laneOrder ?: "").split(',').filter { it.isNotEmpty() }
            )
            Scaffold(
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                        listOf("closet" to "Closet", "lookbook" to "Lookbook", "studio" to "Studio", "settings" to "Settings").forEach { (id, label) ->
                            NavigationBarItem(
                                selected = screen == id,
                                onClick = { screen = id },
                                icon = { Text(label.take(1)) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (screen) {
                        "add" -> AddDressScreen(
                            ownerEmail = session?.email ?: "",
                            editing = editing,
                            dao = db.garmentDao(),
                            lanes = lanes,
                            adapterConfig = adapterConfig,
                            onDone = { screen = "closet" }
                        )
                        "lookbook" -> LookbookCalendarScreen(
                            ownerEmail = session?.email ?: "",
                            garments = garments,
                            savedLooks = savedLooks,
                            wearLog = wearLog,
                            profile = profile,
                            garmentDao = db.garmentDao(),
                            onOpenEdit = { editing = it; screen = "add" }
                        )
                        "studio" -> PoseStudioScreen(
                            gender = when (profile?.profileType) {
                                "MALE" -> com.atelier.wardrobe.studio.GenderPresentation.MALE
                                "FEMALE" -> com.atelier.wardrobe.studio.GenderPresentation.FEMALE
                                else -> com.atelier.wardrobe.studio.GenderPresentation.UNISEX
                            },
                            onExit = { screen = "closet" }
                        )
                        "settings" -> SettingsScreen(
                            profile = profile,
                            theme = theme,
                            onThemeChange = onThemeChange,
                            adapterConfig = adapterConfig,
                            onAdapterConfigChange = { adapterConfig = it },
                            onEditOnboarding = { screen = "onboarding" },
                            onSignOut = { scope.launch { sessionStore.signOut(); session = null; screen = "login" } }
                        )
                        else -> {
                            val styleContext = StyleContextChips.toStyleContext(contextChips)
                            val currentMatch = remember(selection.picks, garments, styleContext, profile, wearLog) {
                                WardrobeStylist.matchFromPicks(selection.picks, garments, engine, styleContext, profile, wearLog)
                            }
                            val runAutoMatch: () -> Unit = {
                                val outcome = WardrobeStylist.autoMatch(
                                    selection.picks, selection.locks, garments, engine, styleContext, profile, wearLog
                                )
                                if (outcome != null) selection = selection.copy(picks = selection.picks + outcome.picks)
                            }
                            WardrobeScrollScreen(
                            garments = garments,
                            lanes = lanes,
                            mode = mode,
                            onModeChange = { mode = it },
                            selection = selection,
                            onSelectionChange = { selection = it },
                            contextChips = contextChips,
                            onContextChange = { contextChips = it },
                            onOpenEdit = { editing = it; screen = "add" },
                            onOpenDeck = runAutoMatch,
                            profile = profile,
                            wearLog = wearLog,
                            dockBar = {
                                StylistDockSheet(
                                    ownerEmail = session?.email ?: "",
                                    currentMatch = currentMatch,
                                    engine = engine,
                                    profile = profile,
                                    wearLogDao = db.wearLogDao(),
                                    outfitDao = db.savedOutfitDao(),
                                    onAutoMatch = runAutoMatch
                                )
                                PrimaryButton("Add a piece", { editing = null; screen = "add" }, modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp))
                            }
                            )
                        }
                    }
                }
            }
        }
    }
}
