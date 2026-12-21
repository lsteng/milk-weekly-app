package com.example

import com.example.data.catalog.OfficialCatalog
import com.example.data.inventory.FamilyMartInventoryProvider
import com.example.data.inventory.HiLifeInventoryProvider
import com.example.data.inventory.InventoryProvider
import com.example.data.inventory.InventoryResult
import com.example.data.inventory.InventoryService
import com.example.data.inventory.ProductInventoryItem
import com.example.data.inventory.SevenElevenInventoryProvider
import com.example.data.inventory.StoreInventoryStatus
import com.example.data.inventory.StoreStockSummary
import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.model.OfficialProduct
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InventoryServiceTest {

    private fun sampleStore(channel: Channel, id: String = "node_100") = NearbyStore(
        id = id,
        channel = channel,
        name = "${channel.displayName} 站前門市",
        distanceMeters = 150,
        address = null,
        latitude = 25.0478,
        longitude = 121.5170,
    )

    @Test
    fun `cache reuses result within 10 minutes and refetches after expiration or forceRefresh`() = runTest {
        var now = 1_000_000L
        var callCount = 0
        val fakeProvider = object : InventoryProvider {
            override val supportedChannel = Channel.FAMILY_MART
            override suspend fun getInventory(store: NearbyStore, product: OfficialProduct) =
                InventoryResult.Available(quantity = 3, updatedAtMillis = now)

            override suspend fun getStoreInventory(store: NearbyStore, products: List<OfficialProduct>): StoreInventoryStatus {
                callCount++
                return StoreInventoryStatus.Loaded(
                    items = products.map { ProductInventoryItem(it, InventoryResult.Available(quantity = 3, updatedAtMillis = now)) },
                    fetchedAtMillis = now,
                    sourceLabel = store.channel.displayName,
                )
            }
        }

        val service = InventoryService(
            providersByChannel = mapOf(Channel.FAMILY_MART to fakeProvider),
            cacheTtlMillis = InventoryService.DEFAULT_CACHE_TTL_MILLIS,
            clock = { now },
        )
        val store = sampleStore(Channel.FAMILY_MART)

        // 第一次查詢
        val first = service.queryStoreInventory(store, experimentalEnabled = true, forceRefresh = false)
        assertTrue(first is StoreInventoryStatus.Loaded)
        assertEquals(1, callCount)

        // 9 分 59 秒後再次查詢 -> 命中快取，不重發請求
        now += (9 * 60 + 59) * 1000L
        val cached = service.queryStoreInventory(store, experimentalEnabled = true, forceRefresh = false)
        assertTrue(cached is StoreInventoryStatus.Loaded)
        assertEquals(1, callCount)

        // 手動強制重新整理 -> 重新請求
        val forced = service.queryStoreInventory(store, experimentalEnabled = true, forceRefresh = true)
        assertTrue(forced is StoreInventoryStatus.Loaded)
        assertEquals(2, callCount)

        // 超過 10 分鐘後 -> 快取失效，重新請求
        now += 10 * 60 * 1000L + 1L
        val expired = service.queryStoreInventory(store, experimentalEnabled = true, forceRefresh = false)
        assertTrue(expired is StoreInventoryStatus.Loaded)
        assertEquals(3, callCount)
    }

    @Test
    fun `experimental switch disabled makes zero provider calls and returns degraded`() = runTest {
        var anyCalled = 0
        val countingProvider = object : InventoryProvider {
            override suspend fun getInventory(store: NearbyStore, product: OfficialProduct): InventoryResult {
                anyCalled++
                return InventoryResult.Available(quantity = 5)
            }

            override suspend fun getStoreInventory(store: NearbyStore, products: List<OfficialProduct>): StoreInventoryStatus {
                anyCalled++
                return StoreInventoryStatus.Loaded(emptyList(), 0L, store.channel.displayName)
            }
        }

        val service = InventoryService(
            providersByChannel = mapOf(
                Channel.SEVEN_ELEVEN to countingProvider,
                Channel.FAMILY_MART to countingProvider,
                Channel.HI_LIFE to countingProvider,
            ),
        )

        listOf(Channel.SEVEN_ELEVEN, Channel.FAMILY_MART, Channel.HI_LIFE).forEach { ch ->
            val status = service.queryStoreInventory(
                store = sampleStore(ch, id = "store_${ch.id}"),
                experimentalEnabled = false,
            )
            assertTrue(status is StoreInventoryStatus.Degraded)
            val degraded = status as StoreInventoryStatus.Degraded
            assertEquals(InventoryResult.DEFAULT_FALLBACK_MESSAGE, degraded.userMessage)
            assertEquals(InventoryService.EXPERIMENTAL_DISABLED_REASON, degraded.debugReason)
        }
        assertEquals(0, anyCalled)
    }

    @Test
    fun `single channel failure degrades only that channel without affecting others`() = runTest {
        val throwingSevenEleven = object : InventoryProvider {
            override val supportedChannel = Channel.SEVEN_ELEVEN
            override suspend fun getInventory(store: NearbyStore, product: OfficialProduct): InventoryResult {
                error("Simulated network crash")
            }

            override suspend fun getStoreInventory(store: NearbyStore, products: List<OfficialProduct>): StoreInventoryStatus {
                throw RuntimeException("Simulated 7-11 timeout")
            }
        }
        val workingFamilyMart = object : InventoryProvider {
            override val supportedChannel = Channel.FAMILY_MART
            override suspend fun getInventory(store: NearbyStore, product: OfficialProduct) =
                InventoryResult.Available(quantity = 2)

            override suspend fun getStoreInventory(store: NearbyStore, products: List<OfficialProduct>): StoreInventoryStatus {
                return StoreInventoryStatus.Loaded(
                    items = products.take(2).map { ProductInventoryItem(it, InventoryResult.Available(quantity = 2)) },
                    fetchedAtMillis = 12345L,
                    sourceLabel = Channel.FAMILY_MART.displayName,
                )
            }
        }

        val service = InventoryService(
            providersByChannel = mapOf(
                Channel.SEVEN_ELEVEN to throwingSevenEleven,
                Channel.FAMILY_MART to workingFamilyMart,
                Channel.HI_LIFE to HiLifeInventoryProvider(),
            ),
        )

        val sevenStatus = service.queryStoreInventory(sampleStore(Channel.SEVEN_ELEVEN, "s7"), experimentalEnabled = true)
        val familyStatus = service.queryStoreInventory(sampleStore(Channel.FAMILY_MART, "sf"), experimentalEnabled = true)

        assertTrue(sevenStatus is StoreInventoryStatus.Degraded)
        assertEquals(InventoryResult.DEFAULT_FALLBACK_MESSAGE, (sevenStatus as StoreInventoryStatus.Degraded).userMessage)
        assertTrue(familyStatus is StoreInventoryStatus.Loaded)
        assertEquals(StoreStockSummary.IN_STOCK, (familyStatus as StoreInventoryStatus.Loaded).summary)
    }

    @Test
    fun `parse failure on malformed or schema-changed payload degrades safely`() {
        val provider = FamilyMartInventoryProvider()
        val store = sampleStore(Channel.FAMILY_MART)
        val products = OfficialCatalog.getProductsForChannel(Channel.FAMILY_MART)

        val malformed = provider.parseMapInventoryJson("{not-valid-json", store, products, 1000L)
        assertTrue(malformed is StoreInventoryStatus.Degraded)
        assertEquals(InventoryResult.DEFAULT_FALLBACK_MESSAGE, (malformed as StoreInventoryStatus.Degraded).userMessage)

        val missingData = provider.parseMapInventoryJson("""{"code":"1","items":[]}""", store, products, 1000L)
        assertTrue(missingData is StoreInventoryStatus.Degraded)

        val apiError = provider.parseMapInventoryJson("""{"code":"500","data":[]}""", store, products, 1000L)
        assertTrue(apiError is StoreInventoryStatus.Degraded)
    }

    @Test
    fun `unknown inventory is never treated as zero or out of stock`() {
        val products = OfficialCatalog.getProductsForChannel(Channel.FAMILY_MART)

        // 1. 全部品項皆未知 -> summary 必須為 UNKNOWN（絕非 OUT_OF_STOCK）
        val allUnknownLoaded = StoreInventoryStatus.Loaded(
            items = products.map { ProductInventoryItem(it, InventoryResult.Unknown()) },
            fetchedAtMillis = 5000L,
            sourceLabel = Channel.FAMILY_MART.displayName,
        )
        assertEquals(StoreStockSummary.UNKNOWN, allUnknownLoaded.summary)
        assertEquals(0, allUnknownLoaded.inStockCount)
        assertEquals(0, allUnknownLoaded.outOfStockCount)

        // 2. 部分品項有回傳 0、其餘未出現在 payload -> 未出現品項保持 Unknown，整體不誤判為缺貨
        val provider = FamilyMartInventoryProvider()
        val store = sampleStore(Channel.FAMILY_MART)
        val partialZeroJson = """
            {
              "code": "1",
              "data": [
                {
                  "name": "全家 站前門市",
                  "latitude": 25.0478,
                  "longitude": 121.5170,
                  "products": [
                    { "name": "瑞穗全脂鮮乳290ml", "qty": 0 }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = provider.parseMapInventoryJson(partialZeroJson, store, products, 9000L)
        assertTrue(parsed is StoreInventoryStatus.Loaded)
        val loaded = parsed as StoreInventoryStatus.Loaded
        assertEquals(1, loaded.outOfStockCount)
        assertTrue(loaded.unknownCount > 0)
        assertEquals(StoreStockSummary.UNKNOWN, loaded.summary)
    }

    @Test
    fun `default three channel providers honestly degrade without fabricating counts`() = runTest {
        val seven = SevenElevenInventoryProvider().getStoreInventory(
            sampleStore(Channel.SEVEN_ELEVEN),
            OfficialCatalog.getProductsForChannel(Channel.SEVEN_ELEVEN),
        )
        val family = FamilyMartInventoryProvider().getStoreInventory(
            sampleStore(Channel.FAMILY_MART),
            OfficialCatalog.getProductsForChannel(Channel.FAMILY_MART),
        )
        val hilife = HiLifeInventoryProvider().getStoreInventory(
            sampleStore(Channel.HI_LIFE),
            OfficialCatalog.getProductsForChannel(Channel.HI_LIFE),
        )

        assertTrue(seven is StoreInventoryStatus.Degraded)
        assertTrue((seven as StoreInventoryStatus.Degraded).debugReason.contains("MID_V"))
        assertTrue(family is StoreInventoryStatus.Degraded)
        assertTrue((family as StoreInventoryStatus.Degraded).debugReason.contains("ProjectCode"))
        assertTrue(hilife is StoreInventoryStatus.Degraded)
        assertTrue((hilife as StoreInventoryStatus.Degraded).debugReason.contains("HI_LIFE"))
    }
}
