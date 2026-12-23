package com.example

import com.example.ui.theme.kw
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.auth.LoginScreen
import com.example.ui.billing.NewBillScreen
import com.example.ui.bills.BillsScreen
import com.example.ui.cashbook.CashbookScreen
import com.example.ui.collections.CollectionsScreen
import com.example.ui.estimate.CalculatorViewModel
import com.example.ui.estimate.EstimateCalculatorScreen
import com.example.ui.home.HomeScreen
import com.example.ui.inventory.InventoryScreen
import com.example.ui.ledger.CustomerDetailScreen
import com.example.ui.ledger.CustomersScreen
import com.example.ui.ledger.LedgerScreen
import com.example.ui.navigation.Screen
import com.example.ui.onboarding.FirstTimeSetupWizardScreen
import com.example.ui.onboarding.OnboardingPreferences
import com.example.ui.onboarding.QuickStartDestination
import com.example.ui.onboarding.WelcomeTourScreen
import com.example.ui.purchases.PurchasesScreen
import com.example.ui.rates.DailyRatesScreen
import com.example.ui.reports.ReportsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.staff.StaffManagementScreen
import com.example.ui.theme.CGreen
import com.example.ui.theme.CGreenContainer
import com.example.ui.theme.FlatDarkBg
import com.example.ui.theme.FlatDarkBorder
import com.example.ui.theme.FlatTextMuted
import com.example.ui.theme.FlatTextPrimary
import com.example.ui.theme.MyApplicationTheme
import android.view.WindowManager
import com.example.security.AppSecurityLogic
import com.example.security.AppSecurityPreferences
import com.example.security.SensitiveArea
import com.example.ui.security.AppOpeningLockScreen
import com.example.ui.security.SensitiveAreaLockGate
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionState
import com.example.util.ProvideAppLanguage
import com.example.util.tr

class MainActivity : FragmentActivity() {
    private val pendingNotificationCustomerIdState = mutableStateOf<String?>(null)

