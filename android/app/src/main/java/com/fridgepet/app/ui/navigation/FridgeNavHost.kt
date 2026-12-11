package com.fridgepet.app.ui.navigation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fridgepet.app.domain.PetSpecies
import com.fridgepet.app.ui.components.HomeTutorialOverlay
import com.fridgepet.app.ui.screens.HomeScreen
import com.fridgepet.app.ui.screens.InventoryScreen
import com.fridgepet.app.ui.screens.OnboardingScreen
import com.fridgepet.app.ui.screens.ProfileScreen
import com.fridgepet.app.ui.screens.RescueRecipeScreen
import com.fridgepet.app.ui.screens.ReviewScreen
import com.fridgepet.app.ui.screens.ScanScreen
import com.fridgepet.app.ui.screens.SplashScreen
import com.fridgepet.app.ui.screens.TutorialScreen
import com.fridgepet.app.ui.screens.WeeklyReportScreen
import com.fridgepet.app.ui.viewmodel.FridgeUiState
import com.fridgepet.app.ui.viewmodel.FridgeViewModel

private object Routes {
    const val HOME = "home"
    const val INVENTORY = "inventory"
    const val SCAN = "scan"
    const val RECIPES = "recipes"
    const val REPORT = "report"
    const val REVIEW = "review"
    const val PROFILE = "profile"
    const val TUTORIAL = "tutorial"
}

@Composable
fun FridgeNavHost(
    state: FridgeUiState,
    viewModel: FridgeViewModel,
) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var showTutorial by rememberSaveable { mutableStateOf(true) }
    var selectedPetSpecies by rememberSaveable { mutableStateOf(PetSpecies.MOCHI) }

    if (showSplash) {
        SplashScreen(
            onAnimationFinished = {
                showSplash = false
            },
        )
        return
    }

    if (!state.isLoaded) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (!state.petProfile.onboarded) {
        if (showTutorial) {
            TutorialScreen(
                onFinish = { chosenPet ->
                    selectedPetSpecies = chosenPet
                    showTutorial = false
                },
            )
            return
        }

        OnboardingScreen(
            initialSpecies = selectedPetSpecies,
            onFinishOnboarding = { species, customName, notificationHour, notificationMinute, seedDemoGroceries, ownerFirst, ownerLast ->
                viewModel.completeOnboarding(
                    species = species,
                    customName = customName,
                    notificationHour = notificationHour,
                    notificationMinute = notificationMinute,
                    seedDemoGroceries = seedDemoGroceries,
                    ownerFirstName = ownerFirst,
                    ownerLastName = ownerLast,
                )
            },
        )
        return
    }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("fridge_pet_preferences", Context.MODE_PRIVATE) }
    var hasCompletedTutorialBubbles by remember {
        mutableStateOf(prefs.getBoolean("has_completed_home_tutorial_bubbles", false))
    }
    var tutorialBubbleStep by remember { mutableStateOf(0) }
    val tutorialAnchors = remember { mutableStateMapOf<String, Rect>() }
    var overlayRootBounds by remember { mutableStateOf<Rect?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    LaunchedEffect(state.petProfile.onboarded, hasCompletedTutorialBubbles) {
        if (
            state.petProfile.onboarded &&
            hasCompletedTutorialBubbles &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(state.errorMessage) {
        val message = state.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Long,
        )
        viewModel.clearError()
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val mainNavRoutes = listOf(Routes.HOME, Routes.INVENTORY, Routes.SCAN, Routes.RECIPES, Routes.REPORT)
    val showBottomBar = currentRoute in mainNavRoutes

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayRootBounds = coords.boundsInRoot()
            },
    ) {
        Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                FridgeBottomNavBar(
                    currentRoute = currentRoute ?: Routes.HOME,
                    onNavigate = ::navigateToTab,
                    onAnchorPositioned = { key, rect -> tutorialAnchors[key] = rect },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(innerPadding),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    state = state,
                    onNavigateToScan = { navigateToTab(Routes.SCAN) },
                    onNavigateToRecipes = { navigateToTab(Routes.RECIPES) },
                    onNavigateToProfile = { navController.navigate(Routes.PROFILE) },
                    onMarkUsed = viewModel::markItemUsed,
                    onMoveToFreezer = viewModel::moveToFreezer,
                    onRefreshDialogue = viewModel::refreshPetDialogue,
                    onPamperPet = viewModel::pamperPet,
                    onLinkGoogle = viewModel::linkGoogleAccount,
                    onDismissBackupPrompt = viewModel::dismissBackupPrompt,
                    onAnchorPositioned = { key, rect -> tutorialAnchors[key] = rect },
                )
            }
            composable(Routes.INVENTORY) {
                InventoryScreen(
                    state = state,
                    onMarkUsed = viewModel::markItemUsed,
                    onMoveToFreezer = viewModel::moveToFreezer,
                    onMarkWasted = viewModel::markItemWasted,
                    onUpdateItem = viewModel::updateFoodItem,
                    onClearAllItems = viewModel::clearAllInventory,
                    onNavigateToScan = { navigateToTab(Routes.SCAN) },
                    onSeedDemoGroceries = viewModel::resetPantryToDemo,
                    onPamperPet = viewModel::pamperPet,
                )
            }
            composable(Routes.SCAN) {
                ScanScreen(
                    state = state,
                    onAnalyzeImage = { base64, mimeType, scanMode ->
                        viewModel.analyzeImage(base64, mimeType, scanMode) {
                            navController.navigate(Routes.REVIEW)
                        }
                    },
                    onRunSampleScan = { scanMode ->
                        viewModel.runSampleUaeScan(scanMode) {
                            navController.navigate(Routes.REVIEW)
                        }
                    },
                    onManualAdd = {
                        viewModel.startManualEntry {
                            navController.navigate(Routes.REVIEW)
                        }
                    },
                    onScanError = viewModel::reportScanError,
                )
            }
            composable(Routes.REVIEW) {
                ReviewScreen(
                    state = state,
                    onUpdateItem = viewModel::updateScannedItem,
                    onAddBlankItem = viewModel::addBlankScannedItem,
                    onRemoveItem = viewModel::removeScannedItem,
                    onSaveItems = {
                        viewModel.saveReviewedItems {
                            navController.navigate(Routes.INVENTORY) {
                                popUpTo(Routes.HOME)
                            }
                        }
                    },
                    onBackToScan = { navController.popBackStack() },
                    onClearAll = viewModel::clearAllScannedItems,
                    onSelectAll = viewModel::selectAllScannedItems,
                )
            }
            composable(Routes.RECIPES) {
                RescueRecipeScreen(
                    state = state,
                    onLoadRecipes = viewModel::loadRescueRecipes,
                    onGenerateCustomAiRecipe = viewModel::generateCustomAiRecipe,
                    onSendChefMessage = viewModel::sendChefMessage,
                    onSaveGeminiApiKey = viewModel::saveGeminiApiKey,
                    onClearGeminiApiKey = viewModel::clearGeminiApiKey,
                    onCookedRecipe = { recipe ->
                        viewModel.markRecipeCooked(recipe) {}
                    },
                    onNavigateToScan = { navigateToTab(Routes.SCAN) },
                )
            }
            composable(Routes.REPORT) {
                WeeklyReportScreen(
                    state = state,
                    onCelebrateGoodWeek = viewModel::celebrateZeroWasteWeek,
                )
            }
            composable(Routes.PROFILE) {
                ProfileScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onUpdateName = viewModel::updatePetName,
                    onUpdateSpecies = viewModel::updatePetSpecies,
                    onUpdateNotificationTime = viewModel::updateNotificationTime,
                    onResetInventory = viewModel::resetPantryToDemo,
                    onLinkGoogle = viewModel::linkGoogleAccount,
                    onSignOut = viewModel::unlinkAccount,
                    onSyncNow = viewModel::syncNow,
                    onUpdateCurrency = viewModel::updatePrimaryCurrency,
                    onUpdateOwnerDetails = viewModel::updateOwnerDetails,
                    onNavigateToTutorial = { navController.navigate(Routes.TUTORIAL) },
                    onReplayTour = {
                        prefs.edit().putBoolean("has_completed_home_tutorial_bubbles", false).apply()
                        hasCompletedTutorialBubbles = false
                        tutorialBubbleStep = 0
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                inclusive = false
                            }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.TUTORIAL) {
                TutorialScreen(
                    onFinish = { _ -> navController.popBackStack() },
                )
            }
        }
    }

    // Interactive tutorial bubbles overlay for first-time users (one bubble at a time)
    if (!hasCompletedTutorialBubbles && (currentRoute == null || currentRoute == Routes.HOME)) {
        HomeTutorialOverlay(
            currentStepIndex = tutorialBubbleStep,
            petName = state.petProfile.name,
            anchors = tutorialAnchors,
            rootBounds = overlayRootBounds,
            onNextStep = {
                if (tutorialBubbleStep < 3) {
                    tutorialBubbleStep += 1
                } else {
                    hasCompletedTutorialBubbles = true
                    prefs.edit().putBoolean("has_completed_home_tutorial_bubbles", true).apply()
                }
            },
            onDismiss = {
                hasCompletedTutorialBubbles = true
                prefs.edit().putBoolean("has_completed_home_tutorial_bubbles", true).apply()
            },
        )
    }
}
}

