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
        includeChannelImages: Boolean = true,
        omitImageForChannelName: String? = null,
    ): String {
        val channelSpecs = listOf(
            "7-ELEVEN" to "https://milk.tp.edu.tw/storage/channels/ch_711.png",
            "OK" to "/storage/channels/ch_ok.png",
            "全家" to "http://localhost:8000/storage/channels/ch_family.png",
            "全聯福利中心" to "https://milk.tp.edu.tw/storage/channels/ch_px.png",
            "美廉社Simple Mart" to "https://milk.tp.edu.tw/storage/channels/ch_simple.png",
            "樂家康超市" to "https://milk.tp.edu.tw/storage/channels/ch_lejia.png",
            "萊爾富" to "https://milk.tp.edu.tw/storage/channels/ch_hilife.png",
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
        channelSpecs.forEachIndexed { chIdx, (chName, chImg) ->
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
                    if (includeChannelImages && chName != omitImageForChannelName) {
                        put("image", chImg)
                    }
                    put("products", productsArray)
                },
            )
        }
        return root.toString()
    }

    @Test
    fun `parseAndValidateChannelDataJson preserves channel icon URLs and normalizes product fields`() {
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

        // 驗證 7 個通路官方 icon URL 皆保留並正確正規化（HTTPS / 相對路徑 / localhost）
        assertEquals(7, snapshot.channelIconUrls.size)
        assertEquals(
            "https://milk.tp.edu.tw/storage/channels/ch_711.png",
            snapshot.getChannelIconUrl(Channel.SEVEN_ELEVEN),
        )
        assertEquals(
            "https://milk.tp.edu.tw/storage/channels/ch_ok.png",
            snapshot.getChannelIconUrl(Channel.OK_MART),
        )
        assertEquals(
            "https://milk.tp.edu.tw/storage/channels/ch_family.png",
            snapshot.getChannelIconUrl(Channel.FAMILY_MART),
        )
        assertEquals(
            "https://milk.tp.edu.tw/storage/channels/ch_hilife.png",
            snapshot.getChannelIconUrl(Channel.HI_LIFE),
        )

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
    }

    @Test
    fun `getChannelIconUrlByName normalizes store and channel variants and degrades cleanly on unknown or missing`() {
        val fixtureJson = buildCompactOfficialFixtureJson(
            channelCount = 7,
            productsPerChannel = 8,
            includeChannelImages = true,
            omitImageForChannelName = "樂家康超市",
        )
        val snapshot = OfficialCatalogParser.parseAndValidateChannelDataJson(
            rawJson = fixtureJson,
            updatedDateLabel = "2026-12-22",
            syncedAtMillis = 1_797_900_000_000L,
        ).getOrThrow()

        // 支援各種實際門市／通路寫法對應至官方通路 icon
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_711.png", snapshot.getChannelIconUrlByName("7-ELEVEN"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_711.png", snapshot.getChannelIconUrlByName("統一超商 站前門市"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_711.png", snapshot.getChannelIconUrlByName("7－11 市府店"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_family.png", snapshot.getChannelIconUrlByName("全家便利商店"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_family.png", snapshot.getChannelIconUrlByName("FamilyMart 大安店"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_hilife.png", snapshot.getChannelIconUrlByName("萊爾富"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_hilife.png", snapshot.getChannelIconUrlByName("Hi-Life 公園店"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_ok.png", snapshot.getChannelIconUrlByName("OK超商"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_px.png", snapshot.getChannelIconUrlByName("全聯福利中心 館前店"))
        assertEquals("https://milk.tp.edu.tw/storage/channels/ch_simple.png", snapshot.getChannelIconUrlByName("美廉社 Simple Mart"))

        // 缺圖通路（樂家康超市省略 image 欄位）與未知通路皆回傳 null 供 UI 降級顯示文字徽章
        assertNull(snapshot.getChannelIconUrl(Channel.LE_JIA_KANG))
        assertNull(snapshot.getChannelIconUrlByName("樂家康超市"))
        assertNull(snapshot.getChannelIconUrlByName("家樂福超市"))
        assertNull(snapshot.getChannelIconUrlByName(""))
        assertNull(snapshot.getChannelIconUrlByName(null))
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

        val tooFewChannels = OfficialCatalogParser.parseAndValidateChannelDataJson(
            rawJson = buildCompactOfficialFixtureJson(channelCount = 2, productsPerChannel = 15),
            updatedDateLabel = "2026-12-22",
            syncedAtMillis = 1L,
        )
        assertTrue(tooFewChannels.isFailure)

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
            "https://milk.tp.edu.tw/storage/channels/abc.png",
            OfficialCatalogParser.resolveOfficialMediaUrl("/storage/channels/abc.png"),
        )
        assertEquals(
            "https://milk.tp.edu.tw/storage/channels/abc.png",
            OfficialCatalogParser.resolveOfficialMediaUrl("http://localhost/storage/channels/abc.png"),
        )
        assertNull(OfficialCatalogParser.resolveOfficialMediaUrl(""))
        assertNull(OfficialCatalogParser.resolveOfficialMediaUrl("null"))
        assertNull(OfficialCatalogParser.resolveOfficialMediaUrl("http://example.com/untrusted.png"))
    }

    @Test
    fun `repository handles built-in default icons, legacy cache without channel icons, and 24h sync interval`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheFile = File(context.filesDir, "official_catalog_cache.json")
        if (cacheFile.exists()) cacheFile.delete()

        val nowMillis = 1_797_900_000_000L
        val repo = OfficialCatalogSyncRepository(context, clock = { nowMillis })

        // 1. 無快取時回傳內建資料（已內建 7 個官方通路 icon URL），且 shouldAutoSync = true
        val builtIn = repo.loadCachedOrBuiltIn()
        assertFalse(builtIn.isSyncedFromOfficial)
        assertEquals(7, builtIn.channelCount)
        assertEquals(7, builtIn.channelIconUrls.size)
        assertEquals(36, builtIn.uniqueProductCount)
        assertEquals(89, builtIn.totalChannelProductCount)
        assertTrue(repo.shouldAutoSync(builtIn, nowMillis))

        // 2. 快取損毀時仍安全降級為內建資料，不拋例外
        cacheFile.writeText("{not-valid-json", Charsets.UTF_8)
        val afterCorrupt = repo.loadCachedOrBuiltIn()
        assertFalse(afterCorrupt.isSyncedFromOfficial)
        assertEquals(7, afterCorrupt.channelIconUrls.size)

        // 3. 舊快取缺少通路 image 欄位時：可正常讀取不崩潰、缺圖通路為 null（UI 降級顯示文字徽章），且觸發下次同步補上
        val legacyWrapper = JSONObject().apply {
            put("syncedAtMillis", nowMillis)
            put("updatedDateLabel", "2026-12-21")
            put(
                "rawChannelDataJson",
                buildCompactOfficialFixtureJson(channelCount = 7, productsPerChannel = 8, includeChannelImages = false),
            )
        }
        cacheFile.writeText(legacyWrapper.toString(), Charsets.UTF_8)

        val legacyCached = repo.loadCachedOrBuiltIn()
        assertTrue(legacyCached.isSyncedFromOfficial)
        assertTrue(legacyCached.channelIconUrls.isEmpty())
        assertNull(legacyCached.getChannelIconUrl(Channel.SEVEN_ELEVEN))
        assertTrue("舊快取缺通路 icon 應觸發下次同步補上", repo.shouldAutoSync(legacyCached, nowMillis + 60_000L))

        // 4. 含完整通路 icon 的快取：可正確讀取且 24 小時內不重複觸發同步
        val validWrapper = JSONObject().apply {
            put("syncedAtMillis", nowMillis)
            put("updatedDateLabel", "2026-12-22")
            put(
                "rawChannelDataJson",
                buildCompactOfficialFixtureJson(channelCount = 7, productsPerChannel = 8, includeChannelImages = true),
            )
        }
        cacheFile.writeText(validWrapper.toString(), Charsets.UTF_8)

        val cached = repo.loadCachedOrBuiltIn()
        assertTrue(cached.isSyncedFromOfficial)
        assertEquals("2026-12-22", cached.updatedDateLabel)
        assertEquals(7, cached.channelIconUrls.size)
        assertFalse(repo.shouldAutoSync(cached, nowMillis + 12L * 60L * 60L * 1000L))
        assertTrue(repo.shouldAutoSync(cached, nowMillis + OfficialCatalogSyncRepository.AUTO_SYNC_INTERVAL_MILLIS))

        cacheFile.delete()
    }
}
