package com.example

import android.os.Bundle
import android.content.Intent
import com.example.aiconnect.IncomingShare
import com.example.ui.screens.AiIncomingShareDialog
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.toRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.MarketingAiService
import com.example.data.DukaanRepository
import com.example.firebase.configureAppCheck
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.AppTourScreen
import com.example.data.PreviewRepository
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.example.ui.screens.PlansScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.PosterScreen
import com.example.ui.screens.SavedPostsScreen
import com.example.ui.screens.ShopProfileScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.WorkspaceScreen
import com.example.ui.theme.DukaanPostTheme
import com.example.viewmodel.DukaanViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.collectLatest

@Serializable
data object HomeRoute

@Serializable
data object PlansRoute

@Serializable
data object StudioRoute

@Serializable
data object PosterRoute

@Serializable
data object SavedRoute

@Serializable
data class WorkspaceRoute(val tab: String = "Drafts")

@Serializable
data object ShopRoute

private data class NavTab<T : Any>(
    val route: T,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_TABS = listOf(
    NavTab(HomeRoute, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavTab(StudioRoute, R.string.nav_studio, Icons.Rounded.TipsAndUpdates, Icons.Outlined.TipsAndUpdates, "nav_studio"),
    NavTab(PosterRoute, R.string.nav_poster, Icons.Rounded.Brush, Icons.Outlined.Brush, "nav_poster"),
    NavTab(SavedRoute, R.string.nav_saved, Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks, "nav_saved"),
    NavTab(ShopRoute, R.string.nav_shop, Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_shop")
)

class MainActivity : ComponentActivity() {
    private val incoming = MutableStateFlow<IncomingShare?>(null)
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Keep the activity's original launch identity intact (including after a warm share).
        // The current share is stored separately and survives a configuration change.
        IncomingShare.from(intent)?.let { incoming.value=it }
    }
    private fun clearIncoming() { incoming.value=null }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        incoming.value?.let { pending ->
            outState.putStringArrayList("pending_ai_images", ArrayList(pending.images.map { it.toString() }))
            outState.putString("pending_ai_text",pending.text)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incoming.value=if(savedInstanceState==null) IncomingShare.from(intent) else {
            val images=savedInstanceState.getStringArrayList("pending_ai_images").orEmpty().map(android.net.Uri::parse).filter { it.scheme=="content" }.take(com.example.aiconnect.MAX_AI_GALLERY)
            val text=savedInstanceState.getString("pending_ai_text").orEmpty().take(com.example.aiconnect.MAX_AI_IMPORT)
            if(images.isNotEmpty() || text.isNotBlank()) IncomingShare(images,text) else null
        }

        // Configure App Check with launch intent before any UI or Firebase operations
        if (!BuildConfig.OFFLINE_PREVIEW) configureAppCheck(this)

        enableEdgeToEdge()
        setContent {
            DukaanPostTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DukaanPostEntry(incoming, ::clearIncoming)
                }
            }
        }
    }
}

@Composable
private fun DukaanPostEntry(incoming:MutableStateFlow<IncomingShare?>, onConsumed:()->Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dukaanpost_onboarding", android.content.Context.MODE_PRIVATE) }
    var hasSeen by rememberSaveable { mutableStateOf(prefs.getBoolean("tour_seen_v1", false)) }
    var showTour by rememberSaveable { mutableStateOf(!hasSeen) }
    fun finishTour() {
        prefs.edit().putBoolean("tour_seen_v1", true).apply()
        hasSeen = true
        showTour = false
    }
    if (!hasSeen) {
        AppTourScreen(onFinish = { finishTour() })
    } else {
        if (BuildConfig.OFFLINE_PREVIEW) AuthenticatedDukaanShell(currentUserId = "offline-preview", onTour = { showTour = true },incoming=incoming,onConsumed=onConsumed)
        else DukaanPostApp(onTour = { showTour = true },incoming=incoming,onConsumed=onConsumed)
        if (showTour) {
            Dialog(onDismissRequest = { finishTour() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppTourScreen(onFinish = { finishTour() }, embedded = true)
                }
            }
        }
    }
}

