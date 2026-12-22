package com.example.data.model

/**
 * 臺北市「鮮奶週報－生生喝鮮奶」七大合作通路定義。
 * 包含公開庫存查詢 App 套件名稱（已安裝時優先開啟）與公開網站備援網址，以及門市缺貨處理說明。
 */
enum class Channel(
    val id: String,
    val displayName: String,
    val shortName: String,
    val defaultIconUrl: String,
    val hasStockCheckEntry: Boolean,
    val stockCheckButtonLabel: String?,
    val stockCheckUrl: String?,
    val appPackageName: String?,
    val outOfStockGuidance: String,
) {
    SEVEN_ELEVEN(
        id = "7_eleven",
        displayName = "7-ELEVEN",
        shortName = "7-ELEVEN",
        defaultIconUrl = "https://milk.tp.edu.tw/storage/channels/x4GgqzF1eptxn2MkYIJSuM70FQNXIV38p9f0jqyb.png",
        hasStockCheckEntry = true,
        stockCheckButtonLabel = "開啟 7-ELEVEN OPENPOINT 查庫存",
        stockCheckUrl = "https://www.openpoint.com.tw/",
        appPackageName = "tw.net.pic.m.openpoint",
        outOfStockGuidance = "若門市缺貨，請以臺北市鮮奶週報官方或 7-ELEVEN 門市現場公告為準。",
    ),
    OK_MART(
        id = "ok_mart",
        displayName = "OK",
        shortName = "OK",
        defaultIconUrl = "https://milk.tp.edu.tw/storage/channels/eR5CGvZzc71FvQbUdSnBli93k56rvXgAzwxk7jor.png",
        hasStockCheckEntry = false,
        stockCheckButtonLabel = null,
        stockCheckUrl = null,
        appPackageName = null,
        outOfStockGuidance = "若門市缺貨，可於 OK 門市現場登記，待補貨後依門市通知領取。",
    ),
    FAMILY_MART(
        id = "family_mart",
        displayName = "全家",
        shortName = "全家",
        defaultIconUrl = "https://milk.tp.edu.tw/storage/channels/cPWSCLpbjDzZnSlzyNcKwcgFH1aSDgHdTnjF3zht.png",
        hasStockCheckEntry = true,
        stockCheckButtonLabel = "開啟全家 App / 官網查庫存",
        stockCheckUrl = "https://www.family.com.tw/",
        appPackageName = "grasea.familife",
        outOfStockGuidance = "若門市缺貨，請以臺北市鮮奶週報官方或全家門市現場公告為準。",
    ),
    PX_MART(
        id = "px_mart",
        displayName = "全聯福利中心",
        shortName = "全聯",
        defaultIconUrl = "https://milk.tp.edu.tw/storage/channels/tmWqXPtxRaXmU8Tbr5Sj7EpLJlORiAbXAJUArgDN.png",
        hasStockCheckEntry = false,
        stockCheckButtonLabel = null,
        stockCheckUrl = null,
        appPackageName = null,
        outOfStockGuidance = "若門市缺貨，建議改換全聯其他可兌換品項，或改至其他門市兌換。",
    ),
    SIMPLE_MART(
        id = "simple_mart",
        displayName = "美廉社Simple Mart",
        shortName = "美廉社",
        defaultIconUrl = "https://milk.tp.edu.tw/storage/channels/GtwHhiUMjRuSXSiSfgdHAGsESqSjxfBh4CyQyqr6.png",
        hasStockCheckEntry = false,
        stockCheckButtonLabel = null,
        stockCheckUrl = null,
        appPackageName = null,
        outOfStockGuidance = "若門市缺貨，建議改換美廉社其他可兌換品項，或改至其他門市兌換。",
    ),
    LE_JIA_KANG(
        id = "le_jia_kang",
        displayName = "樂家康超市",
        shortName = "樂家康",
        defaultIconUrl = "https://milk.tp.edu.tw/storage/channels/BjPh1pHZ482HUurlBvYfCH0q0eO92SohthWTGD5D.png",
        hasStockCheckEntry = false,
        stockCheckButtonLabel = null,
        stockCheckUrl = null,
        appPackageName = null,
        outOfStockGuidance = "若門市缺貨，請以臺北市鮮奶週報官方或樂家康超市門市現場公告為準。",
    ),
    HI_LIFE(
        id = "hi_life",
        displayName = "萊爾富",
        shortName = "萊爾富",
        defaultIconUrl = "https://milk.tp.edu.tw/storage/channels/MAainoe5jWR1g5StWCmhOixPQLlqMu3LuSfoR5wy.png",
        hasStockCheckEntry = true,
        stockCheckButtonLabel = "開啟萊爾富 Hi-Life VIP 查庫存",
        stockCheckUrl = "https://www.hilife.com.tw/",
        appPackageName = "com.hilife.vipapp",
        outOfStockGuidance = "若門市缺貨，可於萊爾富門市現場登記，待補貨後依門市通知領取。",
    );

    companion object {
        fun fromId(id: String): Channel? = entries.find { it.id == id }
    }
}

enum class ProductType(val label: String) {
    MILK("鮮乳"),
    SOY_MILK("豆漿 / 豆奶"),
}

data class OfficialProduct(
    val id: String,
    val name: String,
    val volume: String,
    val type: ProductType,
    val exchangeCountPerQuota: Int = 1,
    val imageUrl: String? = null,
) {
    val fullTitle: String
        get() = if (exchangeCountPerQuota > 1) {
            "${name}${volume}(可兌換${exchangeCountPerQuota}瓶)"
        } else {
            "${name}${volume}"
        }
}

data class ChannelProductEntry(
    val channel: Channel,
    val product: OfficialProduct,
)
