package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.automation.HandoffNotifier
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthViewModel
import com.example.ui.conversations.ConversationDetailScreen
import com.example.ui.conversations.ConversationsScreen
import com.example.ui.conversations.ConversationsViewModel
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.logs.LogsScreen
import com.example.ui.logs.LogsViewModel
import com.example.ui.navigation.Screen
import com.example.ui.rules.RuleEditScreen
import com.example.ui.rules.RulesScreen
import com.example.ui.rules.RulesViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.simulator.SimulatorScreen
import com.example.ui.simulator.SimulatorViewModel
import com.example.ui.web.AutoReplyWebScreen
import com.example.ui.web.AutoReplyWebViewModel
import com.example.ui.multidevice.MultiDeviceScreen
import com.example.ui.multidevice.MultiDeviceViewModel
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private val dashboardViewModel by viewModels<DashboardViewModel>()
    private val rulesViewModel by viewModels<RulesViewModel>()
    private val conversationsViewModel by viewModels<ConversationsViewModel>()
    private val logsViewModel by viewModels<LogsViewModel>()
    private val simulatorViewModel by viewModels<SimulatorViewModel>()
    private val autoReplyWebViewModel by viewModels<AutoReplyWebViewModel>()
    private val multiDeviceViewModel by viewModels<MultiDeviceViewModel>()
    private val settingsViewModel by viewModels<SettingsViewModel>()
    private val authViewModel by viewModels<AuthViewModel>()

    private var pendingHandoffConversationId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        pendingHandoffConversationId = intent?.getStringExtra(HandoffNotifier.EXTRA_HANDOFF_CONVERSATION_ID)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                MainAppContent(
                    dashboardViewModel = dashboardViewModel,
                    rulesViewModel = rulesViewModel,
                    conversationsViewModel = conversationsViewModel,
                    logsViewModel = logsViewModel,
                    simulatorViewModel = simulatorViewModel,
                    autoReplyWebViewModel = autoReplyWebViewModel,
                    multiDeviceViewModel = multiDeviceViewModel,
                    settingsViewModel = settingsViewModel,
                    authViewModel = authViewModel,
                    pendingHandoffConversationId = pendingHandoffConversationId,
                    onConsumePendingHandoff = { pendingHandoffConversationId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val convId = intent.getStringExtra(HandoffNotifier.EXTRA_HANDOFF_CONVERSATION_ID)
        if (!convId.isNullOrBlank()) {
            pendingHandoffConversationId = convId
        }
    }
}

