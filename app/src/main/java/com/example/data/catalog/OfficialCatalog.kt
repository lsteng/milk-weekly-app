package com.example.data.catalog

import com.example.data.model.Channel
import com.example.data.model.ChannelProductEntry
import com.example.data.model.OfficialProduct
import com.example.data.model.ProductType

/**
 * 臺北市「鮮奶週報－生生喝鮮奶」內建官方品項資料。
 * 嚴格依據官方網站 page3.html 於 2026-12-21 核對之清單建置：
 * 共 7 大通路、89 筆通路－商品對應、36 種唯一品項，不任意增減或編造。
 */
object OfficialCatalog {
    const val OFFICIAL_HOME_URL = "https://milk.tp.edu.tw/"
    const val OFFICIAL_PRODUCTS_URL = "https://milk.tp.edu.tw/page3.html"
    const val DATA_UPDATE_DATE = "2026-12-21"
    const val DATA_SOURCE_TEXT = "資料來源：臺北市鮮奶週報官方網站 page3.html，資料更新日期：2026-12-21"

    // 36 種官方品項（嚴格核對）
    private val ruisuiWhole290 = OfficialProduct("ruisui_whole_290", "瑞穗全脂鮮乳", "290ml", ProductType.MILK)
    private val ruisuiLowFat290 = OfficialProduct("ruisui_lowfat_290", "瑞穗低脂鮮乳", "290ml", ProductType.MILK)
    private val ruisuiWhole230 = OfficialProduct("ruisui_whole_230", "瑞穗全脂鮮乳", "230ml", ProductType.MILK)
    private val ruisuiLowFat230 = OfficialProduct("ruisui_lowfat_230", "瑞穗低脂鮮乳", "230ml", ProductType.MILK)
    private val kuangchuanUnsweetSoy400 = OfficialProduct("kc_unsweet_soy_400", "光泉無加糖鮮豆漿", "400ml", ProductType.SOY_MILK)
    private val kuangchuanUnsweetBlackSoy400 = OfficialProduct("kc_unsweet_blacksoy_400", "光泉無加糖黑豆漿", "400ml", ProductType.SOY_MILK)
    private val uniSunUnsweetFiberSoy400 = OfficialProduct("unisun_unsweet_fiber_400", "統一陽光無加糖高纖豆漿", "400ml", ProductType.SOY_MILK)
    private val uniSunLowSugarFiberSoy400 = OfficialProduct("unisun_lowsugar_fiber_400", "統一陽光低糖高纖豆漿", "400ml", ProductType.SOY_MILK)
    private val uniSunUnsweetBlackSoy400 = OfficialProduct("unisun_unsweet_blacksoy_400", "統一陽光無加糖黑豆漿", "400ml", ProductType.SOY_MILK)
    private val ruxiangPure220 = OfficialProduct("ruxiang_pure_220", "乳香世家高品質純鮮乳", "220ml", ProductType.MILK)
    private val linfengyingWhole228 = OfficialProduct("lfy_whole_228", "林鳳營全脂鮮乳", "228ml", ProductType.MILK)
    private val xinpuFarmer380 = OfficialProduct("xinpu_farmer_380", "心樸好農鮮乳", "380ml", ProductType.MILK)
    private val imeiLactoseFreeWhole200 = OfficialProduct("imei_lactosefree_200", "義美無乳糖全脂鮮乳", "200ml", ProductType.MILK)
    private val imeiWhole290 = OfficialProduct("imei_whole_290", "義美全脂鮮乳", "290ml", ProductType.MILK)
    private val kuangchuanLowFat290 = OfficialProduct("kc_lowfat_290", "光泉低脂鮮乳", "290ml", ProductType.MILK)
    private val kuangchuanWhole290 = OfficialProduct("kc_whole_290", "光泉全脂鮮乳", "290ml", ProductType.MILK)
    private val wandanFarmer290 = OfficialProduct("wandan_farmer_290", "萬丹酪農戶限定鮮乳", "290ml", ProductType.MILK)
    private val imeiUnsweetFiberSoy400 = OfficialProduct("imei_unsweet_fiber_400", "義美無加糖高纖豆奶", "400ml", ProductType.SOY_MILK)
    private val imeiTradUnsweetSoy400 = OfficialProduct("imei_trad_unsweet_400", "義美古早傳統無糖豆奶", "400ml", ProductType.SOY_MILK)
    private val dachunUnsweetSoy375 = OfficialProduct("dachun_unsweet_375", "大醇豆無加糖豆漿", "375ml", ProductType.SOY_MILK)
    private val imeiWhole236 = OfficialProduct("imei_whole_236", "義美全脂鮮乳", "236ml", ProductType.MILK)
    private val linfengyingLowFat338 = OfficialProduct("lfy_lowfat_338", "林鳳營低脂鮮乳", "338ml", ProductType.MILK)
    private val linfengyingQuality338 = OfficialProduct("lfy_quality_338", "林鳳營高品質鮮乳", "338ml", ProductType.MILK)
    private val fuleFirstFresh300 = OfficialProduct("fule_first_300", "福樂一番鮮鮮乳", "300ml", ProductType.MILK)
    private val kuangchuanUnsweetRichSoy375 = OfficialProduct("kc_unsweet_rich_soy_375", "光泉無加糖濃豆漿", "375ml", ProductType.SOY_MILK)
    private val kuangchuanUnsweetRichBlackSoy375 = OfficialProduct("kc_unsweet_rich_blacksoy_375", "光泉無加糖濃黑豆漿", "375ml", ProductType.SOY_MILK)
    private val kuangchuanHighCalSoy450 = OfficialProduct("kc_highcal_soy_450", "光泉高鈣鮮豆漿", "450ml", ProductType.SOY_MILK)
    private val imeiTradLowSugarSoy400 = OfficialProduct("imei_trad_lowsugar_400", "義美古早傳統豆奶－低糖", "400ml", ProductType.SOY_MILK)
    private val dachunLowSugarSoy375 = OfficialProduct("dachun_lowsugar_375", "大醇豆低糖豆漿", "375ml", ProductType.SOY_MILK)
    private val xinpuMilk400 = OfficialProduct("xinpu_milk_400", "心樸鮮乳", "400ml", ProductType.MILK)
    private val muxuanGrassMilk380 = OfficialProduct("muxuan_grass_380", "牧選草鮮乳", "380ml", ProductType.MILK)
    private val zhengkangSoy170 = OfficialProduct("zk_soy_170", "正康豆奶", "170ml", ProductType.SOY_MILK, exchangeCountPerQuota = 2)
    private val zhengkangCalSoy170 = OfficialProduct("zk_cal_soy_170", "正康加鈣豆奶", "170ml", ProductType.SOY_MILK, exchangeCountPerQuota = 2)
    private val wandanFarmer200 = OfficialProduct("wandan_farmer_200", "萬丹酪農戶限定鮮乳", "200ml", ProductType.MILK)
    private val fuleFirstWhole200 = OfficialProduct("fule_first_whole_200", "福樂一番鮮全脂鮮乳", "200ml", ProductType.MILK)
    private val imeiWhole200 = OfficialProduct("imei_whole_200", "義美全脂鮮乳", "200ml", ProductType.MILK)