    private fun captureNotificationCustomerId(intent: Intent?) {
        val custId = intent?.getStringExtra(com.example.reminder.PromiseReminderReceiver.EXTRA_CUSTOMER_ID)?.trim()
        if (!custId.isNullOrBlank()) {
            pendingNotificationCustomerIdState.value = custId
            intent.removeExtra(com.example.reminder.PromiseReminderReceiver.EXTRA_CUSTOMER_ID)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureNotificationCustomerId(intent)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        captureNotificationCustomerId(intent)
        com.example.upi.UpiDevicePrefs.cleanupOldQrCacheFiles(this)
        com.example.ui.settings.SettingsExtraPrefsStore.syncDisplayState(this)
        enableEdgeToEdge()

        setContent {
            val mainViewModel: MainViewModel = viewModel()
            val calculatorViewModel: CalculatorViewModel = viewModel()
            val repository = mainViewModel.repository
            val settings by mainViewModel.settings.collectAsState()
            val sessionState by mainViewModel.sessionState.collectAsState()
            val activeUser = (sessionState as? SessionState.SignedIn)?.user
            val securityPrefs = remember { AppSecurityPreferences.getInstance(this@MainActivity) }
            val securityConfig by securityPrefs.configFlow.collectAsState()
            val isAppUnlocked by KhataWiseApp.isAppUnlocked.collectAsState()

            // Dynamically block screenshots and hide app content in Recent Apps when enabled
            DisposableEffect(securityConfig.blockScreenshots) {
                if (securityConfig.blockScreenshots) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose { }
            }

            val isDarkTheme = when (settings?.themeMode) {
                "DARK" -> true
                "SYSTEM" -> isSystemInDarkTheme()
                else -> false
            }
            // Keep status/navigation bar icons readable for the in-app theme (not just the system theme).
            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { isDarkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.argb(0xE6, 0xFF, 0xFF, 0xFF),
                        android.graphics.Color.argb(0xE6, 0x0F, 0x17, 0x20)
                    ) { isDarkTheme }
                )
                // Window background follows the in-app theme too (no light/dark flash behind the UI).
                window.setBackgroundDrawable(
                    android.graphics.drawable.ColorDrawable(
                        if (isDarkTheme) android.graphics.Color.rgb(0x0F, 0x17, 0x20)
                        else android.graphics.Color.rgb(0xF6, 0xF8, 0xFB)
                    )
                )
                onDispose { }
            }
            val languageCode = settings?.language ?: "en"
            val textSizeMode by com.example.ui.settings.SettingsExtraPrefsStore.textSizeModeFlow.collectAsState()
            val baseDensity = androidx.compose.ui.platform.LocalDensity.current
            val scaledDensity = remember(baseDensity, textSizeMode) {
                androidx.compose.ui.unit.Density(
                    density = baseDensity.density,
                    fontScale = baseDensity.fontScale * com.example.ui.settings.SettingsExtraPrefsStore.fontScaleForMode(textSizeMode)
                )
            }

            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides scaledDensity
            ) {
            ProvideAppLanguage(languageCode = languageCode) {
                MyApplicationTheme(darkTheme = isDarkTheme) {
                    var showSetupManually by remember { mutableStateOf(false) }
                    var showFirstTimeWizard by remember { mutableStateOf(false) }
                    var firstTimeWizardInitialStep by remember { mutableStateOf(1) }
                    var isFreshShopRegistrationFlow by remember { mutableStateOf(false) }
                    var showWelcomeTour by remember { mutableStateOf(false) }
                    var pendingQuickStartRoute by remember { mutableStateOf<String?>(null) }
                    var pendingNewBillCustomerId by remember { mutableStateOf<String?>(null) }
                    var pendingInventoryBillLines by remember { mutableStateOf<List<com.example.ui.billing.BillCartLine>>(emptyList()) }
                    var lastSignedInUserId by remember { mutableStateOf<String?>(null) }
                    val activityScope = rememberCoroutineScope()

                    LaunchedEffect(activeUser?.id) {
                        val currentId = activeUser?.id
                        if (currentId == null) {
                            calculatorViewModel.resetForNewSession()
                            pendingQuickStartRoute = null
                            pendingNewBillCustomerId = null
                            pendingInventoryBillLines = emptyList()
                            showWelcomeTour = false
                        } else if (lastSignedInUserId != null && lastSignedInUserId != currentId) {
                            calculatorViewModel.resetForNewSession()
                            pendingQuickStartRoute = null
                            pendingNewBillCustomerId = null
                            pendingInventoryBillLines = emptyList()
                            showWelcomeTour = false
                        }
                        lastSignedInUserId = currentId
                    }

                    val requiresAppUnlock = activeUser != null &&
                        !showSetupManually &&
                        AppSecurityLogic.shouldRequireAppUnlock(securityConfig, isAppUnlocked)

                    if (sessionState is SessionState.Loading) {
                        // Hold a clean themed surface until the persisted local session loads (no Login UI flash)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(com.example.ui.theme.KwBg)
                        )
                    } else if (activeUser == null || showSetupManually) {
                        BackHandler(enabled = showSetupManually) {
                            showSetupManually = false
                        }
                        LoginScreen(
                            repository = repository,
                            onLoginSuccess = { launchSetupWizard ->
                                KhataWiseApp.setAppUnlocked(true)
                                showSetupManually = false
                                if (launchSetupWizard) {
                                    calculatorViewModel.resetForNewSession()
                                    pendingQuickStartRoute = null
                                    pendingNewBillCustomerId = null
                                    pendingInventoryBillLines = emptyList()
                                    showWelcomeTour = false
                                    isFreshShopRegistrationFlow = true
                                    firstTimeWizardInitialStep = 1
                                    showFirstTimeWizard = true
                                } else {
                                    isFreshShopRegistrationFlow = false
                                    showFirstTimeWizard = false
                                }
                            },
                            onBack = if (activeUser != null && showSetupManually) {
                                { showSetupManually = false }
                            } else null
                        )
                    } else if (showWelcomeTour) {
                        WelcomeTourScreen(
                            upiId = settings?.shopUpiId?.ifBlank { "999999@upi" } ?: "999999@upi",
                            onFinishTour = {
                                showWelcomeTour = false
                                showFirstTimeWizard = false
                                isFreshShopRegistrationFlow = false
                            }
                        )
                    } else if (showFirstTimeWizard) {
                        FirstTimeSetupWizardScreen(
                            repository = repository,
                            currentUser = activeUser,
                            initialStep = firstTimeWizardInitialStep,
                            isFreshShopRegistration = isFreshShopRegistrationFlow,
                            onFinishSetup = { destination ->
                                showFirstTimeWizard = false
                                isFreshShopRegistrationFlow = false
                                pendingQuickStartRoute = when (destination) {
                                    QuickStartDestination.ADD_FIRST_ITEM -> Screen.Inventory.route
                                    QuickStartDestination.ADD_CUSTOMERS -> Screen.Customers.route
                                    QuickStartDestination.SET_TODAY_RATES -> Screen.DailyRates.route
                                    QuickStartDestination.INVITE_STAFF -> Screen.StaffManagement.route
                                    QuickStartDestination.HOME -> null
                                }
                            },
                            onLaunchTour = {
                                showFirstTimeWizard = false
                                isFreshShopRegistrationFlow = false
                                showWelcomeTour = true
                            },
                            onBackOrCancel = {
                                val wasFreshRegistration = isFreshShopRegistrationFlow
                                showFirstTimeWizard = false
                                isFreshShopRegistrationFlow = false
                                if (wasFreshRegistration) {
                                    // Return directly to the Fresh Admin Login shop choice screen
                                    activityScope.launch {
                                        repository.clearActiveUserSession()
                                    }
                                }
                            }
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                        val navController = rememberNavController()
                        val navBackStackEntry by navController.currentBackStackEntryAsState()
                        val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route
                        var openSettingsGstPending by remember { mutableStateOf(false) }
                        var pendingLedgerTab by remember { mutableStateOf<Int?>(null) }

                        androidx.compose.runtime.LaunchedEffect(pendingQuickStartRoute) {
                            val targetRoute = pendingQuickStartRoute
                            if (targetRoute != null) {
                                pendingQuickStartRoute = null
                                navController.navigate(targetRoute)
                            }
                        }

                        val pendingNotifCustomerId = pendingNotificationCustomerIdState.value
                        androidx.compose.runtime.LaunchedEffect(pendingNotifCustomerId, requiresAppUnlock) {
                            if (!pendingNotifCustomerId.isNullOrBlank() && !requiresAppUnlock) {
                                pendingNotificationCustomerIdState.value = null
                                navController.navigate(Screen.CustomerDetail.createRoute(pendingNotifCustomerId)) {
                                    launchSingleTop = true
                                }
                            }
                        }

                        val bottomNavItems = Screen.BottomNavScreens

                        val shouldShowTopBar = false

                        Scaffold(
                            containerColor = if (currentRoute == Screen.QuickQr.route && !isDarkTheme) {
                                androidx.compose.ui.graphics.Color(0xFFFDFEFE)
                            } else {
                                FlatDarkBg
                            },
                            contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
                            topBar = {
                                if (shouldShowTopBar) {
                                    TopAppBar(
                                        title = {
                                            Text(
                                                text = when (currentRoute) {
                                                    Screen.Purchases.route -> tr("Purchases & Hisab Kitab", "खरीद और हिसाब-किताब")
                                                    Screen.Reports.route -> tr("Reports, Profit & Insights", "रिपोर्ट, मुनाफा और विश्लेषण")
                                                    else -> "KhataWise"
                                                },
                                                fontWeight = FontWeight.Medium,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = FlatTextPrimary
                                            )
                                        },
                                        navigationIcon = {
                                            IconButton(
                                                onClick = { navController.popBackStack() },
                                                modifier = Modifier.testTag("top_back_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = "Back",
                                                    tint = FlatTextPrimary
                                                )
                                            }
                                        },
                                        actions = {
                                            if (currentRoute != Screen.Settings.route) {
                                                IconButton(
                                                    onClick = { navController.navigate(Screen.Settings.route) },
                                                    modifier = Modifier.testTag("top_settings_btn")
                                                ) {
                                                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = FlatTextMuted)
                                                }
                                            }
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = FlatDarkBg,
                                            titleContentColor = FlatTextPrimary
                                        )
                                    )
                                }
                            },
                            bottomBar = {
                                val showBottomBar = currentRoute in listOf(
                                    Screen.Home.route,
                                    Screen.Ledger.route,
                                    Screen.Estimate.route,
                                    Screen.Settings.route
                                )
                                if (showBottomBar) {
                                    val navBorderColor = FlatDarkBorder
                                    val navContainerColor = MaterialTheme.colorScheme.surface
                                    val selectedGreen = com.example.ui.theme.KwPrimary
                                    val selectedPillBg = com.example.ui.theme.KwPrimary.copy(alpha = 0.16f)
                                    val unselectedColor = com.example.ui.theme.KwTextSecondary
                                    NavigationBar(
                                        containerColor = navContainerColor,
                                        tonalElevation = 0.dp,
                                        windowInsets = NavigationBarDefaults.windowInsets,
                                        modifier = Modifier.drawBehind {
                                            drawLine(
                                                color = navBorderColor,
                                                start = Offset(0f, 0f),
                                                end = Offset(size.width, 0f),
                                                strokeWidth = 1.dp.toPx()
                                            )
                                        }
                                    ) {
                                        bottomNavItems.forEach { screen ->
                                            val localizedLabel = when (screen.route) {
                                                Screen.Home.route -> tr("Home", "होम")
                                                Screen.Ledger.route -> tr("Ledger", "खाता")
                                                Screen.Estimate.route -> tr("Calculator", "कैलकुलेटर")
                                                Screen.Settings.route -> tr("Settings", "सेटिंग्स")
                                                else -> screen.title
                                            }
                                            NavigationBarItem(
                                                selected = currentRoute == screen.route,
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
                                                    if (screen.icon != null) {
                                                        Icon(screen.icon, contentDescription = localizedLabel)
                                                    }
                                                },
                                                label = {
                                                    Text(
                                                        text = localizedLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = if (currentRoute == screen.route) FontWeight.Bold else FontWeight.Medium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = selectedGreen,
                                                    selectedTextColor = selectedGreen,
                                                    unselectedIconColor = unselectedColor,
                                                    unselectedTextColor = unselectedColor,
                                                    indicatorColor = selectedPillBg
                                                ),
                                                modifier = Modifier.testTag("nav_${screen.route}")
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                                    .consumeWindowInsets(innerPadding)
                                    .imePadding()
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = Screen.Home.route
                                ) {
                                    composable(Screen.Home.route) {
                                        HomeScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onNavigateToNewBill = { navController.navigate(Screen.NewBill.route) },
                                            onNavigateToSettings = { navController.navigate(Screen.Settings.route) },
                                            onNavigateToDailyRates = { navController.navigate(Screen.DailyRates.route) },
                                            onNavigateToEstimate = { navController.navigate(Screen.Estimate.route) },
                                            onNavigateToLedger = { navController.navigate(Screen.Ledger.route) },
                                            onNavigateToPurchases = { navController.navigate(Screen.Purchases.route) },
                                            onNavigateToCustomers = { navController.navigate(Screen.Customers.route) },
                                            onNavigateToInventory = { navController.navigate(Screen.Inventory.route) },
                                            onNavigateToBills = { navController.navigate(Screen.Bills.route) },
                                            onNavigateToCollections = { navController.navigate(Screen.Collections.route) },
                                            onNavigateToStaff = { navController.navigate(Screen.StaffManagement.route) },
                                            onNavigateToQuickQr = { navController.navigate(Screen.QuickQr.route) },
                                            onSelectCustomer = { custId ->
                                                navController.navigate(Screen.CustomerDetail.createRoute(custId))
                                            }
                                        )
                                    }

                                    composable(Screen.QuickQr.route) {
                                        val savedUpiAccounts = remember(
                                            settings?.upiAccountsJson,
                                            settings?.shopUpiId,
                                            settings?.shopName
                                        ) {
                                            com.example.upi.UpiQrLogic.resolveEffectiveAccounts(
                                                upiAccountsJson = settings?.upiAccountsJson,
                                                legacyShopUpiId = settings?.shopUpiId,
                                                shopName = settings?.shopName
                                            )
                                        }
                                        com.example.ui.upi.QuickQrScreen(
                                            accounts = savedUpiAccounts,
                                            defaultPayeeNameHint = settings?.shopName?.ifBlank { "KhataWise Store" }
                                                ?: "KhataWise Store",
                                            onSaveAccounts = { updatedAccounts, newDefaultId ->
                                                com.example.upi.UpiDevicePrefs.setDefaultUpiAccountId(
                                                    this@MainActivity,
                                                    newDefaultId
                                                )
                                                if (updatedAccounts != savedUpiAccounts) {
                                                    activityScope.launch {
                                                        try {
                                                            repository.saveUpiAccounts(updatedAccounts, actor = activeUser)
                                                        } catch (e: SecurityException) {
                                                            android.widget.Toast.makeText(
                                                                this@MainActivity,
                                                                e.message ?: "Only Admin can update shop UPI accounts",
                                                                android.widget.Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    }
                                                }
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable(Screen.NewBill.route) {
                                        val pendingLines by calculatorViewModel.pendingConvertLines.collectAsState()
                                        val effectiveInitialLines = if (!pendingLines.isNullOrEmpty()) {
                                            pendingLines
                                        } else {
                                            pendingInventoryBillLines.takeIf { it.isNotEmpty() }
                                        }
                                        var cameFromCalculator by rememberSaveable { mutableStateOf(false) }
                                        NewBillScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onBack = { navController.popBackStack() },
                                            initialCartLines = effectiveInitialLines,
                                            onInitialCartConsumed = {
                                                if (!pendingLines.isNullOrEmpty()) {
                                                    cameFromCalculator = true
                                                    calculatorViewModel.consumePendingConvertLines()
                                                }
                                                if (pendingInventoryBillLines.isNotEmpty()) {
                                                    pendingInventoryBillLines = emptyList()
                                                }
                                            },
                                            initialCustomerId = pendingNewBillCustomerId,
                                            onInitialCustomerConsumed = {
                                                pendingNewBillCustomerId = null
                                            },
                                            onBillSavedSuccess = {
                                                if (cameFromCalculator) {
                                                    calculatorViewModel.clearAfterConvertedSaleSaved()
                                                    cameFromCalculator = false
                                                }
                                            }
                                        )
                                    }

                                    composable(Screen.DailyRates.route) {
                                        DailyRatesScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable(Screen.Ledger.route) {
                                        LedgerScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onCustomerClick = { custId ->
                                                navController.navigate(Screen.CustomerDetail.createRoute(custId))
                                            },
                                            onNavigateToNewBill = {
                                                navController.navigate(Screen.NewBill.route)
                                            },
                                            onNavigateToBills = {
                                                navController.navigate(Screen.Bills.route)
                                            },
                                            initialTabRequest = pendingLedgerTab,
                                            onConsumeInitialTabRequest = { pendingLedgerTab = null }
                                        )
                                    }

                                    composable(Screen.Customers.route) {
                                        CustomersScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onCustomerClick = { custId ->
                                                navController.navigate(Screen.CustomerDetail.createRoute(custId))
                                            },
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable(Screen.Estimate.route) {
                                        EstimateCalculatorScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onBack = null,
                                            onNavigateToDailyRates = { navController.navigate(Screen.DailyRates.route) },
                                            onConvertToSale = { billLines, fromBudget ->
                                                calculatorViewModel.prepareConvertToSale(billLines, fromBudget)
                                                navController.navigate(Screen.NewBill.route)
                                            },
                                            calculatorViewModel = calculatorViewModel
                                        )
                                    }

                                    composable(Screen.Purchases.route) {
                                        if (com.example.model.can(activeUser?.role, com.example.model.Permission.ACCESS_SUPPLIERS)) {
                                            SensitiveAreaLockGate(
                                                area = SensitiveArea.SUPPLIERS,
                                                actorRole = activeUser?.role,
                                                onBack = { navController.popBackStack() }
                                            ) {
                                                PurchasesScreen(
                                                    repository = repository,
                                                    currentUser = activeUser,
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }

                                    composable(Screen.Reports.route) {
                                        if (com.example.model.can(activeUser?.role, com.example.model.Permission.VIEW_REPORTS)) {
                                            SensitiveAreaLockGate(
                                                area = SensitiveArea.REPORTS,
                                                actorRole = activeUser?.role,
                                                onBack = { navController.popBackStack() }
                                            ) {
                                                ReportsScreen(
                                                    repository = repository,
                                                    currentUser = activeUser,
                                                    onBack = { navController.popBackStack() },
                                                    onNavigateToCollections = { navController.navigate(Screen.Collections.route) },
                                                    onOpenAllReports = { navController.navigate(Screen.AllReports.route) },
                                                    onOpenGstSettings = {
                                                        openSettingsGstPending = true
                                                        navController.navigate(Screen.Settings.route) {
                                                            launchSingleTop = true
                                                        }
                                                    }
                                                )
                                            }
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }

                                    composable(Screen.AllReports.route) {
                                        if (com.example.model.can(activeUser?.role, com.example.model.Permission.VIEW_REPORTS)) {
                                            SensitiveAreaLockGate(
                                                area = SensitiveArea.REPORTS,
                                                actorRole = activeUser?.role,
                                                onBack = { navController.popBackStack() }
                                            ) {
                                                com.example.ui.reports.AllReportsScreen(
                                                    repository = repository,
                                                    currentUser = activeUser,
                                                    onBack = { navController.popBackStack() },
                                                    onOpenGstSettings = {
                                                        openSettingsGstPending = true
                                                        navController.navigate(Screen.Settings.route) {
                                                            launchSingleTop = true
                                                        }
                                                    }
                                                )
                                            }
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }

                                    composable(Screen.Settings.route) {
                                        SettingsScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onSwitchUser = { showSetupManually = true },
                                            onBack = null,
                                            onNavigateToCustomers = { navController.navigate(Screen.Customers.route) },
                                            onNavigateToCashbook = { navController.navigate(Screen.Cashbook.route) },
                                            onNavigateToReports = { navController.navigate(Screen.Reports.route) },
                                            onNavigateToAllReports = { navController.navigate(Screen.AllReports.route) },
                                            onNavigateToSupplierLedger = { navController.navigate(Screen.Purchases.route) },
                                            onNavigateToBills = { navController.navigate(Screen.Bills.route) },
                                            onNavigateToInventory = { navController.navigate(Screen.Inventory.route) },
                                            onNavigateToCollections = { navController.navigate(Screen.Collections.route) },
                                            onNavigateToStaffManagement = { navController.navigate(Screen.StaffManagement.route) },
                                            onSelectCustomer = { custId ->
                                                navController.navigate(Screen.CustomerDetail.createRoute(custId))
                                            },
                                            onOpenSetupWizard = { step ->
                                                firstTimeWizardInitialStep = step
                                                showFirstTimeWizard = true
                                            },
                                            onOpenWelcomeTour = {
                                                showWelcomeTour = true
                                            },
                                            initialOpenGstSettings = openSettingsGstPending,
                                            onConsumedInitialGstSettings = { openSettingsGstPending = false }
                                        )
                                    }

                                    composable(Screen.StaffManagement.route) {
                                        if (com.example.model.can(activeUser?.role, com.example.model.Permission.MANAGE_STAFF)) {
                                            SensitiveAreaLockGate(
                                                area = SensitiveArea.STAFF_DEVICES,
                                                actorRole = activeUser?.role,
                                                onBack = { navController.popBackStack() }
                                            ) {
                                                StaffManagementScreen(
                                                    repository = repository,
                                                    currentUser = activeUser,
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }

                                    composable(Screen.Cashbook.route) {
                                        if (com.example.model.can(activeUser?.role, com.example.model.Permission.ACCESS_CASHBOOK)) {
                                            SensitiveAreaLockGate(
                                                area = SensitiveArea.CASHBOOK,
                                                actorRole = activeUser?.role,
                                                onBack = { navController.popBackStack() }
                                            ) {
                                                CashbookScreen(
                                                    repository = repository,
                                                    currentUser = activeUser,
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }

                                    composable(Screen.Bills.route) {
                                        BillsScreen(
                                            repository = repository,
                                            currentUser = activeUser,
                                            onBack = { navController.popBackStack() }
                                        )
                                    }

                                    composable(Screen.Inventory.route) {
                                        if (com.example.model.can(activeUser?.role, com.example.model.Permission.ACCESS_INVENTORY)) {
                                            InventoryScreen(
                                                repository = repository,
                                                currentUser = activeUser,
                                                onBack = { navController.popBackStack() },
                                                onAddToBill = { product ->
                                                    val isBagged = !product.isLooseOnly && product.kgPerBag > java.math.BigDecimal.ONE
                                                    pendingInventoryBillLines = listOf(
                                                        com.example.ui.billing.BillCartLine(
                                                            productId = product.id,
                                                            bagsCount = if (isBagged) 1 else 0,
                                                            looseKgStr = if (isBagged) "" else "1"
                                                        )
                                                    )
                                                    navController.navigate(Screen.NewBill.route)
                                                }
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }

                                    composable(Screen.Collections.route) {
                                        if (com.example.model.can(activeUser?.role, com.example.model.Permission.ACCESS_COLLECTIONS)) {
                                            CollectionsScreen(
                                                repository = repository,
                                                currentUser = activeUser,
                                                onBack = { navController.popBackStack() },
                                                onCustomerClick = { custId ->
                                                    navController.navigate(Screen.CustomerDetail.createRoute(custId))
                                                },
                                                onOpenRepayments = {
                                                    pendingLedgerTab = 2
                                                    navController.navigate(Screen.Ledger.route) {
                                                        popUpTo(navController.graph.findStartDestination().id) {
                                                            saveState = true
                                                        }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            )
                                        } else {
                                            LaunchedEffect(Unit) { navController.popBackStack() }
                                        }
                                    }

                                    composable(
                                        route = Screen.CustomerDetail.route,
                                        arguments = listOf(navArgument("customerId") { type = NavType.StringType })
                                    ) { backStackEntry ->
                                        val custId = backStackEntry.arguments?.getString("customerId") ?: ""
                                        CustomerDetailScreen(
                                            customerId = custId,
                                            repository = repository,
                                            currentUser = activeUser,
                                            onBack = { navController.popBackStack() },
                                            onNavigateToNewBill = {
                                                pendingNewBillCustomerId = custId
                                                navController.navigate(Screen.NewBill.route)
                                            },
                                            onNavigateToBills = { navController.navigate(Screen.Bills.route) }
                                        )
                                    }
                                }
                            }
                        }

                        if (requiresAppUnlock) {
                            AppOpeningLockScreen(
                                shopName = settings?.shopName.orEmpty(),
                                userName = activeUser.name,
                                config = securityConfig,
                                onUnlocked = { KhataWiseApp.setAppUnlocked(true) }
                            )
                        }
                        }
                    }
                }
            }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing && !isChangingConfigurations) {
            com.example.upi.UpiDevicePrefs.clearAllQrCacheFiles(this)
        }
        super.onDestroy()
    }
}
