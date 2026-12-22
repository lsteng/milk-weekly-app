package com.example

import com.example.data.catalog.OfficialCatalog
import com.example.data.inventory.InventoryResult
import com.example.data.inventory.NoVerifiedInventoryProvider
import com.example.data.model.Channel
import com.example.data.model.NearbyStore
import com.example.data.nearby.ChannelMatcher
import com.example.util.TaipeiDateUtil
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialCatalogTest {

    @Test
    fun verifyExactOfficialCountsAndChannels() {
        assertEquals(7, Channel.entries.size)
        assertEquals(89, OfficialCatalog.totalChannelProductCount)
        assertEquals(36, OfficialCatalog.uniqueProductCount)

        assertEquals(9, OfficialCatalog.getProductsForChannel(Channel.SEVEN_ELEVEN).size)
        assertEquals(10, OfficialCatalog.getProductsForChannel(Channel.OK_MART).size)
        assertEquals(13, OfficialCatalog.getProductsForChannel(Channel.FAMILY_MART).size)
        assertEquals(19, OfficialCatalog.getProductsForChannel(Channel.PX_MART).size)
        assertEquals(10, OfficialCatalog.getProductsForChannel(Channel.SIMPLE_MART).size)
        assertEquals(14, OfficialCatalog.getProductsForChannel(Channel.LE_JIA_KANG).size)
        assertEquals(14, OfficialCatalog.getProductsForChannel(Channel.HI_LIFE).size)

        val simpleMart = OfficialCatalog.getProductsForChannel(Channel.SIMPLE_MART)
        val doubleBottleItems = simpleMart.filter { it.exchangeCountPerQuota == 2 }
        assertEquals(2, doubleBottleItems.size)
        assertTrue(doubleBottleItems.any { it.name == "正康豆奶" && it.volume == "170ml" })
        assertTrue(doubleBottleItems.any { it.name == "正康加鈣豆奶" && it.volume == "170ml" })
    }

    @Test
    fun verifyAllBuiltInProductsHaveOfficialImageUrls() {
        val products = OfficialCatalog.allUniqueProducts
        assertEquals(36, products.size)
        products.forEach { product ->
            val url = product.imageUrl
            assertTrue(
                "品項 ${product.fullTitle} 缺少官方圖片網址",
                !url.isNullOrBlank() && url.startsWith("https://milk.tp.edu.tw/storage/products/"),
            )
            assertTrue(
                "品項 ${product.fullTitle} 圖片格式應為 png/jpg/webp",
                url!!.endsWith(".png") || url.endsWith(".jpg") || url.endsWith(".webp"),
            )
        }
        // 每個不同品項對應的官方圖片連結皆已精確核對，沒有誤填空白或重複覆寫所有品項
        assertEquals(36, products.mapNotNull { it.imageUrl }.distinct().size)
    }

    @Test
    fun verifyAllSevenBuiltInChannelsHaveOfficialIconUrls() {
        val iconUrls = OfficialCatalog.defaultChannelIconUrls
        assertEquals(7, iconUrls.size)
        Channel.entries.forEach { channel ->
            val url = iconUrls[channel]
            assertTrue(
                "通路 ${channel.displayName} 缺少官方通路 icon URL",
                !url.isNullOrBlank() && url.startsWith("https://milk.tp.edu.tw/storage/channels/") && url.endsWith(".png"),
            )
        }
        assertEquals(7, iconUrls.values.distinct().size)
    }

    @Test
    fun verifyChannelMatcherRecognizesSevenChannelsOnly() {
        assertEquals(Channel.SEVEN_ELEVEN, ChannelMatcher.match(mapOf("name" to "7-ELEVEN 市府門市")))
        assertEquals(Channel.OK_MART, ChannelMatcher.match(mapOf("brand" to "OK超商")))
        assertEquals(Channel.FAMILY_MART, ChannelMatcher.match(mapOf("name" to "FamilyMart 全家大安店")))
        assertEquals(Channel.PX_MART, ChannelMatcher.match(mapOf("name" to "全聯福利中心 忠孝店")))
        assertEquals(Channel.SIMPLE_MART, ChannelMatcher.match(mapOf("brand" to "美廉社 Simple Mart")))
        assertEquals(Channel.LE_JIA_KANG, ChannelMatcher.match(mapOf("name" to "樂家康超市 信義店")))
        assertEquals(Channel.HI_LIFE, ChannelMatcher.match(mapOf("brand" to "Hi-Life 萊爾富")))
        assertNull(ChannelMatcher.match(mapOf("name" to "家樂福超市")))
        assertNull(ChannelMatcher.match(mapOf("name" to "Bookstore")))
    }

    @Test
    fun verifyNoVerifiedInventoryProviderReturnsUnknown() = runTest {
        val provider = NoVerifiedInventoryProvider()
        val store = NearbyStore(
            id = "node_1",
            channel = Channel.SEVEN_ELEVEN,
            name = "7-ELEVEN 測試門市",
            distanceMeters = 120,
            address = null,
            latitude = 25.033,
            longitude = 121.565,
        )
        val product = OfficialCatalog.getProductsForChannel(Channel.SEVEN_ELEVEN).first()
        val result = provider.getInventory(store, product)
        assertTrue(result is InventoryResult.Unknown)
        assertEquals("庫存請至通路 App 查詢", (result as InventoryResult.Unknown).message)
    }

    @Test
    fun verifyTaipeiBonusWeekOverlap() {
        val monday = TaipeiDateUtil.parseIsoDate("2026-12-21")!!
        val week = TaipeiDateUtil.currentWeekWindow(monday)
        assertEquals("2026-12-21", week.weekStartIso)
        assertEquals("2026-12-27", week.weekEndIso)
        assertEquals(7, week.remainingDaysInclusive)
        assertTrue(TaipeiDateUtil.isBonusActiveForWeek(week, "2026-12-21", "2026-12-27"))
        assertTrue(!TaipeiDateUtil.isBonusActiveForWeek(week, "2026-12-28", "2027-01-03"))
    }
}
