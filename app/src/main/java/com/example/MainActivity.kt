package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.audio.LudoSoundEffects
import com.example.data.AgpsPolicy
import com.example.data.LocalProfileCacheStore
import com.example.data.LudoRepository
import com.example.data.OwnerAdminRepository
import com.example.data.RoomPreferencesStore
import com.example.data.RoomSecurityPolicy
import com.example.model.MatchConfig
import com.example.model.RewardConfigEntry
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.admin.OwnerAdminPanelScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.UpgradeAccountDialog
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.components.CurrencyPill
import com.example.ui.components.Dimensional3DButton
import com.example.ui.components.GlassCard
import com.example.ui.components.RewardBurstOverlay
import com.example.ui.components.RoyalBackdrop
import com.example.ui.components.Ultra3DGlyph
import com.example.ui.components.Ultra3DIcon
import com.example.ui.screens.AgpsDiscoveryScreen
import com.example.ui.screens.AgpsVoiceRoomScreen
import com.example.ui.screens.DailyRewardsScreen
import com.example.ui.screens.EventsScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.GameBoardScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.LuckyWheelScreen
import com.example.ui.screens.MatchmakingScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RoomHubScreen
import com.example.ui.screens.RoomLobbyScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.BgAbyss
import com.example.ui.theme.DangerDeep
import com.example.ui.theme.DangerRed
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.GoldBright
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.LudoPakistanTheme
import com.example.ui.theme.SurfaceDock
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AgpsViewModel
import com.example.viewmodel.LudoMatchViewModel
import com.example.viewmodel.MainViewModel
import com.example.viewmodel.OwnerAdminViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_FRIENDS = "friends"
const val ROUTE_AGPS = "agps"
const val ROUTE_AGPS_ROOM = "agps_room/{roomId}"
const val ROUTE_STORE = "store"
const val ROUTE_LEADERBOARD = "leaderboard"
const val ROUTE_PROFILE = "profile"
const val ROUTE_COIN_WALLET = "coin_wallet"
const val ROUTE_DIAMOND_WALLET = "diamond_wallet"
const val ROUTE_DAILY_REWARDS = "daily_rewards"
const val ROUTE_LUCKY_WHEEL = "lucky_wheel"
const val ROUTE_EVENTS = "events"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_NOTIFICATIONS = "notifications"
const val ROUTE_MATCHMAKING_BOT = "matchmaking_bot"
const val ROUTE_MATCHMAKING_ONLINE = "matchmaking_online"
const val ROUTE_ROOM_HUB = "room_hub"
const val ROUTE_ROOM_LOBBY = "room_lobby/{roomId}"
const val ROUTE_GAME = "game"
const val ROUTE_OWNER_PANEL = "owner_panel"

private fun routeRoomLobby(roomId: String) = "room_lobby/$roomId"
private fun routeAgpsRoom(roomId: String) = "agps_room/$roomId"

private data class BottomNavTab(
    val route: String,
    val label: String,
    val glyph: Ultra3DGlyph,
    val testTag: String
)