@Composable
fun DukaanPostApp(onTour: () -> Unit, incoming:MutableStateFlow<IncomingShare?>, onConsumed:()->Unit) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedDukaanShell(currentUserId = uid, onTour = onTour,incoming=incoming,onConsumed=onConsumed)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedDukaanShell(currentUserId: String, onTour: () -> Unit, incoming:MutableStateFlow<IncomingShare?>, onConsumed:()->Unit) {
    val dukaanViewModel: DukaanViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                DukaanViewModel(
                    repository = if (BuildConfig.OFFLINE_PREVIEW) PreviewRepository(app) else DukaanRepository(FirebaseFirestore.getInstance(databaseId)),
                    aiService = if (BuildConfig.OFFLINE_PREVIEW) null else MarketingAiService(),
                    currentUserId = currentUserId,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    var showShopSuccess by remember { mutableStateOf(false) }
    if (showShopSuccess) AlertDialog(onDismissRequest = { showShopSuccess = false },
        title = { Text("✓ Shop saved successfully") }, text = { Text("Your shop details are ready. Start creating your next campaign.") },
        confirmButton = { TextButton({ showShopSuccess = false }) { Text("Continue") } })
    LaunchedEffect(dukaanViewModel) {
        dukaanViewModel.actionMessage.collectLatest { msg ->
            if (msg == "Shop profile saved successfully!") showShopSuccess = true else snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openEditor() {
        navController.navigate(StudioRoute) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = false }
            launchSingleTop = true
            restoreState = false
        }
    }

    val shared by incoming.collectAsStateWithLifecycle()
    val aiConnectConfig by dukaanViewModel.aiConfig.collectAsStateWithLifecycle()
    shared?.let { item ->
        if(aiConnectConfig.enabled) AiIncomingShareDialog(dukaanViewModel,item,onConsumed,{ openEditor(); onConsumed() })
        else AlertDialog(onDismissRequest=onConsumed,title={Text("AI Connect unavailable")},text={Text("Import is currently disabled by the owner. Nothing was saved.")},confirmButton={TextButton(onConsumed){Text("Close")}})
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,

            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = MaterialTheme.colorScheme.primary, shape = androidx.compose.foundation.shape.RoundedCornerShape(9.dp)) {
                                Image(painterResource(R.drawable.ic_dukaan_mark), null, Modifier.padding(4.dp).size(24.dp))
                            }
                            Text(if (BuildConfig.OFFLINE_PREVIEW) "DukaanPost • Preview" else stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    actions = {
                        IconButton(onClick = onTour) {
                            Icon(Icons.Outlined.HelpOutline, contentDescription = "App tour")
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        NAV_TABS.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        NAV_TABS.forEach { tab ->
                            val selected = currentDestination?.hasRoute(tab.route::class) == true
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(Modifier.weight(1f).fillMaxSize()) {
                    SnackbarHost(hostState = snackbarHostState, modifier = Modifier.fillMaxWidth())
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                    composable<HomeRoute> {
                        HomeScreen(dukaanViewModel,
                            onCreate = { navigateTopLevel(StudioRoute) },
                            onPoster = { navigateTopLevel(PosterRoute) },
                            onSaved = { navigateTopLevel(SavedRoute) },
                            onShop = { navigateTopLevel(ShopRoute) },
                            onPlans = { navController.navigate(PlansRoute) },
                            onWorkspace = { tab -> navController.navigate(WorkspaceRoute(tab)) })
                    }
                    composable<PlansRoute> {
                        PlansScreen(currentUserId, onBack = { navController.popBackStack() })
                    }
                    composable<StudioRoute> {
                        StudioScreen(
                            viewModel = dukaanViewModel,
                            onOpenPoster = { navigateTopLevel(PosterRoute) },
                            onOpenShopProfile = { navigateTopLevel(ShopRoute) },
                            onOpenWorkspace = { navController.navigate(WorkspaceRoute()) },
                            onOpenCalendar = { navController.navigate(WorkspaceRoute("Calendar")) }
                        )
                    }
                    composable<PosterRoute> {
                        PosterScreen(
                            viewModel = dukaanViewModel,
                            onNavigateToStudio = { navigateTopLevel(StudioRoute) }
                        )
                    }
                    composable<SavedRoute> {
                        SavedPostsScreen(
                            viewModel = dukaanViewModel,
                            onOpenInPoster = { post ->
                                dukaanViewModel.loadPostIntoPoster(post)
                                navigateTopLevel(PosterRoute)
                            },
                            onNavigateToStudio = { navigateTopLevel(StudioRoute) }
                        )
                    }
                    composable<WorkspaceRoute> { entry ->
                        WorkspaceScreen(dukaanViewModel, entry.toRoute<WorkspaceRoute>().tab,
                            onEditor = { openEditor() },
                            onShop = { navigateTopLevel(ShopRoute) },
                            onBack = { navController.popBackStack() })
                    }
                    composable<ShopRoute> {
                        ShopProfileScreen(viewModel = dukaanViewModel, onSaved = {
                            if (navController.currentDestination?.hasRoute<ShopRoute>() == true) navigateTopLevel(HomeRoute)
                        })
                    }
                    }
                }
            }
        }
    }
}