    val allUniqueProducts: List<OfficialProduct> = listOf(
        ruisuiWhole290,
        ruisuiLowFat290,
        ruisuiWhole230,
        ruisuiLowFat230,
        kuangchuanUnsweetSoy400,
        kuangchuanUnsweetBlackSoy400,
        uniSunUnsweetFiberSoy400,
        uniSunLowSugarFiberSoy400,
        uniSunUnsweetBlackSoy400,
        ruxiangPure220,
        linfengyingWhole228,
        xinpuFarmer380,
        imeiLactoseFreeWhole200,
        imeiWhole290,
        kuangchuanLowFat290,
        kuangchuanWhole290,
        wandanFarmer290,
        imeiUnsweetFiberSoy400,
        imeiTradUnsweetSoy400,
        dachunUnsweetSoy375,
        imeiWhole236,
        linfengyingLowFat338,
        linfengyingQuality338,
        fuleFirstFresh300,
        kuangchuanUnsweetRichSoy375,
        kuangchuanUnsweetRichBlackSoy375,
        kuangchuanHighCalSoy450,
        imeiTradLowSugarSoy400,
        dachunLowSugarSoy375,
        xinpuMilk400,
        muxuanGrassMilk380,
        zhengkangSoy170,
        zhengkangCalSoy170,
        wandanFarmer200,
        fuleFirstWhole200,
        imeiWhole200,
    )

