package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.catalog.OfficialCatalogParser
import com.example.data.catalog.OfficialCatalogSyncRepository
import com.example.data.model.Channel
import com.example.data.model.ProductType
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfficialCatalogSyncTest {

    private fun buildCompactOfficialFixtureJson(
        channelCount: Int = 7,
        productsPerChannel: Int = 8,
    ): String {
        val channelNames = listOf(
            "7-ELEVEN",
            "OK",
            "全家",
            "全聯福利中心",
            "美廉社Simple Mart",
            "樂家康超市",
            "萊爾富",
        ).take(channelCount)

        // 建立共 28 種品項（涵蓋鮮乳、豆漿、可兌換2瓶、相對路徑圖、localhost 圖、無圖占位）
        val catalogItems = (1..28).map { idx ->
            when (idx) {
                1 -> Triple("瑞穗全脂鮮乳", "290ml", "https://milk.tp.edu.tw/storage/products/sample_01.png")
                2 -> Triple("光泉無加糖鮮豆漿", "400ml", "/storage/products/sample_02.png")
                3 -> Triple("正康豆奶", "170ml(可兌換2瓶)", "http://localhost:8000/storage/products/sample_03.png")
                4 -> Triple("測試無圖鮮乳", "200ml", "")
                else -> {
                    val isSoy = idx % 3 == 0
                    val name = if (isSoy) "測試豆漿$idx" else "測試鮮乳$idx"
                    Triple(name, "${200 + idx}ml", "https://milk.tp.edu.tw/storage/products/sample_$idx.png")
                }
            }
        }

        val root = JSONArray()
        channelNames.forEachIndexed { chIdx, chName ->
            val productsArray = JSONArray()
            for (slot in 0 until productsPerChannel) {
                val prodIdx = (chIdx * 4 + slot) % catalogItems.size
                val (name, vol, img) = catalogItems[prodIdx]
                productsArray.put(
                    JSONObject().apply {
                        put("id", prodIdx + 100)
                        put("name", name)
                        put("volume", vol)
                        if (img.isNotEmpty()) {
                            put("image", img)
                        } else {
                            put("image", JSONObject.NULL)
                        }
                    },
                )
            }
            root.put(
                JSONObject().apply {
                    put("id", chIdx + 1)
                    put("name", chName)
                    put("products", productsArray)
                },
            )
        }
        return root.toString()
    }

    @Test
    fun `parseAndValidateChannelDataJson parses valid official fixture and normalizes URLs and exchange counts`() {
        val fixtureJson = buildCompactOfficialFixtureJson(channelCount = 7, productsPerChannel = 8)
        val result = OfficialCatalogParser.parseAndValidateChannelDataJson(
            rawJson = fixtureJson,
            updatedDateLabel = "2026-12-22",
            syncedAtMillis = 1_797_900_000_000L,
        )

        assertTrue("合法 fixture 應解析成功", result.isSuccess)
        val snapshot = result.getOrThrow()
        assertTrue(snapshot.isSyncedFromOfficial)
        assertEquals(7, snapshot.channelCount)
        assertEquals(28, snapshot.uniqueProductCount)
        assertEquals(56, snapshot.totalChannelProductCount)
        assertEquals("資料來源：臺北市鮮奶週報官方網站，更新於 2026-12-22", snapshot.dataSourceText)

        // 驗證已知內建品項保留穩定 ID 與官方 HTTPS 圖片
        val ruisui = snapshot.allUniqueProducts.first { it.name == "瑞穗全脂鮮乳" && it.volume == "290ml" }
        assertEquals("ruisui_whole_290", ruisui.id)
        assertEquals("https://milk.tp.edu.tw/storage/products/sample_01.png", ruisui.imageUrl)
        assertEquals(ProductType.MILK, ruisui.type)

        // 驗證相對路徑正確補上官方 origin，且正確辨識豆漿分類
        val soy = snapshot.allUniqueProducts.first { it.name == "光泉無加糖鮮豆漿" && it.volume == "400ml" }
        assertEquals("https://milk.tp.edu.tw/storage/products/sample_02.png", soy.imageUrl)
        assertEquals(ProductType.SOY_MILK, soy.type)

        // 驗證 (可兌換2瓶) 擷取、容量清理與 localhost 媒體網址修正
        val doubleBottle = snapshot.allUniqueProducts.first { it.name == "正康豆奶" }
        assertEquals("170ml", doubleBottle.volume)
        assertEquals(2, doubleBottle.exchangeCountPerQuota)
        assertEquals("https://milk.tp.edu.tw/storage/products/sample_03.png", doubleBottle.imageUrl)

        // 驗證缺圖品項 imageUrl 保持 null（UI 顯示預設占位）
        val missingImageItem = snapshot.allUniqueProducts.first { it.name == "測試無圖鮮乳" }
        assertNull(missingImageItem.imageUrl)

        // 驗證通路對應存在
        assertTrue(snapshot.getProductsForChannel(Channel.SEVEN_ELEVEN).isNotEmpty())
        assertTrue(snapshot.getProductsForChannel(Channel.SIMPLE_MART).isNotEmpty())
    }

    @Test
    fun `parseAndValidateChannelDataJson rejects malformed empty and abnormally shrunken payloads`() {
        val malformed = OfficialCatalogParser.parseAndValidateChannelDataJson(
            rawJson = "<html><body>Maintenance</body></html>",
            updatedDateLabel = "2026-12-22",
            syncedAtMillis = 1L,
        )
        assertTrue(malformed.isFailure)

        val emptyArray = OfficialCatalogParser.parseAndValidateChannelDataJson(
            rawJson = "[]",
            updatedDateLabel = "2026-12-22",
            syncedAtMillis = 1L,
        )
        assertTrue(emptyArray.isFailure)

        // 通路數驟減（僅 2 家 < MIN_VALID_CHANNELS）
        val tooFewChannels = OfficialCatalogParser.parseAndValidateChannelDataJson(
            rawJson = buildCompactOfficialFixtureJson(channelCount = 2, productsPerChannel = 15),
            updatedDateLabel = "2026-12-22",
            syncedAtMillis = 1L,
        )
        assertTrue(tooFewChannels.isFailure)

        // 通路-商品對應數驟減（7 家 × 2 項 = 14 < MIN_VALID_CHANNEL_PRODUCT_PAIRS）
        val tooFewProducts = OfficialCatalogParser.parseAndValidateChannelDataJson(
            rawJson = buildCompactOfficialFixtureJson(channelCount = 7, productsPerChannel = 2),
            updatedDateLabel = "2026-12-22",
            syncedAtMillis = 1L,
        )
        assertTrue(tooFewProducts.isFailure)
    }

    @Test
    fun `resolveOfficialMediaUrl handles https relative localhost and rejects blank or unsafe http`() {
        assertEquals(
            "https://milk.tp.edu.tw/storage/products/abc.png",
            OfficialCatalogParser.resolveOfficialMediaUrl("https://milk.tp.edu.tw/storage/products/abc.png"),
        )
        assertEquals(
            "https://milk.tp.edu.tw/storage/products/abc.png",
            OfficialCatalogParser.resolveOfficialMediaUrl("/storage/products/abc.png"),
        )
        assertEquals(
            "https://milk.tp.edu.tw/storage/products/abc.png",
            OfficialCatalogParser.resolveOfficialMediaUrl("http://localhost/storage/products/abc.png"),
        )
        assertNull(OfficialCatalogParser.resolveOfficialMediaUrl(""))
        assertNull(OfficialCatalogParser.resolveOfficialMediaUrl("null"))
        assertNull(OfficialCatalogParser.resolveOfficialMediaUrl("http://example.com/untrusted.png"))
    }

    @Test
    fun `repository falls back to built-in on missing or corrupted cache and respects 24h auto-sync interval`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheFile = File(context.filesDir, "official_catalog_cache.json")
        if (cacheFile.exists()) cacheFile.delete()

        var nowMillis = 1_797_900_000_000L
        val repo = OfficialCatalogSyncRepository(context, clock = { nowMillis })

        // 1. 無快取時回傳內建資料，且 shouldAutoSync = true
        val builtIn = repo.loadCachedOrBuiltIn()
        assertFalse(builtIn.isSyncedFromOfficial)
        assertEquals(7, builtIn.channelCount)
        assertEquals(36, builtIn.uniqueProductCount)
        assertEquals(89, builtIn.totalChannelProductCount)
        assertTrue(repo.shouldAutoSync(builtIn, nowMillis))

        // 2. 快取損毀時仍安全降級為內建資料，不拋例外
        cacheFile.writeText("{not-valid-json", Charsets.UTF_8)
        val afterCorrupt = repo.loadCachedOrBuiltIn()
        assertFalse(afterCorrupt.isSyncedFromOfficial)
        assertEquals(36, afterCorrupt.uniqueProductCount)

        // 3. 寫入有效快取後，可正確讀取且 24 小時內不觸發自動同步
        val validWrapper = JSONObject().apply {
            put("syncedAtMillis", nowMillis)
            put("updatedDateLabel", "2026-12-22")
            put("rawChannelDataJson", buildCompactOfficialFixtureJson(channelCount = 7, productsPerChannel = 8))
        }
        cacheFile.writeText(validWrapper.toString(), Charsets.UTF_8)

        val cached = repo.loadCachedOrBuiltIn()
        assertTrue(cached.isSyncedFromOfficial)
        assertEquals("2026-12-22", cached.updatedDateLabel)
        assertFalse(repo.shouldAutoSync(cached, nowMillis + 12L * 60L * 60L * 1000L))
        assertTrue(repo.shouldAutoSync(cached, nowMillis + OfficialCatalogSyncRepository.AUTO_SYNC_INTERVAL_MILLIS))

        cacheFile.delete()
    }
}