@Composable
fun MainAppContent(
    dashboardViewModel: DashboardViewModel,
    rulesViewModel: RulesViewModel,
    conversationsViewModel: ConversationsViewModel,
    logsViewModel: LogsViewModel,
    simulatorViewModel: SimulatorViewModel,
    autoReplyWebViewModel: AutoReplyWebViewModel,
    multiDeviceViewModel: MultiDeviceViewModel,
    settingsViewModel: SettingsViewModel,
    authViewModel: AuthViewModel,
    pendingHandoffConversationId: String? = null,
    onConsumePendingHandoff: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    // Request POST_NOTIFICATIONS permission on Android 13+
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionStatus = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permissionStatus != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val isLoggedIn by authViewModel.isLoggedIn.collectAsStateWithLifecycle()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Redirect to Auth if not logged in (apenas quando não estiver na Splash)
    LaunchedEffect(isLoggedIn, currentRoute) {
        if (!isLoggedIn && currentRoute != null && currentRoute != Screen.Splash.route && currentRoute != Screen.Auth.route) {
            navController.navigate(Screen.Auth.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Abre a conversa transferida quando o usuário toca na notificação de atendimento humano
    LaunchedEffect(pendingHandoffConversationId, isLoggedIn, currentRoute) {
        val targetConvId = pendingHandoffConversationId
        if (!targetConvId.isNullOrBlank() &&
            isLoggedIn &&
            currentRoute != null &&
            currentRoute != Screen.Splash.route &&
            currentRoute != Screen.Auth.route
        ) {
            onConsumePendingHandoff()
            navController.navigate(Screen.ConversationDetail.createRoute(targetConvId)) {
                launchSingleTop = true
            }
        }
    }

    val showBottomBar = Screen.bottomNavItems.any { it.route == currentRoute } && isLoggedIn

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                BottomNavigationBar(
                    navController = navController,
                    currentRoute = currentRoute
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Splash.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            composable(Screen.Splash.route) {
                SplashScreen(
                    authViewModel = authViewModel,
                    onAuthChecked = { isUserLoggedIn ->
                        val targetRoute = if (isUserLoggedIn) Screen.Dashboard.route else Screen.Auth.route
                        navController.navigate(targetRoute) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Auth.route) {
                AuthScreen(
                    viewModel = authViewModel,
                    onAuthSuccess = {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.Auth.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    viewModel = dashboardViewModel,
                    onNavigateToRules = {
                        navController.navigate(Screen.Rules.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToConversations = {
                        navController.navigate(Screen.Conversations.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToLogs = {
                        navController.navigate(Screen.Logs.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onNavigateToSimulator = {
                        navController.navigate(Screen.Simulator.route)
                    },
                    onNavigateToAutoReplyWeb = {
                        navController.navigate(Screen.AutoReplyWeb.route)
                    },
                    onNavigateToMultiDevice = {
                        navController.navigate(Screen.MultiDevice.route)
                    },
                    onNavigateToSettings = {
                        navController.navigate(Screen.Settings.route)
                    },
                    onNavigateToAuth = {
                        navController.navigate(Screen.Auth.route)
                    }
                )
            }

            composable(Screen.Rules.route) {
                RulesScreen(
                    viewModel = rulesViewModel,
                    onNavigateToNewRule = {
                        navController.navigate(Screen.RuleEdit.createRoute(-1L))
                    },
                    onNavigateToEditRule = { ruleId ->
                        navController.navigate(Screen.RuleEdit.createRoute(ruleId))
                    }
                )
            }

            composable(
                route = Screen.RuleEdit.route,
                arguments = listOf(navArgument("ruleId") { type = NavType.LongType })
            ) { backStackEntry ->
                val ruleId = backStackEntry.arguments?.getLong("ruleId") ?: -1L
                RuleEditScreen(
                    ruleId = ruleId,
                    viewModel = rulesViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Conversations.route) {
                ConversationsScreen(
                    viewModel = conversationsViewModel,
                    onNavigateToConversation = { conversationId ->
                        navController.navigate(Screen.ConversationDetail.createRoute(conversationId))
                    }
                )
            }

            composable(
                route = Screen.ConversationDetail.route,
                arguments = listOf(navArgument("conversationId") { type = NavType.StringType })
            ) { backStackEntry ->
                val conversationId = backStackEntry.arguments?.getString("conversationId") ?: ""
                ConversationDetailScreen(
                    conversationId = conversationId,
                    viewModel = conversationsViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Logs.route) {
                LogsScreen(viewModel = logsViewModel)
            }

            composable(Screen.Simulator.route) {
                SimulatorScreen(
                    viewModel = simulatorViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.AutoReplyWeb.route) {
                AutoReplyWebScreen(
                    viewModel = autoReplyWebViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.MultiDevice.route) {
                MultiDeviceScreen(
                    viewModel = multiDeviceViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Settings.route) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onNavigateToAutoReplyWeb = {
                        navController.navigate(Screen.AutoReplyWeb.route)
                    },
                    onNavigateToMultiDevice = {
                        navController.navigate(Screen.MultiDevice.route)
                    },
                    onNavigateToAuth = {
                        navController.navigate(Screen.Auth.route)
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
fun BottomNavigationBar(
    navController: NavHostController,
    currentRoute: String?
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Screen.bottomNavItems.forEach { screen ->
            val isSelected = currentRoute == screen.route
            NavigationBarItem(
                selected = isSelected,
                onClick = {
                    if (currentRoute != screen.route) {
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    screen.icon?.let { icon ->
                        Icon(imageVector = icon, contentDescription = screen.title)
                    }
                },
                label = {
                    Text(
                        text = screen.title,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                ),
                modifier = Modifier.testTag("nav_item_${screen.route}")
            )
        }
    }
}
