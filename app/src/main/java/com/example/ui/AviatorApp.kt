package com.example.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.AviatorDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.TelemetryRepository
import com.example.data.remote.ADMIN_EMAIL
import com.example.data.remote.VipRepository
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutUser
import com.example.ui.components.MethodologyDialog
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.OfflineGateScreen
import com.example.ui.screens.RadarPredictorScreen
import com.example.ui.screens.StrategyCalculatorScreen
import com.example.ui.screens.VipAccessScreen
import com.example.ui.theme.LocalCockpitColors
import com.example.ui.viewmodel.AviatorViewModel
import com.example.ui.viewmodel.ConnectivityViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

const val ROUTE_RADAR = "radar"
const val ROUTE_ANALYTICS = "analytics"
const val ROUTE_STRATEGY = "strategy"
const val ROUTE_VIP = "vip"

private enum class AviatorDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    RADAR(
        route = ROUTE_RADAR,
        labelRes = R.string.nav_radar,
        selectedIcon = Icons.Filled.FlightTakeoff,
        unselectedIcon = Icons.Outlined.FlightTakeoff
    ),
    ANALYTICS(
        route = ROUTE_ANALYTICS,
        labelRes = R.string.nav_analytics,
        selectedIcon = Icons.Filled.Analytics,
        unselectedIcon = Icons.Outlined.Analytics
    ),
    STRATEGY(
        route = ROUTE_STRATEGY,
        labelRes = R.string.nav_strategy,
        selectedIcon = Icons.Filled.Calculate,
        unselectedIcon = Icons.Outlined.Calculate
    ),
    VIP(
        route = ROUTE_VIP,
        labelRes = R.string.nav_vip,
        selectedIcon = Icons.Filled.WorkspacePremium,
        unselectedIcon = Icons.Outlined.WorkspacePremium
    )
}

@Composable
fun AviatorApp(
    connectivityViewModel: ConnectivityViewModel = viewModel()
) {
    val onlineStatus by connectivityViewModel.onlineStatus.collectAsStateWithLifecycle()
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    if (!onlineStatus.isOnline) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            OfflineGateScreen(
                onlineStatus = onlineStatus,
                onRetry = connectivityViewModel::retryOnlineCheck,
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        // Direct Owner access without requiring sign-in; zero Firestore queries run while unauthenticated
        key("owner_direct") {
            AviatorShell(
                user = null,
                connectivityViewModel = connectivityViewModel
            )
        }
    } else if (!signedInUser.isEmailVerified || signedInUser.email != ADMIN_EMAIL) {
        // Block any other Google account from accessing the owner's app
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            OwnerRestrictedScreen(
                signedInEmail = signedInUser.email.orEmpty(),
                modifier = Modifier.padding(innerPadding)
            )
        }
    } else {
        key(signedInUser.uid) {
            AviatorShell(
                user = signedInUser,
                connectivityViewModel = connectivityViewModel
            )
        }
    }
}

@Composable
private fun OwnerRestrictedScreen(
    signedInEmail: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val cockpitColors = LocalCockpitColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, cockpitColors.flightTrail.copy(alpha = 0.55f)),
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .testTag("owner_restricted_card")
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = cockpitColors.flightTrail,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "Owner Access Only",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Signed in as $signedInEmail. This app is restricted exclusively to owner $ADMIN_EMAIL.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { signOutUser(credentialManager, scope) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("restricted_sign_out_button")
                ) {
                    Text("Sign Out & Return to Owner Mode")
                }
            }
        }
    }
}

@Composable
private fun AviatorShell(
    user: FirebaseUser?,
    connectivityViewModel: ConnectivityViewModel
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val telemetryRepository = remember(appContext) {
        TelemetryRepository(AviatorDatabase.getInstance(appContext).roundRecordDao())
    }
    val preferencesRepository = remember(appContext) {
        PreferencesRepository(appContext)
    }
    val vipRepository = remember(appContext, user?.uid) {
        if (user != null) VipRepository(appContext) else null
    }

    val ownerEmail = user?.email ?: ADMIN_EMAIL
    val ownerName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Owner"
    val vmKey = user?.uid ?: "owner_direct"

    val viewModel: AviatorViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                AviatorViewModel(
                    telemetryRepository = telemetryRepository,
                    preferencesRepository = preferencesRepository,
                    vipRepository = vipRepository,
                    currentUserId = user?.uid.orEmpty(),
                    currentUserEmail = ownerEmail,
                    currentUserName = ownerName,
                    isAdminUser = true,
                    onlineStatusFlow = connectivityViewModel.onlineStatus
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (uiState.showMethodologyDialog) {
        MethodologyDialog(onDismiss = { viewModel.setShowMethodologyDialog(false) })
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        AviatorDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(text = stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AviatorDestination.entries.forEach { dest ->
                            val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(text = stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                                    selectedTextColor = MaterialTheme.colorScheme.secondary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_RADAR,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable(ROUTE_RADAR) {
                        RadarPredictorScreen(
                            uiState = uiState,
                            onSelectRiskProfile = viewModel::selectRiskProfile,
                            onRefreshSignal = viewModel::refreshSignal,
                            onToggleLivePulse = viewModel::toggleLivePulse,
                            onToggleFlight = viewModel::toggleSimulatedFlight,
                            onMultiplierInputChange = viewModel::updateMultiplierInput,
                            onLogMultiplier = viewModel::logObservedMultiplier,
                            onSimulateBatch = { viewModel.simulateBatch(10) },
                            onOpenMethodology = { viewModel.setShowMethodologyDialog(true) },
                            onNavigateToVip = { navigateTo(ROUTE_VIP) }
                        )
                    }
                    composable(ROUTE_ANALYTICS) {
                        AnalyticsScreen(
                            uiState = uiState,
                            onSimulateBatch = { viewModel.simulateBatch(10) },
                            onToggleLiveStream = viewModel::toggleAnalyticsLiveStream,
                            onSelectWindow = viewModel::selectAnalyticsWindow,
                            onSelectSourceFilter = viewModel::selectAnalyticsSourceFilter,
                            onDeleteRound = viewModel::deleteRound,
                            onClearAll = viewModel::clearAllRounds,
                            onNavigateToVip = { navigateTo(ROUTE_VIP) }
                        )
                    }
                    composable(ROUTE_STRATEGY) {
                        StrategyCalculatorScreen(
                            uiState = uiState,
                            onUpdateStrategy = viewModel::updateStrategySettings,
                            onRunMonteCarlo = viewModel::runMonteCarloTest,
                            onServerSeedChange = viewModel::updateServerSeed,
                            onClientSeedChange = viewModel::updateClientSeed,
                            onLoadSampleSeeds = viewModel::loadSampleSeeds,
                            onVerifySeeds = viewModel::verifyCurrentSeeds,
                            onNavigateToVip = { navigateTo(ROUTE_VIP) }
                        )
                    }
                    composable(ROUTE_VIP) {
                        VipAccessScreen(
                            uiState = uiState,
                            onApproveRequest = viewModel::approveVipRequest,
                            onRejectRequest = viewModel::rejectVipRequest,
                            onSaveAdminPaymentConfig = viewModel::saveAdminPaymentConfig,
                            onSignOut = { signOutUser(credentialManager, scope) }
                        )
                    }
                }
            }
        }
    }
}
