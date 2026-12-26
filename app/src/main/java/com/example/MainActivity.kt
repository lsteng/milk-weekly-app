package com.example

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MainTab
import com.example.ui.MilkWeeklyViewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.NearbyScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WeeklyScreen
import com.example.ui.theme.MilkWeeklyTheme
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

class MainActivity : ComponentActivity() {
    @SuppressLint("HardwareIds")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching {
            val androidId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)
                ?.takeIf { it.isNotBlank() }
            val analytics = FirebaseAnalytics.getInstance(this)
            val crashlytics = FirebaseCrashlytics.getInstance()
            if (androidId != null) {
                analytics.setUserId(androidId)
                crashlytics.setUserId(androidId)
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT,
            ),
        )
        setContent {
            MilkWeeklyTheme {
                MilkWeeklyApp()
            }
        }
    }
}

private data class NavTabSpec(
    val tab: MainTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val mainNavTabs = listOf(
    NavTabSpec(MainTab.WEEKLY, Icons.Filled.CalendarToday, Icons.Outlined.CalendarToday),
    NavTabSpec(MainTab.NEARBY, Icons.Filled.LocationOn, Icons.Outlined.LocationOn),
    NavTabSpec(MainTab.PRODUCTS, Icons.Filled.LocalDrink, Icons.Outlined.LocalDrink),
    NavTabSpec(MainTab.HISTORY, Icons.Filled.History, Icons.Outlined.History),
    NavTabSpec(MainTab.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings),
)

@Composable
fun MilkWeeklyApp(
    viewModel: MilkWeeklyViewModel = viewModel(),
) {
    var currentTab by rememberSaveable { mutableStateOf(MainTab.WEEKLY) }

    val weeklyState by viewModel.weeklyUiState.collectAsStateWithLifecycle()
    val nearbyState by viewModel.nearbyUiState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsUiState.collectAsStateWithLifecycle()
    val redemptions by viewModel.allRedemptions.collectAsStateWithLifecycle()
    val children by viewModel.children.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val catalogSnapshot by viewModel.catalogSnapshot.collectAsStateWithLifecycle()
    val promotionUiState by viewModel.promotionUiState.collectAsStateWithLifecycle()

    // 每次回到前景時更新臺北本週日期區間
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshCurrentWeek()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 在非首頁分頁按返回鍵時先回到「本週」首頁
    BackHandler(enabled = currentTab != MainTab.WEEKLY) {
        currentTab = MainTab.WEEKLY
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        mainNavTabs.forEach { spec ->
                            val selected = currentTab == spec.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = spec.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                        contentDescription = spec.tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = spec.tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag("nav_tab_${spec.tab.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        mainNavTabs.forEach { spec ->
                            val selected = currentTab == spec.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = spec.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                        contentDescription = spec.tab.label,
                                    )
                                },
                                label = { Text(spec.tab.label) },
                                modifier = Modifier.testTag("nav_tab_${spec.tab.route}"),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)

                    when (currentTab) {
                        MainTab.WEEKLY -> WeeklyScreen(
                            uiState = weeklyState,
                            catalogSnapshot = catalogSnapshot,
                            onAddChild = viewModel::addChild,
                            onUpdateChild = viewModel::updateChild,
                            onDeleteChild = viewModel::deleteChild,
                            onRecordRedemption = viewModel::recordRedemption,
                            onCancelRedemption = viewModel::deleteRedemption,
                            modifier = contentModifier,
                        )

                        MainTab.NEARBY -> NearbyScreen(
                            uiState = nearbyState,
                            catalogSnapshot = catalogSnapshot,
                            experimentalInventoryEnabled = preferences.experimentalInventoryEnabled,
                            onQueryChanged = viewModel::onNearbyQueryChanged,
                            onSearchAddress = { viewModel.searchNearbyByAddress() },
                            onSearchCurrentLocation = viewModel::searchNearbyByCurrentLocation,
                            onRetry = viewModel::retryNearbySearch,
                            onChannelFilterSelected = viewModel::onNearbyChannelFilterSelected,
                            onStoreClicked = viewModel::openStoreDetail,
                            onRefreshSelectedStoreInventory = viewModel::refreshSelectedStoreInventory,
                            onDismissStoreDetail = viewModel::closeStoreDetail,
                            modifier = contentModifier,
                        )

                        MainTab.PRODUCTS -> ProductsScreen(
                            uiState = productsState,
                            catalogSnapshot = catalogSnapshot,
                            onChannelSelected = viewModel::onProductChannelSelected,
                            onSearchChanged = viewModel::onProductSearchChanged,
                            onRefreshCatalog = viewModel::refreshOfficialCatalog,
                            modifier = contentModifier,
                        )

                        MainTab.HISTORY -> HistoryScreen(
                            redemptions = redemptions,
                            onDeleteRedemption = viewModel::deleteRedemption,
                            catalogSnapshot = catalogSnapshot,
                            modifier = contentModifier,
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            preferences = preferences,
                            children = children,
                            catalogSnapshot = catalogSnapshot,
                            promotionUiState = promotionUiState,
                            onUpdatePromotionAutoReminderEnabled = viewModel::updatePromotionAutoReminderEnabled,
                            onUpdateReminder = viewModel::updateReminder,
                            onUpdateExperimentalInventoryEnabled = viewModel::updateExperimentalInventoryEnabled,
                            onAddChild = viewModel::addChild,
                            onUpdateChild = viewModel::updateChild,
                            onDeleteChild = viewModel::deleteChild,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}