    val productsByChannel: Map<Channel, List<OfficialProduct>> = linkedMapOf(
        // 7-ELEVEN (9)
        Channel.SEVEN_ELEVEN to listOf(
            ruisuiWhole290,
            ruisuiLowFat290,
            kuangchuanUnsweetSoy400,
            kuangchuanUnsweetBlackSoy400,
            uniSunUnsweetFiberSoy400,
            uniSunLowSugarFiberSoy400,
            uniSunUnsweetBlackSoy400,
            ruxiangPure220,
            linfengyingWhole228,
        ),
        // OK (10)
        Channel.OK_MART to listOf(
            ruisuiWhole230,
            ruisuiLowFat230,
            kuangchuanUnsweetSoy400,
            kuangchuanUnsweetBlackSoy400,
            uniSunUnsweetFiberSoy400,
            uniSunLowSugarFiberSoy400,
            xinpuFarmer380,
            imeiLactoseFreeWhole200,
            imeiWhole290,
            kuangchuanLowFat290,
        ),
        // 全家 (13)
        Channel.FAMILY_MART to listOf(
            ruisuiWhole290,
            ruisuiLowFat290,
            kuangchuanUnsweetSoy400,
            kuangchuanUnsweetBlackSoy400,
            uniSunUnsweetFiberSoy400,
            uniSunLowSugarFiberSoy400,
            imeiWhole290,
            kuangchuanLowFat290,
            kuangchuanWhole290,
            wandanFarmer290,
            imeiUnsweetFiberSoy400,
            imeiTradUnsweetSoy400,
            dachunUnsweetSoy375,
        ),
        // 全聯福利中心 (19)
        Channel.PX_MART to listOf(
            ruisuiWhole230,
            ruisuiLowFat230,
            kuangchuanUnsweetSoy400,
            kuangchuanUnsweetBlackSoy400,
            uniSunUnsweetFiberSoy400,
            uniSunLowSugarFiberSoy400,
            imeiLactoseFreeWhole200,
            imeiWhole236,
            linfengyingLowFat338,
            linfengyingQuality338,
            fuleFirstFresh300,
            kuangchuanUnsweetRichSoy375,
            kuangchuanUnsweetRichBlackSoy375,
            kuangchuanHighCalSoy450,
            imeiTradLowSugarSoy400,
            dachunUnsweetSoy375,
            dachunLowSugarSoy375,
            xinpuMilk400,
            muxuanGrassMilk380,
        ),
        // 美廉社Simple Mart (10)
        Channel.SIMPLE_MART to listOf(
            kuangchuanUnsweetSoy400,
            kuangchuanUnsweetBlackSoy400,
            uniSunUnsweetFiberSoy400,
            uniSunLowSugarFiberSoy400,
            imeiLactoseFreeWhole200,
            zhengkangSoy170,
            zhengkangCalSoy170,
            wandanFarmer200,
            fuleFirstWhole200,
            imeiWhole200,
        ),
        // 樂家康超市 (14)
        Channel.LE_JIA_KANG to listOf(
            ruisuiWhole230,
            ruisuiLowFat230,
            kuangchuanUnsweetSoy400,
            kuangchuanUnsweetBlackSoy400,
            uniSunUnsweetFiberSoy400,
            uniSunLowSugarFiberSoy400,
            imeiLactoseFreeWhole200,
            xinpuFarmer380,
            imeiWhole290,
            kuangchuanLowFat290,
            kuangchuanWhole290,
            wandanFarmer290,
            dachunUnsweetSoy375,
            muxuanGrassMilk380,
        ),
        // 萊爾富 (14)
        Channel.HI_LIFE to listOf(
            ruisuiWhole290,
            ruisuiLowFat290,
            ruxiangPure220,
            linfengyingWhole228,
            kuangchuanLowFat290,
            kuangchuanWhole290,
            fuleFirstFresh300,
            kuangchuanUnsweetSoy400,
            kuangchuanUnsweetBlackSoy400,
            uniSunUnsweetFiberSoy400,
            uniSunLowSugarFiberSoy400,
            kuangchuanUnsweetRichSoy375,
            kuangchuanUnsweetRichBlackSoy375,
            muxuanGrassMilk380,
        ),
    )

    val allChannelProductEntries: List<ChannelProductEntry> =
        productsByChannel.flatMap { (channel, products) ->
            products.map { product -> ChannelProductEntry(channel, product) }
        }

    val totalChannelProductCount: Int
        get() = allChannelProductEntries.size // 89

    val uniqueProductCount: Int
        get() = allUniqueProducts.size // 36

    fun getProductsForChannel(channel: Channel): List<OfficialProduct> =
        productsByChannel[channel].orEmpty()

    fun getChannelsForProduct(productId: String): List<Channel> =
        productsByChannel.filterValues { list -> list.any { it.id == productId } }.keys.toList()

    fun findProductById(productId: String): OfficialProduct? =
        allUniqueProducts.find { it.id == productId }
}