/**
 * Custom 5-item navigation bar matching the user flow diagram:
 * Tab 1: Home
 * Tab 2: Inventory
 * Center: Raised Scan camera button
 * Tab 4: Recipes
 * Tab 5: Report
 */
@Composable
private fun FridgeBottomNavBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onAnchorPositioned: (String, Rect) -> Unit = { _, _ -> },
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Tab 1: Home
            BottomNavTabItem(
                selected = currentRoute == Routes.HOME,
                icon = Icons.Rounded.Home,
                label = "Home",
                onClick = { onNavigate(Routes.HOME) },
                modifier = Modifier.weight(1f),
            )

            // Tab 2: Inventory
            BottomNavTabItem(
                selected = currentRoute == Routes.INVENTORY,
                icon = Icons.Rounded.Kitchen,
                label = "Inventory",
                onClick = { onNavigate(Routes.INVENTORY) },
                modifier = Modifier.weight(1f),
            )

            // Center: Camera Scan Shutter Button
            Box(
                modifier = Modifier.weight(1.1f),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(52.dp)
                        .onGloballyPositioned { coords ->
                            onAnchorPositioned("nav_scan", coords.boundsInRoot())
                        }
                        .clickable { onNavigate(Routes.SCAN) },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = "Scan Groceries",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }

            // Tab 4: Recipes
            BottomNavTabItem(
                selected = currentRoute == Routes.RECIPES,
                icon = Icons.Rounded.RestaurantMenu,
                label = "Recipes",
                onClick = { onNavigate(Routes.RECIPES) },
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { coords ->
                        onAnchorPositioned("nav_recipes", coords.boundsInRoot())
                    },
            )

            // Tab 5: Report
            BottomNavTabItem(
                selected = currentRoute == Routes.REPORT,
                icon = Icons.Rounded.Assessment,
                label = "Report",
                onClick = { onNavigate(Routes.REPORT) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BottomNavTabItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)

    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) activeColor else inactiveColor,
            modifier = Modifier.size(24.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) activeColor else inactiveColor,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