class MainActivity : ComponentActivity() {
    private var incomingDeepLinkUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingDeepLinkUri = intent?.dataString
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        setContent {
            LudoPakistanTheme {
                AppContent(
                    incomingDeepLinkUri = incomingDeepLinkUri,
                    onConsumeDeepLinkUri = { incomingDeepLinkUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let { uri ->
            incomingDeepLinkUri = uri
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AppContent(
    incomingDeepLinkUri: String? = null,
    onConsumeDeepLinkUri: () -> Unit = {}
) {
    val context = LocalContext.current
    val localCache = remember(context) { LocalProfileCacheStore(context.applicationContext) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var localGuestUid by remember {
        mutableStateOf(
            if (Firebase.auth.currentUser == null) localCache.getActiveLocalGuestUid() else null
        )
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    LaunchedEffect(user?.uid) {
        if (user != null) {
            localGuestUid = null
        }
    }

    val activeUid = user?.uid ?: localGuestUid
    if (activeUid == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onLocalGuestSuccess = { guestUid -> localGuestUid = guestUid }
        )
    } else {
        key(activeUid) {
            AuthenticatedAppShell(
                currentUserId = activeUid,
                firebaseUser = user,
                isLocalOnlyGuest = (user == null),
                onLocalGuestSignOut = {
                    localCache.clearActiveLocalGuestSession()
                    localGuestUid = null
                },
                incomingDeepLinkUri = incomingDeepLinkUri,
                onConsumeDeepLinkUri = onConsumeDeepLinkUri
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    firebaseUser: FirebaseUser?,
    isLocalOnlyGuest: Boolean,
    onLocalGuestSignOut: () -> Unit,
    incomingDeepLinkUri: String? = null,
    onConsumeDeepLinkUri: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val mainViewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = LudoRepository.getConfiguredFirestore(app)
                val localCache = LocalProfileCacheStore(app)
                MainViewModel(
                    repository = LudoRepository(db = db, localCache = localCache),
                    currentUserId = currentUserId,
                    firebaseUser = firebaseUser,
                    roomPrefs = RoomPreferencesStore(app),
                    localCache = localCache
                )
            }
        }
    )

    val matchViewModel: LudoMatchViewModel = viewModel(
        key = "match_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = LudoRepository.getConfiguredFirestore(app)
                val localCache = LocalProfileCacheStore(app)
                LudoMatchViewModel(LudoRepository(db = db, localCache = localCache), currentUserId)
            }
        }
    )

    val ownerAdminViewModel: OwnerAdminViewModel = viewModel(
        key = "owner_admin_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = LudoRepository.getConfiguredFirestore(app)
                OwnerAdminViewModel(OwnerAdminRepository(db), firebaseUser)
            }
        }
    )

    val agpsViewModel: AgpsViewModel = viewModel(
        key = "agps_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = LudoRepository.getConfiguredFirestore(app)
                val localCache = LocalProfileCacheStore(app)
                AgpsViewModel(
                    appContext = app,
                    repository = LudoRepository(db = db, localCache = localCache),
                    currentUserId = currentUserId,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val profileState by mainViewModel.profileState.collectAsStateWithLifecycle()
    val matchHistoryState by mainViewModel.matchHistoryState.collectAsStateWithLifecycle()
    val transactionsState by mainViewModel.transactionsState.collectAsStateWithLifecycle()
    val friendsState by mainViewModel.friendsState.collectAsStateWithLifecycle()
    val incomingRequestsState by mainViewModel.incomingFriendRequestsState.collectAsStateWithLifecycle()
    val outgoingRequestsState by mainViewModel.outgoingFriendRequestsState.collectAsStateWithLifecycle()
    val incomingInvitesState by mainViewModel.incomingMatchInvitesState.collectAsStateWithLifecycle()
    val queueState by mainViewModel.matchmakingQueueState.collectAsStateWithLifecycle()
    val notificationsState by mainViewModel.notificationsState.collectAsStateWithLifecycle()
    val leaderboardState by mainViewModel.leaderboardState.collectAsStateWithLifecycle()
    val waitingRoomsState by mainViewModel.waitingRoomsState.collectAsStateWithLifecycle()
    val publicWaitingRoomsState by mainViewModel.publicWaitingRoomsState.collectAsStateWithLifecycle()
    val myActiveRoomsState by mainViewModel.myActiveRoomsState.collectAsStateWithLifecycle()
    val recentRooms by mainViewModel.recentRooms.collectAsStateWithLifecycle()
    val mutedChatUids by mainViewModel.mutedChatUids.collectAsStateWithLifecycle()
    val pendingDeepLinkRoomCode by mainViewModel.pendingDeepLinkRoomCode.collectAsStateWithLifecycle()
    val announcementsState by mainViewModel.announcementsState.collectAsStateWithLifecycle()
    val liveEventsState by mainViewModel.liveEventsState.collectAsStateWithLifecycle()
    val rewardConfigState by mainViewModel.rewardConfigState.collectAsStateWithLifecycle()
    val isVerifiedOwner by ownerAdminViewModel.isVerifiedOwner.collectAsStateWithLifecycle()
    val liveVoiceRooms by agpsViewModel.liveVoiceRooms.collectAsStateWithLifecycle()
    val recentVoiceRoomCodes by agpsViewModel.recentRoomCodes.collectAsStateWithLifecycle()
    var pendingAgpsRoomCode by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(incomingDeepLinkUri) {
        val raw = incomingDeepLinkUri ?: return@LaunchedEffect
        val isAgpsUri = raw.contains("/agps", ignoreCase = true) || raw.contains("://agps", ignoreCase = true)
        val agpsCode = if (isAgpsUri) AgpsPolicy.extractVoiceRoomCode(raw) else null
        if (agpsCode != null) {
            pendingAgpsRoomCode = agpsCode
        } else {
            val parsedCode = RoomSecurityPolicy.extractRoomCodeFromDeepLink(raw)
            if (parsedCode != null) {
                if (parsedCode.startsWith("VP")) {
                    pendingAgpsRoomCode = parsedCode
                } else {
                    mainViewModel.setPendingDeepLinkRoomCode(parsedCode)
                }
            }
        }
        onConsumeDeepLinkUri()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        launch {
            mainViewModel.feedback.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }
        launch {
            ownerAdminViewModel.feedback.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }
        launch {
            agpsViewModel.feedback.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            RoyalBackdrop {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = GoldPrimary)
                    Spacer(Modifier.height(12.dp))
                    Text("Loading Royal Arena...", color = GoldBright, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        is UiState.Error -> {
            RoyalBackdrop {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = pState.message,
                        color = TextPrimary,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(Modifier.height(14.dp))
                    Dimensional3DButton(
                        text = "Retry Connection",
                        onClick = { mainViewModel.retryProfileSync() },
                        modifier = Modifier.width(200.dp),
                        testTag = "error_retry_profile"
                    )
                    Spacer(Modifier.height(10.dp))
                    Dimensional3DButton(
                        text = "Sign Out",
                        onClick = {
                            if (isLocalOnlyGuest) onLocalGuestSignOut()
                            else signOutWithCleanup(credentialManager, scope)
                        },
                        topColor = DangerRed,
                        bottomColor = DangerDeep,
                        lipColor = Color(0xFF5C0A0A),
                        modifier = Modifier.width(200.dp),
                        testTag = "error_sign_out"
                    )
                }
            }
        }
        is UiState.Success -> {
            val profile = pState.data ?: UserProfile(
                userId = currentUserId,
                displayName = firebaseUser?.displayName ?: "Guest Champion"
            )
            val performSignOut: () -> Unit = {
                mainViewModel.updatePresenceStatus("OFFLINE")
                matchViewModel.stopAllLoops()
                agpsViewModel.detachAudioOnlyIfExitingRoom()
                if (isLocalOnlyGuest) {
                    onLocalGuestSignOut()
                } else {
                    signOutWithCleanup(credentialManager, scope)
                }
            }

            if (profile.suspended && !isVerifiedOwner) {
                SuspendedAccountScreen(
                    playerCode = profile.playerCode,
                    reason = profile.suspensionReason,
                    onSignOut = performSignOut
                )
                return
            }

            val ownerPanelEligible = !isLocalOnlyGuest && isVerifiedOwner && !profile.isGuestAccount
            LaunchedEffect(ownerPanelEligible) {
                matchViewModel.syncOwnerAccess(ownerPanelEligible)
            }

            val globalRewardConfig = (rewardConfigState as? UiState.Success)?.data ?: RewardConfigEntry()
            if (globalRewardConfig.maintenanceMode && !ownerPanelEligible) {
                MaintenanceModeScreen(
                    serverStatus = globalRewardConfig.serverStatus,
                    onSignOut = performSignOut
                )
                return
            }

            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            val bottomTabs = remember {
                listOf(
                    BottomNavTab(ROUTE_HOME, "Home", Ultra3DGlyph.HOME, "nav_home"),
                    BottomNavTab(ROUTE_FRIENDS, "Social", Ultra3DGlyph.SOCIAL, "nav_social"),
                    BottomNavTab(ROUTE_AGPS, "AGPS", Ultra3DGlyph.AGPS_MIC, "nav_agps"),
                    BottomNavTab(ROUTE_LEADERBOARD, "Rank", Ultra3DGlyph.TROPHY, "nav_rank"),
                    BottomNavTab(ROUTE_PROFILE, "Profile", Ultra3DGlyph.PROFILE, "nav_profile")
                )
            }
            val showCurrencyTopBar = currentRoute != ROUTE_GAME &&
                currentRoute != ROUTE_HOME &&
                currentRoute != ROUTE_OWNER_PANEL &&
                currentRoute != ROUTE_ROOM_HUB &&
                currentRoute != ROUTE_ROOM_LOBBY &&
                currentRoute != ROUTE_AGPS_ROOM
            val showBottomBar = currentRoute in bottomTabs.map { it.route }

            var lastMatchConfig by remember {
                mutableStateOf(MatchConfig(isOnline = false, maxPlayers = 4, entryStake = 500))
            }

            fun navigateTab(route: String) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            var showUpgradeAccountDialog by remember { mutableStateOf(false) }

            LaunchedEffect(pendingDeepLinkRoomCode) {
                if (!pendingDeepLinkRoomCode.isNullOrBlank()) {
                    navController.navigate(ROUTE_ROOM_HUB) {
                        launchSingleTop = true
                    }
                }
            }

            LaunchedEffect(pendingAgpsRoomCode) {
                if (!pendingAgpsRoomCode.isNullOrBlank()) {
                    navigateTab(ROUTE_AGPS)
                }
            }

            LaunchedEffect(currentRoute) {
                mainViewModel.updatePresenceStatus(
                    if (currentRoute == ROUTE_GAME) "IN_GAME" else "ONLINE"
                )
            }

            val view = LocalView.current
            val inImmersiveGameplay = currentRoute == ROUTE_GAME
            DisposableEffect(inImmersiveGameplay, view) {
                val window = view.context.findActivity()?.window
                if (window != null) {
                    val controller = WindowCompat.getInsetsController(window, view)
                    if (inImmersiveGameplay) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        controller.systemBarsBehavior =
                            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                }
                onDispose {
                    val disposeWindow = view.context.findActivity()?.window
                    if (disposeWindow != null && inImmersiveGameplay) {
                        disposeWindow.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        WindowCompat.getInsetsController(disposeWindow, view)
                            .show(WindowInsetsCompat.Type.systemBars())
                    }
                }
            }

            var prevCoins by remember { mutableIntStateOf(profile.coins) }
            var prevDiamonds by remember { mutableIntStateOf(profile.diamonds) }
            var rewardBurstKey by remember { mutableIntStateOf(0) }
            var lastBurstIsDiamond by remember { mutableStateOf(false) }

            LaunchedEffect(profile.coins, profile.diamonds) {
                val gainedCoins = profile.coins > prevCoins
                val gainedDiamonds = profile.diamonds > prevDiamonds
                if (gainedCoins || gainedDiamonds) {
                    lastBurstIsDiamond = gainedDiamonds && !gainedCoins
                    rewardBurstKey += 1
                    LudoSoundEffects.playCoinCollect(profile.soundEnabled)
                }
                prevCoins = profile.coins
                prevDiamonds = profile.diamonds
            }

            RoyalBackdrop {
                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        if (showCurrencyTopBar) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CurrencyPill(
                                    amount = profile.coins,
                                    isDiamond = false,
                                    onAddClick = { navController.navigate(ROUTE_COIN_WALLET) },
                                    testTag = "top_coin_pill"
                                )
                                Spacer(Modifier.width(8.dp))
                                CurrencyPill(
                                    amount = profile.diamonds,
                                    isDiamond = true,
                                    onAddClick = { navController.navigate(ROUTE_DIAMOND_WALLET) },
                                    testTag = "top_diamond_pill"
                                )
                            }
                        }
                    },
                    bottomBar = {
                        if (showBottomBar) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // 3D machined gold bevel rim along top of dock
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.8.dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    Color.Transparent,
                                                    GoldPrimary.copy(alpha = 0.6f),
                                                    GoldBright.copy(alpha = 0.85f),
                                                    GoldPrimary.copy(alpha = 0.6f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                                NavigationBar(
                                    containerColor = SurfaceDock,
                                    tonalElevation = 8.dp,
                                    windowInsets = WindowInsets.navigationBars
                                ) {
                                    bottomTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateTab(tab.route) },
                                            icon = {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Ultra3DIcon(
                                                        glyph = tab.glyph,
                                                        accentColor = if (selected) GoldBright else TextSecondary,
                                                        secondaryColor = if (selected) EmeraldBright else TextSecondary.copy(alpha = 0.7f),
                                                        animated = selected,
                                                        modifier = Modifier
                                                            .size(if (selected) 28.dp else 24.dp)
                                                            .graphicsLayer {
                                                                translationY = if (selected) -2f else 0f
                                                            }
                                                    )
                                                    if (tab.route == ROUTE_AGPS && liveVoiceRooms.isNotEmpty()) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .size(16.dp)
                                                                .clip(CircleShape)
                                                                .background(DangerRed)
                                                                .border(1.dp, Color.White, CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = liveVoiceRooms.size.coerceAtMost(99).toString(),
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontSize = 9.sp,
                                                                    fontWeight = FontWeight.ExtraBold
                                                                ),
                                                                color = Color.White
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = GoldBright,
                                                selectedTextColor = GoldBright,
                                                indicatorColor = GoldPrimary.copy(alpha = 0.24f),
                                                unselectedIconColor = TextSecondary,
                                                unselectedTextColor = TextSecondary
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        val matchHistory = (matchHistoryState as? UiState.Success)?.data ?: emptyList()
                        val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()
                        val friends = (friendsState as? UiState.Success)?.data ?: emptyList()
                        val incomingRequests = (incomingRequestsState as? UiState.Success)?.data ?: emptyList()
                        val outgoingRequests = (outgoingRequestsState as? UiState.Success)?.data ?: emptyList()
                        val incomingInvites = (incomingInvitesState as? UiState.Success)?.data ?: emptyList()
                        val queueEntries = (queueState as? UiState.Success)?.data ?: emptyList()
                        val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
                        val leaderboard = (leaderboardState as? UiState.Success)?.data ?: emptyList()
                        val waitingRooms = (waitingRoomsState as? UiState.Success)?.data ?: emptyList()
                        val publicWaitingRooms = (publicWaitingRoomsState as? UiState.Success)?.data ?: emptyList()
                        val myActiveRooms = (myActiveRoomsState as? UiState.Success)?.data ?: emptyList()
                        val activeAnnouncements = (announcementsState as? UiState.Success)?.data ?: emptyList()
                        val managedLiveEvents = (liveEventsState as? UiState.Success)?.data ?: emptyList()
                        val unreadCount = notifications.count { it.unread } + incomingRequests.size + incomingInvites.size
                        val onlinePlayersCount = leaderboard.count { it.status == "ONLINE" || it.status == "IN_GAME" }

                        LaunchedEffect(leaderboard) {
                            ownerAdminViewModel.updateLeaderboardSnapshot(leaderboard)
                        }

                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    profile = profile,
                                    unreadNotifications = unreadCount,
                                    onProfileClick = { navigateTab(ROUTE_PROFILE) },
                                    onCoinWalletClick = { navController.navigate(ROUTE_COIN_WALLET) },
                                    onDiamondWalletClick = { navController.navigate(ROUTE_DIAMOND_WALLET) },
                                    onSettingsClick = { navController.navigate(ROUTE_SETTINGS) },
                                    onNotificationsClick = { navController.navigate(ROUTE_NOTIFICATIONS) },
                                    onOnlineGameClick = { navController.navigate(ROUTE_MATCHMAKING_ONLINE) },
                                    onPlayWithBotClick = { navController.navigate(ROUTE_MATCHMAKING_BOT) },
                                    onDailyRewardsClick = { navController.navigate(ROUTE_DAILY_REWARDS) },
                                    onLuckyWheelClick = { navController.navigate(ROUTE_LUCKY_WHEEL) },
                                    onEventsClick = { navController.navigate(ROUTE_EVENTS) },
                                    onShopClick = {
                                        navController.navigate(ROUTE_STORE) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onFriendsClick = { navigateTab(ROUTE_FRIENDS) },
                                    onRoomsHubClick = { navController.navigate(ROUTE_ROOM_HUB) },
                                    activeAnnouncement = activeAnnouncements.firstOrNull()
                                )
                            }
                            composable(ROUTE_FRIENDS) {
                                if (isLocalOnlyGuest) {
                                    CloudSignInRequiredGate(
                                        featureTitle = "Friends & Social Lobby",
                                        featureSubtitle = "Sign in with Google to add friends by Player ID, send match invites, and play together online.",
                                        profile = profile,
                                        onSignInWithGoogle = { showUpgradeAccountDialog = true },
                                        onPlayBotsOffline = { navController.navigate(ROUTE_MATCHMAKING_BOT) },
                                        onBack = { navigateTab(ROUTE_HOME) }
                                    )
                                } else {
                                    FriendsScreen(
                                        profile = profile,
                                        friends = friends,
                                        incomingRequests = incomingRequests,
                                        outgoingRequests = outgoingRequests,
                                        incomingInvites = incomingInvites,
                                        leaderboardEntries = leaderboard,
                                        onAddFriend = { mainViewModel.sendFriendRequest(it) },
                                        onRespondFriendRequest = { req, accept ->
                                            mainViewModel.respondFriendRequest(req, accept)
                                        },
                                        onRemoveFriend = { mainViewModel.removeFriend(it) },
                                        onInviteFriend = { friend ->
                                            scope.launch {
                                                mainViewModel.inviteFriendToOnlineMatch(friend)
                                                    .onSuccess { room ->
                                                        val cfg = MatchConfig(
                                                            isOnline = true,
                                                            maxPlayers = room.maxPlayers,
                                                            entryStake = room.entryStake,
                                                            onlineRoomId = room.id,
                                                            roomCode = room.roomCode
                                                        )
                                                        lastMatchConfig = cfg
                                                        matchViewModel.attachOnlineRoom(room.id, cfg, profile)
                                                        navController.navigate(ROUTE_GAME)
                                                    }
                                            }
                                        },
                                        onRespondMatchInvite = { invite, accept ->
                                            scope.launch {
                                                mainViewModel.respondMatchInvite(invite, accept)
                                                    .onSuccess { joined ->
                                                        if (joined != null) {
                                                            val cfg = MatchConfig(
                                                                isOnline = true,
                                                                maxPlayers = joined.maxPlayers,
                                                                entryStake = joined.entryStake,
                                                                onlineRoomId = joined.id,
                                                                roomCode = joined.roomCode
                                                            )
                                                            lastMatchConfig = cfg
                                                            matchViewModel.attachOnlineRoom(joined.id, cfg, profile)
                                                            navController.navigate(ROUTE_GAME)
                                                        }
                                                    }
                                            }
                                        }
                                    )
                                }
                            }
                            composable(ROUTE_AGPS) {
                                if (isLocalOnlyGuest) {
                                    CloudSignInRequiredGate(
                                        featureTitle = "AGPS Live Voice Rooms",
                                        featureSubtitle = "Sign in with Google to enter live Yalla-style voice lounges, host rooms, chat in Urdu & English, and send gifts.",
                                        profile = profile,
                                        onSignInWithGoogle = { showUpgradeAccountDialog = true },
                                        onPlayBotsOffline = { navController.navigate(ROUTE_MATCHMAKING_BOT) },
                                        onBack = { navigateTab(ROUTE_HOME) }
                                    )
                                } else {
                                    AgpsDiscoveryScreen(
                                        profile = profile,
                                        liveVoiceRooms = liveVoiceRooms,
                                        friends = friends,
                                        recentRoomCodes = recentVoiceRoomCodes,
                                        rewardConfig = globalRewardConfig,
                                        pendingVoiceCode = pendingAgpsRoomCode,
                                        onConsumePendingVoiceCode = { pendingAgpsRoomCode = null },
                                        onCreateRoom = { roomName, announcement, welcomeMessage, category, visibility, password, seatCount ->
                                            agpsViewModel.createAndEnterVoiceRoom(
                                                profile = profile,
                                                roomName = roomName,
                                                announcement = announcement,
                                                welcomeMessage = welcomeMessage,
                                                category = category,
                                                visibility = visibility,
                                                password = password,
                                                seatCount = seatCount
                                            )
                                        },
                                        onJoinRoom = { room, password ->
                                            agpsViewModel.joinVoiceRoom(room, password, profile)
                                        },
                                        onJoinByCodeOrLink = { codeOrLink, password ->
                                            agpsViewModel.joinByCodeOrLink(codeOrLink, password, profile)
                                        },
                                        onEnterVoiceRoom = { roomId ->
                                            navController.navigate(routeAgpsRoom(roomId)) {
                                                launchSingleTop = true
                                            }
                                        }
                                    )
                                }
                            }
                            composable(ROUTE_AGPS_ROOM) { backStackEntry ->
                                if (isLocalOnlyGuest) {
                                    CloudSignInRequiredGate(
                                        featureTitle = "AGPS Voice Room",
                                        featureSubtitle = "Sign in with Google to participate in live AGPS voice rooms.",
                                        profile = profile,
                                        onSignInWithGoogle = { showUpgradeAccountDialog = true },
                                        onPlayBotsOffline = { navController.navigate(ROUTE_MATCHMAKING_BOT) },
                                        onBack = { navigateTab(ROUTE_HOME) }
                                    )
                                } else {
                                    val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
                                    AgpsVoiceRoomScreen(
                                        roomId = roomId,
                                        profile = profile,
                                        rewardConfig = globalRewardConfig,
                                        agpsViewModel = agpsViewModel,
                                        onExitRoom = { navController.popBackStack() },
                                        onOpenBotsGame = {
                                            navController.navigate(ROUTE_MATCHMAKING_BOT) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenOnlineGame = {
                                            navController.navigate(ROUTE_MATCHMAKING_ONLINE) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onOpenLudoRooms = {
                                            navController.navigate(ROUTE_ROOM_HUB) {
                                                launchSingleTop = true
                                            }
                                        },
                                        onSubmitReport = { category, targetCode, desc ->
                                            mainViewModel.submitPlayerReport(category, targetCode, desc)
                                        }
                                    )
                                }
                            }
                            composable(ROUTE_STORE) {
                                StoreScreen(
                                    profile = profile,
                                    onPurchaseOrEquip = { mainViewModel.purchaseOrEquipItem(it) },
                                    onOpenCoinWallet = { navController.navigate(ROUTE_COIN_WALLET) },
                                    onOpenDiamondWallet = { navController.navigate(ROUTE_DIAMOND_WALLET) }
                                )
                            }
                            composable(ROUTE_LEADERBOARD) {
                                if (isLocalOnlyGuest) {
                                    CloudSignInRequiredGate(
                                        featureTitle = "Ranked Global Leaderboard",
                                        featureSubtitle = "Sign in with Google to save your ranked wins on the Pakistan leaderboard while keeping your local Coins and Level.",
                                        profile = profile,
                                        onSignInWithGoogle = { showUpgradeAccountDialog = true },
                                        onPlayBotsOffline = { navController.navigate(ROUTE_MATCHMAKING_BOT) },
                                        onBack = { navigateTab(ROUTE_HOME) }
                                    )
                                } else {
                                    LeaderboardScreen(
                                        currentUid = currentUserId,
                                        entries = leaderboard
                                    )
                                }
                            }
                            composable(ROUTE_PROFILE) {
                                ProfileScreen(
                                    profile = profile,
                                    matchHistory = matchHistory,
                                    isVerifiedOwner = ownerPanelEligible,
                                    onSaveProfile = { name, avatar, frame ->
                                        mainViewModel.updateProfile(name, avatar, frame)
                                    },
                                    onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                                    onOpenCoinWallet = { navController.navigate(ROUTE_COIN_WALLET) },
                                    onOpenDiamondWallet = { navController.navigate(ROUTE_DIAMOND_WALLET) },
                                    onUpgradeAccount = { showUpgradeAccountDialog = true },
                                    onOpenOwnerPanel = {
                                        if (ownerPanelEligible) {
                                            navController.navigate(ROUTE_OWNER_PANEL)
                                        }
                                    },
                                    onSignOut = performSignOut
                                )
                            }
                            composable(ROUTE_COIN_WALLET) {
                                WalletScreen(
                                    initialTabIsDiamond = false,
                                    profile = profile,
                                    transactions = transactions,
                                    onBack = { navController.popBackStack() },
                                    onOpenStore = {
                                        navController.navigate(ROUTE_STORE) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_DIAMOND_WALLET) {
                                WalletScreen(
                                    initialTabIsDiamond = true,
                                    profile = profile,
                                    transactions = transactions,
                                    onBack = { navController.popBackStack() },
                                    onOpenStore = {
                                        navController.navigate(ROUTE_STORE) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                            composable(ROUTE_DAILY_REWARDS) {
                                DailyRewardsScreen(
                                    profile = profile,
                                    todayKey = mainViewModel.todayKey(),
                                    onBack = { navController.popBackStack() },
                                    onClaimToday = { mainViewModel.claimDailyReward() }
                                )
                            }
                            composable(ROUTE_LUCKY_WHEEL) {
                                LuckyWheelScreen(
                                    profile = profile,
                                    todayKey = mainViewModel.todayKey(),
                                    onBack = { navController.popBackStack() },
                                    onSpinAwarded = { sliceIdx, freeDaily ->
                                        mainViewModel.spinWheel(sliceIdx, freeDaily)
                                    }
                                )
                            }
                            composable(ROUTE_EVENTS) {
                                EventsScreen(
                                    profile = profile,
                                    managedEvents = managedLiveEvents,
                                    onBack = { navController.popBackStack() },
                                    onPlayNow = {
                                        navController.navigate(
                                            if (isLocalOnlyGuest) ROUTE_MATCHMAKING_BOT else ROUTE_MATCHMAKING_ONLINE
                                        )
                                    }
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                SettingsScreen(
                                    profile = profile,
                                    isVerifiedOwner = ownerPanelEligible,
                                    onBack = { navController.popBackStack() },
                                    onUpgradeAccount = { showUpgradeAccountDialog = true },
                                    onOpenOwnerPanel = {
                                        if (ownerPanelEligible) {
                                            navController.navigate(ROUTE_OWNER_PANEL)
                                        }
                                    },
                                    onSubmitReport = { cat, targetCode, desc ->
                                        mainViewModel.submitPlayerReport(cat, targetCode, desc)
                                    },
                                    onSaveSettings = { s, m, h, a, b, d ->
                                        mainViewModel.updateSettings(s, m, h, a, b, d)
                                    },
                                    onSignOut = performSignOut
                                )
                            }
                            composable(ROUTE_NOTIFICATIONS) {
                                NotificationsScreen(
                                    notifications = notifications,
                                    onMarkAllRead = { mainViewModel.markNotificationsRead() },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(ROUTE_MATCHMAKING_BOT) {
                                MatchmakingScreen(
                                    isOnlineMode = false,
                                    profile = profile,
                                    waitingRooms = waitingRooms,
                                    myActiveRooms = emptyList(),
                                    onBack = { navController.popBackStack() },
                                    onStartBotMatch = { config ->
                                        lastMatchConfig = config
                                        matchViewModel.startBotMatch(config, profile)
                                        navController.navigate(ROUTE_GAME)
                                    },
                                    onCreateOnlineRoom = { maxP, stake -> mainViewModel.createOnlineRoom(maxP, stake) },
                                    onJoinOnlineRoom = { room -> mainViewModel.joinOnlineRoom(room) },
                                    onEnterOnlineGame = {}
                                )
                            }
                            composable(ROUTE_MATCHMAKING_ONLINE) {
                                if (isLocalOnlyGuest) {
                                    CloudSignInRequiredGate(
                                        featureTitle = "Online Multiplayer Arena",
                                        featureSubtitle = "Online matchmaking and ranked cloud rooms require Google Sign-In. Your ${profile.coins} Coins & ${profile.diamonds} Gems will sync automatically!",
                                        profile = profile,
                                        onSignInWithGoogle = { showUpgradeAccountDialog = true },
                                        onPlayBotsOffline = {
                                            navController.navigate(ROUTE_MATCHMAKING_BOT) {
                                                popUpTo(ROUTE_MATCHMAKING_ONLINE) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                } else {
                                    MatchmakingScreen(
                                        isOnlineMode = true,
                                        profile = profile,
                                        waitingRooms = waitingRooms,
                                        myActiveRooms = myActiveRooms,
                                        onlinePlayersCount = onlinePlayersCount,
                                        searchingQueueCount = queueEntries.size,
                                        incomingInvites = incomingInvites,
                                        onBack = { navController.popBackStack() },
                                        onStartBotMatch = {},
                                        onAutoMatchOnline = { maxP, stake -> mainViewModel.autoMatchOnlineRoom(maxP, stake) },
                                        onCreateOnlineRoom = { maxP, stake -> mainViewModel.createOnlineRoom(maxP, stake) },
                                        onJoinRoomByCode = { code -> mainViewModel.joinOnlineRoomByCode(code) },
                                        onJoinOnlineRoom = { room -> mainViewModel.joinOnlineRoom(room) },
                                        onRespondMatchInvite = { inv, accept -> mainViewModel.respondMatchInvite(inv, accept) },
                                        onLeaveWaitingRoom = { roomId -> mainViewModel.leaveOrCancelOnlineRoom(roomId) },
                                        onUpgradeAccount = { showUpgradeAccountDialog = true },
                                        onOpenRoomsHub = { navController.navigate(ROUTE_ROOM_HUB) },
                                        onEnterOnlineGame = { config ->
                                            lastMatchConfig = config
                                            val roomId = config.onlineRoomId
                                            if (roomId != null) {
                                                matchViewModel.attachOnlineRoom(roomId, config, profile)
                                                navController.navigate(ROUTE_GAME)
                                            }
                                        }
                                    )
                                }
                            }
                            composable(ROUTE_ROOM_HUB) {
                                if (isLocalOnlyGuest) {
                                    CloudSignInRequiredGate(
                                        featureTitle = "Multiplayer Rooms",
                                        featureSubtitle = "Sign in with Google to create or join live private and public rooms with friends.",
                                        profile = profile,
                                        onSignInWithGoogle = { showUpgradeAccountDialog = true },
                                        onPlayBotsOffline = {
                                            navController.navigate(ROUTE_MATCHMAKING_BOT) {
                                                popUpTo(ROUTE_ROOM_HUB) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                } else {
                                    RoomHubScreen(
                                        profile = profile,
                                        publicRooms = publicWaitingRooms,
                                        allWaitingRooms = waitingRooms,
                                        myActiveRooms = myActiveRooms,
                                        recentRooms = recentRooms,
                                        friends = friends,
                                        incomingInvites = incomingInvites,
                                        initialRoomCode = pendingDeepLinkRoomCode,
                                        onConsumeInitialRoomCode = { mainViewModel.consumePendingDeepLinkRoomCode() },
                                        onBack = { navController.popBackStack() },
                                        onCreateRoom = { name, visibility, password, maxP, stake, variant, turnSec ->
                                            mainViewModel.createCustomLobbyRoom(
                                                roomName = name,
                                                visibility = visibility,
                                                password = password,
                                                maxPlayers = maxP,
                                                entryStake = stake,
                                                ruleVariant = variant,
                                                turnDurationSec = turnSec
                                            )
                                        },
                                        onQuickJoin = { mainViewModel.quickJoinCustomPublicRoom() },
                                        onJoinByCode = { codeOrLink, pw ->
                                            mainViewModel.joinCustomRoomByCode(codeOrLink, pw)
                                        },
                                        onJoinRoom = { room, pw ->
                                            mainViewModel.joinCustomLobbyRoom(room, pw)
                                        },
                                        onRespondInvite = { inv, accept -> mainViewModel.respondMatchInvite(inv, accept) },
                                        onOpenLobby = { roomId ->
                                            navController.navigate(routeRoomLobby(roomId))
                                        },
                                        onResumePlayingMatch = { cfg ->
                                            lastMatchConfig = cfg
                                            val rId = cfg.onlineRoomId
                                            if (rId != null) {
                                                matchViewModel.attachOnlineRoom(rId, cfg, profile)
                                                navController.navigate(ROUTE_GAME)
                                            }
                                        },
                                        onOpenFriends = { navigateTab(ROUTE_FRIENDS) },
                                        onUpgradeAccount = { showUpgradeAccountDialog = true }
                                    )
                                }
                            }
                            composable(ROUTE_ROOM_LOBBY) { backStackEntry ->
                                if (isLocalOnlyGuest) {
                                    CloudSignInRequiredGate(
                                        featureTitle = "Multiplayer Room Lobby",
                                        featureSubtitle = "Sign in with Google to enter live room lobbies.",
                                        profile = profile,
                                        onSignInWithGoogle = { showUpgradeAccountDialog = true },
                                        onPlayBotsOffline = {
                                            navController.navigate(ROUTE_MATCHMAKING_BOT) {
                                                popUpTo(ROUTE_ROOM_LOBBY) { inclusive = true }
                                            }
                                        },
                                        onBack = { navController.popBackStack() }
                                    )
                                } else {
                                    val roomId = backStackEntry.arguments?.getString("roomId").orEmpty()
                                    val roomFlow = remember(roomId) { mainViewModel.observeMatchRoom(roomId) }
                                    val messagesFlow = remember(roomId) { mainViewModel.observeRoomMessages(roomId) }
                                    RoomLobbyScreen(
                                        roomId = roomId,
                                        profile = profile,
                                        roomFlow = roomFlow,
                                        messagesFlow = messagesFlow,
                                        friends = friends,
                                        mutedUids = mutedChatUids,
                                        onToggleReady = { id -> mainViewModel.toggleRoomReady(id) },
                                        onUpdateSettings = { id, name, vis, maxP, stake, variant, turnSec ->
                                            mainViewModel.updateRoomLobbySettings(id, name, vis, maxP, stake, variant, turnSec)
                                        },
                                        onSetLocked = { id, locked -> mainViewModel.setRoomLocked(id, locked) },
                                        onKickPlayer = { id, uid -> mainViewModel.kickRoomPlayer(id, uid) },
                                        onTransferHost = { id, uid -> mainViewModel.transferRoomHost(id, uid) },
                                        onInviteFriend = { friend, room -> mainViewModel.inviteFriendToSpecificRoom(friend, room) },
                                        onSendChat = { id, text, type -> mainViewModel.sendRoomChatMessage(id, text, type) },
                                        onToggleMute = { targetUid -> mainViewModel.toggleMuteChatUser(targetUid) },
                                        onReport = { cat, targetCode, desc -> mainViewModel.submitPlayerReport(cat, targetCode, desc) },
                                        onStartMatch = { id -> mainViewModel.startCustomLobbyMatch(id) },
                                        onCloseRoom = { id -> mainViewModel.closeCustomLobbyRoom(id) },
                                        onLeaveRoom = { id -> mainViewModel.leaveOrCancelOnlineRoom(id) },
                                        onEnterPlayingMatch = { cfg ->
                                            lastMatchConfig = cfg
                                            val rId = cfg.onlineRoomId
                                            if (rId != null) {
                                                matchViewModel.attachOnlineRoom(rId, cfg, profile)
                                                navController.navigate(ROUTE_GAME) {
                                                    popUpTo(ROUTE_ROOM_LOBBY) { inclusive = true }
                                                }
                                            }
                                        },
                                        onExitToHub = { navController.popBackStack() }
                                    )
                                }
                            }
                            composable(ROUTE_GAME) {
                                val activeRoomId = lastMatchConfig.onlineRoomId
                                val roomMessages = if (lastMatchConfig.isOnline && activeRoomId != null) {
                                    val flow = remember(activeRoomId) { mainViewModel.observeRoomMessages(activeRoomId) }
                                    flow.collectAsStateWithLifecycle(initialValue = emptyList()).value
                                } else {
                                    emptyList()
                                }
                                GameBoardScreen(
                                    profile = profile,
                                    matchViewModel = matchViewModel,
                                    onToggleSound = {
                                        mainViewModel.updateSettings(
                                            soundEnabled = !profile.soundEnabled,
                                            musicEnabled = profile.musicEnabled,
                                            hapticsEnabled = profile.hapticsEnabled,
                                            autoMoveEnabled = profile.autoMoveEnabled,
                                            boardSkin = profile.equippedBoardSkin,
                                            diceSkin = profile.equippedDiceSkin
                                        )
                                    },
                                    onMatchFinishedRecord = { won, stake, payout, captures, modeLabel ->
                                        mainViewModel.recordMatchOutcome(won, stake, payout, captures, modeLabel)
                                    },
                                    onExitToHome = {
                                        matchViewModel.stopAllLoops()
                                        navController.popBackStack(ROUTE_HOME, inclusive = false)
                                    },
                                    onPlayAgain = {
                                        if (!lastMatchConfig.isOnline) {
                                            matchViewModel.startBotMatch(lastMatchConfig, profile)
                                        } else {
                                            matchViewModel.stopAllLoops()
                                            val popped = navController.popBackStack(ROUTE_ROOM_HUB, inclusive = false) ||
                                                navController.popBackStack(ROUTE_MATCHMAKING_ONLINE, inclusive = false)
                                            if (!popped) {
                                                navController.popBackStack(ROUTE_HOME, inclusive = false)
                                            }
                                        }
                                    },
                                    roomMessages = roomMessages,
                                    mutedChatUids = mutedChatUids,
                                    onSendRoomChat = { id, text, type -> mainViewModel.sendRoomChatMessage(id, text, type) },
                                    onToggleMuteChat = { targetUid -> mainViewModel.toggleMuteChatUser(targetUid) },
                                    onReportRoomChat = { msg ->
                                        mainViewModel.submitPlayerReport(
                                            category = "CHAT",
                                            targetPlayerCode = msg.senderPlayerCode,
                                            description = "In-match chat report (${msg.senderName}): ${msg.text}"
                                        )
                                    }
                                )
                            }
                            composable(ROUTE_OWNER_PANEL) {
                                OwnerAdminPanelScreen(
                                    ownerProfile = profile,
                                    adminViewModel = ownerAdminViewModel,
                                    leaderboardEntries = leaderboard,
                                    onBack = { navController.popBackStack() },
                                    onLaunchPrivateTestMatch = { room ->
                                        val cfg = MatchConfig(
                                            isOnline = true,
                                            maxPlayers = room.maxPlayers,
                                            entryStake = 0,
                                            onlineRoomId = room.id,
                                            roomCode = room.roomCode,
                                            isTestMatch = true
                                        )
                                        lastMatchConfig = cfg
                                        matchViewModel.attachOnlineRoom(room.id, cfg, profile)
                                        navController.navigate(ROUTE_GAME)
                                    }
                                )
                            }
                        }
                    }
                }
                RewardBurstOverlay(
                    triggerKey = rewardBurstKey,
                    isDiamond = lastBurstIsDiamond,
                    modifier = Modifier.fillMaxSize()
                )
                if (showUpgradeAccountDialog && profile.isGuestAccount) {
                    UpgradeAccountDialog(
                        profile = profile,
                        onDismiss = { showUpgradeAccountDialog = false },
                        onUpgradeSuccess = { accountType, linkedEmail ->
                            mainViewModel.upgradeAccountType(accountType, linkedEmail)
                            showUpgradeAccountDialog = false
                        }
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun SuspendedAccountScreen(
    playerCode: String,
    reason: String,
    onSignOut: () -> Unit
) {
    RoyalBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                borderColor = DangerRed
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Ultra3DIcon(
                        glyph = Ultra3DGlyph.WARNING,
                        accentColor = DangerRed,
                        modifier = Modifier.size(60.dp)
                    )
                    Text(
                        text = "Account Suspended",
                        style = MaterialTheme.typography.headlineMedium,
                        color = DangerRed
                    )
                    Text(
                        text = "Player ID: $playerCode",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldBright
                    )
                    Text(
                        text = reason.ifBlank { "This account has been suspended by an administrator." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Dimensional3DButton(
                        text = "Sign Out",
                        onClick = onSignOut,
                        topColor = DangerRed,
                        bottomColor = DangerDeep,
                        lipColor = Color(0xFF5C0A0A),
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "suspended_sign_out_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun MaintenanceModeScreen(
    serverStatus: String,
    onSignOut: () -> Unit
) {
    RoyalBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                borderColor = GoldPrimary
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Ultra3DIcon(
                        glyph = Ultra3DGlyph.SETTINGS,
                        accentColor = GoldBright,
                        modifier = Modifier.size(60.dp)
                    )
                    Text(
                        text = "Scheduled Maintenance",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GoldBright
                    )
                    Text(
                        text = "Server Status: $serverStatus",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldBright
                    )
                    Text(
                        text = "123 LUDO servers are undergoing live upgrades to improve matchmaking and fairness. Please check back shortly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Dimensional3DButton(
                        text = "Sign Out",
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "maintenance_sign_out_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun CloudSignInRequiredGate(
    featureTitle: String,
    featureSubtitle: String,
    profile: UserProfile,
    onSignInWithGoogle: () -> Unit,
    onPlayBotsOffline: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp),
            borderColor = GoldPrimary
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Ultra3DIcon(
                    glyph = Ultra3DGlyph.TROPHY,
                    accentColor = GoldBright,
                    animated = true,
                    modifier = Modifier.size(54.dp)
                )
                Text(
                    text = featureTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = GoldBright
                )
                Text(
                    text = featureSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Local Guest (${profile.playerCode}) • ${profile.coins} Coins • ${profile.diamonds} Gems",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldBright
                )
                Dimensional3DButton(
                    text = "Sign in with Google",
                    onClick = onSignInWithGoogle,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "gate_google_signin_button"
                )
                Dimensional3DButton(
                    text = "Play Smart Bots (Offline)",
                    onClick = onPlayBotsOffline,
                    topColor = Color(0xFF1F9E5A),
                    bottomColor = Color(0xFF0E6838),
                    lipColor = Color(0xFF083E21),
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "gate_play_bots_button"
                )
                androidx.compose.material3.TextButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("gate_back_button")
                ) {
                    Text("Back to Lobby", color = TextSecondary)
                }
            }
        }
    }
}

