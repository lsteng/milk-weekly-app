package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.catalog.CatalogSnapshot
import com.example.data.catalog.CatalogSyncOutcome
import com.example.data.catalog.OfficialAnnouncementItem
import com.example.data.catalog.OfficialCatalogSyncRepository
import com.example.data.catalog.OfficialPromotionSnapshot
import com.example.data.catalog.OfficialPromotionSyncRepository
import com.example.data.catalog.PromotionSyncOutcome
import com.example.data.catalog.StructuredOfficialBonus
import com.example.data.inventory.InventoryResult
import com.example.data.inventory.InventoryService
import com.example.data.inventory.StoreInventoryStatus
import com.example.data.local.AppPreferences
import com.example.data.local.AppPreferencesRepository
import com.example.data.local.ChildEntity
import com.example.data.local.MilkWeeklyDatabase
import com.example.data.local.RedemptionEntity
import com.example.data.local.ReminderConfig
import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct
import com.example.data.nearby.DeviceLocationHelper
import com.example.data.nearby.OsmStoreRepository
import com.example.data.repository.MilkWeeklyRepository
import com.example.reminder.ReminderScheduler
import com.example.util.TaipeiDateUtil
import com.example.util.WeekWindow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val route: String, val label: String) {
    WEEKLY("weekly", "本週"),
    NEARBY("nearby", "附近門市"),
    PRODUCTS("products", "商品"),
    HISTORY("history", "紀錄"),
    SETTINGS("settings", "設定"),
}

data class ChildWeeklyStatus(
    val child: ChildEntity,
    val redemptions: List<RedemptionEntity>,
    val quota: Int,
) {
    val redeemedCount: Int get() = redemptions.size
    val isCompleted: Boolean get() = redeemedCount >= quota
    val remainingQuota: Int get() = (quota - redeemedCount).coerceAtLeast(0)
}

data class WeeklyUiState(
    val weekWindow: WeekWindow = TaipeiDateUtil.currentWeekWindow(),
    val childStatuses: List<ChildWeeklyStatus> = emptyList(),
    val weeklyQuota: Int = 1,
    val activeStructuredBonus: StructuredOfficialBonus? = null,
    val recentPromotionNotice: OfficialAnnouncementItem? = null,
) {
    val completedChildrenCount: Int get() = childStatuses.count { it.isCompleted }
    val totalChildrenCount: Int get() = childStatuses.size
}

data class PromotionUiState(
    val snapshot: OfficialPromotionSnapshot = OfficialPromotionSnapshot.empty(),
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
)

sealed interface NearbySearchState {
    data object Idle : NearbySearchState
    data class Loading(val statusMessage: String) : NearbySearchState
    data class Success(
        val locationLabel: String,
        val latitude: Double,
        val longitude: Double,
        val stores: List<NearbyStore>,
    ) : NearbySearchState

    data class Error(val message: String) : NearbySearchState
}

data class StoreDetailState(
    val store: NearbyStore,
    val officialProducts: List<OfficialProduct>,
    val inventoryStatus: StoreInventoryStatus,
    val isRefreshingInventory: Boolean = false,
)

data class NearbyUiState(
    val queryInput: String = "",
    val selectedChannelFilter: Channel? = null,
    val searchState: NearbySearchState = NearbySearchState.Idle,
    val storeInventoryMap: Map<String, StoreInventoryStatus> = emptyMap(),
    val selectedStoreDetail: StoreDetailState? = null,
    val lastSearchWasGps: Boolean = false,
)

data class ProductsUiState(
    val selectedChannel: Channel? = null,
    val searchQuery: String = "",
    val isSyncingCatalog: Boolean = false,
    val syncStatusMessage: String? = null,
)

class MilkWeeklyViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val db = MilkWeeklyDatabase.getInstance(appContext)
    private val repository = MilkWeeklyRepository(db.childDao(), db.redemptionDao())
    private val preferencesRepository = AppPreferencesRepository(appContext)
    private val catalogSyncRepository = OfficialCatalogSyncRepository(appContext)
    private val promotionSyncRepository = OfficialPromotionSyncRepository(appContext)
    private val osmRepository = OsmStoreRepository()
    private val inventoryService = InventoryService()

    private val _catalogSnapshot = MutableStateFlow(catalogSyncRepository.loadCachedOrBuiltIn())
    val catalogSnapshot: StateFlow<CatalogSnapshot> = _catalogSnapshot.asStateFlow()

    private val _promotionUiState = MutableStateFlow(
        PromotionUiState(snapshot = promotionSyncRepository.loadCachedOrEmpty()),
    )
    val promotionUiState: StateFlow<PromotionUiState> = _promotionUiState.asStateFlow()

    private val currentWeekWindow = MutableStateFlow(TaipeiDateUtil.currentWeekWindow())

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AppPreferences(),
        )

    val children: StateFlow<List<ChildEntity>> = repository.children
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val allRedemptions: StateFlow<List<RedemptionEntity>> = repository.allRedemptions
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val weeklyUiState: StateFlow<WeeklyUiState> = combine(
        currentWeekWindow,
        repository.children,
        repository.allRedemptions,
        _promotionUiState,
    ) { week, childList, redemptions, promoState ->
        val promoSnapshot = promoState.snapshot
        val structuredBonus = promoSnapshot.activeStructuredBonusForWeek(week)
        val recentNotice = if (structuredBonus == null) {
            promoSnapshot.recentPromotionNoticeForWeek(week)
        } else {
            null
        }
        val quota = promoSnapshot.weeklyQuotaForWeek(week)
        val weekRedemptions = redemptions.filter { it.weekStartDate == week.weekStartIso }

        val statuses = childList.map { child ->
            ChildWeeklyStatus(
                child = child,
                redemptions = weekRedemptions.filter { it.childId == child.id },
                quota = quota,
            )
        }
        WeeklyUiState(
            weekWindow = week,
            childStatuses = statuses,
            weeklyQuota = quota,
            activeStructuredBonus = structuredBonus,
            recentPromotionNotice = recentNotice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WeeklyUiState(),
    )

    private val _nearbyUiState = MutableStateFlow(NearbyUiState())
    val nearbyUiState: StateFlow<NearbyUiState> = _nearbyUiState.asStateFlow()

    private val _productsUiState = MutableStateFlow(ProductsUiState())
    val productsUiState: StateFlow<ProductsUiState> = _productsUiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.getPreferencesOnce()
            ReminderScheduler.syncSchedule(appContext, prefs.reminder)
            ReminderScheduler.syncPromotionAutoCheck(appContext, prefs.promotionAutoReminderEnabled)
        }
        viewModelScope.launch {
            val current = _catalogSnapshot.value
            if (catalogSyncRepository.shouldAutoSync(current)) {
                performCatalogSync(userInitiated = false)
            }
        }
        viewModelScope.launch {
            val currentPromo = _promotionUiState.value.snapshot
            if (promotionSyncRepository.shouldAutoSync(currentPromo)) {
                performPromotionSync()
            } else {
                maybeNotifyPendingPromotion(currentPromo)
            }
        }
    }

    fun refreshCurrentWeek() {
        currentWeekWindow.value = TaipeiDateUtil.currentWeekWindow()
    }

    fun refreshOfficialCatalog() {
        if (_productsUiState.value.isSyncingCatalog) return
        viewModelScope.launch {
            performCatalogSync(userInitiated = true)
        }
    }

    private suspend fun performPromotionSync() {
        if (_promotionUiState.value.isSyncing) return
        _promotionUiState.update { it.copy(isSyncing = true) }
        when (val outcome = promotionSyncRepository.syncFromOfficialSite(_promotionUiState.value.snapshot)) {
            is PromotionSyncOutcome.Updated -> {
                _promotionUiState.update {
                    it.copy(
                        snapshot = outcome.snapshot,
                        isSyncing = false,
                        statusMessage = null,
                    )
                }
                maybeNotifyPendingPromotion(outcome.snapshot)
            }

            is PromotionSyncOutcome.FallbackRetained -> {
                _promotionUiState.update {
                    it.copy(
                        isSyncing = false,
                        statusMessage = null,
                    )
                }
            }
        }
    }

    private suspend fun maybeNotifyPendingPromotion(snapshot: OfficialPromotionSnapshot) {
        val prefs = preferencesRepository.getPreferencesOnce()
        if (!prefs.promotionAutoReminderEnabled) return
        val alert = snapshot.pendingPromotionAlertForWeek(
            weekWindow = currentWeekWindow.value,
            lastNotifiedKey = prefs.lastNotifiedPromotionKey,
        ) ?: return
        if (ReminderScheduler.postPromotionAlertNotification(appContext, alert)) {
            preferencesRepository.updateLastNotifiedPromotionKey(alert.dedupeKey)
        }
    }

    private suspend fun performCatalogSync(userInitiated: Boolean) {
        _productsUiState.update {
            it.copy(
                isSyncingCatalog = true,
                syncStatusMessage = if (userInitiated) "正在向官方網站同步最新通路與商品…" else it.syncStatusMessage,
            )
        }
        when (val outcome = catalogSyncRepository.syncFromOfficialSite(_catalogSnapshot.value)) {
            is CatalogSyncOutcome.Updated -> {
                _catalogSnapshot.value = outcome.snapshot
                // 若使用者正開著門市詳情，一併更新該通路之官方品項與圖片
                _nearbyUiState.update { state ->
                    val detail = state.selectedStoreDetail ?: return@update state
                    state.copy(
                        selectedStoreDetail = detail.copy(
                            officialProducts = outcome.snapshot.getProductsForChannel(detail.store.channel),
                        ),
                    )
                }
                _productsUiState.update {
                    it.copy(
                        isSyncingCatalog = false,
                        syncStatusMessage = if (userInitiated) {
                            "已同步官方最新資料（${outcome.snapshot.channelCount} 通路・${outcome.snapshot.uniqueProductCount} 品項）"
                        } else {
                            null
                        },
                    )
                }
            }

            is CatalogSyncOutcome.FallbackRetained -> {
                _productsUiState.update {
                    it.copy(
                        isSyncingCatalog = false,
                        syncStatusMessage = if (userInitiated) outcome.userMessage else null,
                    )
                }
            }
        }
    }

    // --- 孩子管理 ---
    fun addChild(name: String, note: String) {
        viewModelScope.launch {
            repository.addChild(name, note)
        }
    }

    fun updateChild(child: ChildEntity, newName: String, newNote: String) {
        viewModelScope.launch {
            repository.updateChild(child, newName, newNote)
        }
    }

    fun deleteChild(child: ChildEntity) {
        viewModelScope.launch {
            repository.deleteChild(child)
        }
    }

    // --- 兌換紀錄 ---
    fun recordRedemption(
        child: ChildEntity,
        channel: Channel,
        product: OfficialProduct,
        redeemedDateIso: String,
    ) {
        val week = currentWeekWindow.value
        viewModelScope.launch {
            repository.addRedemption(
                child = child,
                weekStartDate = week.weekStartIso,
                redeemedDate = redeemedDateIso,
                channelId = channel.id,
                productId = product.id,
                productNameSnapshot = product.fullTitle,
            )
        }
    }

    fun deleteRedemption(redemptionId: Long) {
        viewModelScope.launch {
            repository.deleteRedemption(redemptionId)
        }
    }

    // --- 附近門市查詢 (Nominatim + Overpass) ---
    fun onNearbyQueryChanged(input: String) {
        _nearbyUiState.update { it.copy(queryInput = input) }
    }

    fun onNearbyChannelFilterSelected(channel: Channel?) {
        _nearbyUiState.update { it.copy(selectedChannelFilter = channel) }
    }

    fun searchNearbyByAddress(
        customQuery: String? = null,
        forceRefresh: Boolean = false,
    ) {
        val query = (customQuery ?: _nearbyUiState.value.queryInput).trim()
        if (query.isEmpty()) {
            _nearbyUiState.update {
                it.copy(searchState = NearbySearchState.Error("請先輸入欲查詢的地點、路名或地址（例如：台北車站、信義區市府路）。"))
            }
            return
        }
        _nearbyUiState.update {
            it.copy(
                queryInput = query,
                lastSearchWasGps = false,
                searchState = NearbySearchState.Loading("正在查詢地點座標…"),
            )
        }
        viewModelScope.launch {
            val geocodeResult = osmRepository.geocodeAddress(query)
            geocodeResult.fold(
                onSuccess = { location ->
                    _nearbyUiState.update {
                        it.copy(searchState = NearbySearchState.Loading("正在透過 OpenStreetMap 搜尋附近七大通路門市…"))
                    }
                    queryStoresAtCoordinates(
                        latitude = location.latitude,
                        longitude = location.longitude,
                        label = location.displayName,
                        forceRefresh = forceRefresh,
                    )
                },
                onFailure = { error ->
                    _nearbyUiState.update {
                        it.copy(
                            searchState = NearbySearchState.Error(
                                error.message ?: "地點查詢失敗，請檢查網路或換個關鍵字重試。",
                            ),
                        )
                    }
                },
            )
        }
    }

    fun searchNearbyByCurrentLocation(forceRefresh: Boolean = false) {
        _nearbyUiState.update {
            it.copy(
                lastSearchWasGps = true,
                searchState = NearbySearchState.Loading("正在取得裝置目前定位（僅在裝置端使用）…"),
            )
        }
        viewModelScope.launch {
            val location = DeviceLocationHelper.getCurrentOrLastLocation(appContext)
            if (location == null) {
                _nearbyUiState.update {
                    it.copy(
                        searchState = NearbySearchState.Error(
                            "無法取得目前定位（請確認定位服務已開啟，或直接於上方輸入地址/地標查詢）。",
                        ),
                    )
                }
                return@launch
            }
            _nearbyUiState.update {
                it.copy(searchState = NearbySearchState.Loading("已取得定位，正在搜尋附近七大通路門市…"))
            }
            queryStoresAtCoordinates(
                latitude = location.latitude,
                longitude = location.longitude,
                label = String.format("目前定位（%.5f, %.5f）", location.latitude, location.longitude),
                forceRefresh = forceRefresh,
            )
        }
    }

    fun retryNearbySearch() {
        val state = _nearbyUiState.value
        if (state.lastSearchWasGps) {
            searchNearbyByCurrentLocation(forceRefresh = true)
        } else {
            searchNearbyByAddress(state.queryInput, forceRefresh = true)
        }
    }

    private suspend fun queryStoresAtCoordinates(
        latitude: Double,
        longitude: Double,
        label: String,
        forceRefresh: Boolean = false,
    ) {
        val storesResult = osmRepository.findNearbyOfficialStores(
            latitude = latitude,
            longitude = longitude,
            forceRefresh = forceRefresh,
        )
        storesResult.fold(
            onSuccess = { stores ->
                // 先帶入已存在的 10 分鐘快取狀態（不做背景大量抓取）
                val cachedMap = buildMap<String, StoreInventoryStatus> {
                    val experimentalOn = preferences.value.experimentalInventoryEnabled
                    stores.forEach { store ->
                        if (!experimentalOn) {
                            put(
                                store.id,
                                StoreInventoryStatus.Degraded(
                                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                                    debugReason = InventoryService.EXPERIMENTAL_DISABLED_REASON,
                                    checkedAtMillis = System.currentTimeMillis(),
                                ),
                            )
                        } else {
                            inventoryService.getCachedStatus(store)?.let { put(store.id, it) }
                        }
                    }
                }
                _nearbyUiState.update {
                    it.copy(
                        searchState = NearbySearchState.Success(
                            locationLabel = label,
                            latitude = latitude,
                            longitude = longitude,
                            stores = stores,
                        ),
                        storeInventoryMap = cachedMap,
                    )
                }
            },
            onFailure = { error ->
                _nearbyUiState.update {
                    it.copy(
                        searchState = NearbySearchState.Error(
                            error.message ?: "無法取得附近門市資料，請檢查網路後重試。",
                        ),
                    )
                }
            },
        )
    }

    /**
     * 只在使用者點擊開啟門市詳情時查詢該門市庫存（10 分鐘快取未過期時直接沿用快取不重發請求）。
     */
    fun openStoreDetail(store: NearbyStore) {
        val products = _catalogSnapshot.value.getProductsForChannel(store.channel)
        val cachedOrCurrent = _nearbyUiState.value.storeInventoryMap[store.id]
            ?: inventoryService.getCachedStatus(store)

        _nearbyUiState.update {
            it.copy(
                selectedStoreDetail = StoreDetailState(
                    store = store,
                    officialProducts = products,
                    inventoryStatus = cachedOrCurrent ?: StoreInventoryStatus.Loading,
                    isRefreshingInventory = cachedOrCurrent == null,
                ),
            )
        }

        if (cachedOrCurrent == null) {
            fetchStoreInventory(store = store, forceRefresh = false)
        }
    }

    /**
     * 使用者於門市詳情點擊手動重新整理（跳過 10 分鐘快取重新查詢單一門市）。
     */
    fun refreshSelectedStoreInventory() {
        val detail = _nearbyUiState.value.selectedStoreDetail ?: return
        fetchStoreInventory(store = detail.store, forceRefresh = true)
    }

    private fun fetchStoreInventory(store: NearbyStore, forceRefresh: Boolean) {
        viewModelScope.launch {
            val experimentalEnabled = preferencesRepository.getPreferencesOnce().experimentalInventoryEnabled
            _nearbyUiState.update { state ->
                val updatedMap = state.storeInventoryMap + (store.id to StoreInventoryStatus.Loading)
                val updatedDetail = state.selectedStoreDetail?.let { detail ->
                    if (detail.store.id == store.id) {
                        detail.copy(
                            inventoryStatus = StoreInventoryStatus.Loading,
                            isRefreshingInventory = true,
                        )
                    } else {
                        detail
                    }
                }
                state.copy(
                    storeInventoryMap = updatedMap,
                    selectedStoreDetail = updatedDetail,
                )
            }

            val status = inventoryService.queryStoreInventory(
                store = store,
                experimentalEnabled = experimentalEnabled,
                forceRefresh = forceRefresh,
            )

            _nearbyUiState.update { state ->
                val updatedMap = state.storeInventoryMap + (store.id to status)
                val updatedDetail = state.selectedStoreDetail?.let { detail ->
                    if (detail.store.id == store.id) {
                        detail.copy(
                            inventoryStatus = status,
                            isRefreshingInventory = false,
                        )
                    } else {
                        detail
                    }
                }
                state.copy(
                    storeInventoryMap = updatedMap,
                    selectedStoreDetail = updatedDetail,
                )
            }
        }
    }

    fun closeStoreDetail() {
        _nearbyUiState.update { it.copy(selectedStoreDetail = null) }
    }

    // --- 商品篩選 ---
    fun onProductChannelSelected(channel: Channel?) {
        _productsUiState.update { it.copy(selectedChannel = channel) }
    }

    fun onProductSearchChanged(query: String) {
        _productsUiState.update { it.copy(searchQuery = query) }
    }

    // --- 設定（本地提醒、實驗性即時庫存開關）---

    fun updateReminder(config: ReminderConfig) {
        viewModelScope.launch {
            preferencesRepository.updateReminder(config)
            ReminderScheduler.syncSchedule(appContext, config)
        }
    }

    fun updatePromotionAutoReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updatePromotionAutoReminderEnabled(enabled)
            ReminderScheduler.syncPromotionAutoCheck(appContext, enabled)
            if (enabled) {
                val current = _promotionUiState.value.snapshot
                if (promotionSyncRepository.shouldAutoSync(current)) {
                    performPromotionSync()
                } else {
                    maybeNotifyPendingPromotion(current)
                }
            }
        }
    }

    fun updateExperimentalInventoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateExperimentalInventoryEnabled(enabled)
            if (!enabled) {
                val degradedNow = StoreInventoryStatus.Degraded(
                    userMessage = InventoryResult.DEFAULT_FALLBACK_MESSAGE,
                    debugReason = InventoryService.EXPERIMENTAL_DISABLED_REASON,
                    checkedAtMillis = System.currentTimeMillis(),
                )
                _nearbyUiState.update { state ->
                    val currentStores = (state.searchState as? NearbySearchState.Success)?.stores.orEmpty()
                    val degradedMap = currentStores.associate { it.id to degradedNow }
                    val updatedDetail = state.selectedStoreDetail?.copy(
                        inventoryStatus = degradedNow,
                        isRefreshingInventory = false,
                    )
                    state.copy(
                        storeInventoryMap = degradedMap,
                        selectedStoreDetail = updatedDetail,
                    )
                }
            } else {
                // 重新開啟時清除暫存的停用狀態，待使用者點門市或手動重新整理時再依快取規則查詢
                _nearbyUiState.update { state ->
                    state.copy(storeInventoryMap = emptyMap())
                }
            }
        }
    }
}
