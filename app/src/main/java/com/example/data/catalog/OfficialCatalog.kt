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
    const val OFFICIAL_ANNOUNCEMENTS_URL = "https://milk.tp.edu.tw/page2.html"
    const val OFFICIAL_ANNOUNCEMENTS_API_URL = "https://milk.tp.edu.tw/api/announcements"
    const val OFFICIAL_PRODUCTS_URL = "https://milk.tp.edu.tw/page3.html"
    const val OFFICIAL_CHANNEL_DATA_API_URL = "https://milk.tp.edu.tw/api/channel-data"
    const val NTPC_WELFARE_MILK_URL =
        "https://welfare.ntpc.gov.tw/viewService/show/268437687?actionName=list6&fromOpa=1"
    const val NTPC_MILK_HOME_URL = "https://milk.ntpc.edu.tw/"
    const val PRIVACY_POLICY_URL = "https://github.com/lsteng/milk-weekly-app/blob/main/PRIVACY.md"
    const val GITHUB_REPO_URL = "https://github.com/lsteng/milk-weekly-app"
    const val DATA_UPDATE_DATE = "2026-12-21"
    const val DATA_SOURCE_TEXT = "資料來源：臺北市鮮奶週報官方網站 page3.html，資料更新日期：2026-12-21（內建核對）"
    const val IMAGE_ATTRIBUTION_TEXT = "圖片來源：臺北市鮮奶週報官方網站，僅供辨識"

    // 7 大通路官方圖示 URL（核對自 https://milk.tp.edu.tw/api/channel-data）
    val defaultChannelIconUrls: Map<Channel, String> =
        Channel.entries.associateWith { it.defaultIconUrl }

    // 36 種官方品項（嚴格核對，含官方網站 page3.html / api/channel-data 對應之正式商品圖 URL）
    private val ruisuiWhole290 = OfficialProduct(
        id = "ruisui_whole_290",
        name = "瑞穗全脂鮮乳",
        volume = "290ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/xBUxj9PXGFLrI2egzcZEfAJBL2B4FSxDuo3krUqa.png",
    )
    private val ruisuiLowFat290 = OfficialProduct(
        id = "ruisui_lowfat_290",
        name = "瑞穗低脂鮮乳",
        volume = "290ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/LiAkt5GzGijCKe0hC2wGvpc4wAeJqsfHi9vFfAMK.png",
    )
    private val ruisuiWhole230 = OfficialProduct(
        id = "ruisui_whole_230",
        name = "瑞穗全脂鮮乳",
        volume = "230ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/KPVD9OB9PShP1pS1frrxO7oXRiCBFb2LAW8K0ka8.png",
    )
    private val ruisuiLowFat230 = OfficialProduct(
        id = "ruisui_lowfat_230",
        name = "瑞穗低脂鮮乳",
        volume = "230ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/vGfnA0eMHq9ZhD5tFbPwhNfSad8boZGyV2jlM2vu.png",
    )
    private val kuangchuanUnsweetSoy400 = OfficialProduct(
        id = "kc_unsweet_soy_400",
        name = "光泉無加糖鮮豆漿",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/dX3Me3IksBAoJKMBHtHfYkSDxgj1U8UxjHP7dEg2.png",
    )
    private val kuangchuanUnsweetBlackSoy400 = OfficialProduct(
        id = "kc_unsweet_blacksoy_400",
        name = "光泉無加糖黑豆漿",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/KMcwTYFInn1a7Baa3ChHYlNogP0VO0waKlEkOgt5.png",
    )
    private val uniSunUnsweetFiberSoy400 = OfficialProduct(
        id = "unisun_unsweet_fiber_400",
        name = "統一陽光無加糖高纖豆漿",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/3TfQl9owd0aLTHhlhoCRvTEDi3ymFNKICERgbBfH.png",
    )
    private val uniSunLowSugarFiberSoy400 = OfficialProduct(
        id = "unisun_lowsugar_fiber_400",
        name = "統一陽光低糖高纖豆漿",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/CxuLbzYNflHpPeg9XQrY8JcCwsxLLzJ8TFLihHSI.png",
    )
    private val uniSunUnsweetBlackSoy400 = OfficialProduct(
        id = "unisun_unsweet_blacksoy_400",
        name = "統一陽光無加糖黑豆漿",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/pKyx3RAL5Dt1hPqNvhRZn1fIDbKfJmqkv5tEPiSt.png",
    )
    private val ruxiangPure220 = OfficialProduct(
        id = "ruxiang_pure_220",
        name = "乳香世家高品質純鮮乳",
        volume = "220ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/JqNeruccHLQ5iUiSyUpUPfp9fAUUzaEiBn3PFvuP.png",
    )
    private val linfengyingWhole228 = OfficialProduct(
        id = "lfy_whole_228",
        name = "林鳳營全脂鮮乳",
        volume = "228ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/nNe9eroyFlfdIvMy8AE4VwZIUPityB25zhd8pAmY.png",
    )
    private val xinpuFarmer380 = OfficialProduct(
        id = "xinpu_farmer_380",
        name = "心樸好農鮮乳",
        volume = "380ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/5hXl6GQvCUFsD9DkzYonnwgA3HfmJvE3EjX2ltzy.png",
    )
    private val imeiLactoseFreeWhole200 = OfficialProduct(
        id = "imei_lactosefree_200",
        name = "義美無乳糖全脂鮮乳",
        volume = "200ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/SAERTLAj0DzegDtZqf8DJXZWAKXT3kN4BJEEQq3i.png",
    )
    private val imeiWhole290 = OfficialProduct(
        id = "imei_whole_290",
        name = "義美全脂鮮乳",
        volume = "290ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/YcAZYr4tUsUFakQQNA33YWQFYilmrkQ1hibgjije.png",
    )
    private val kuangchuanLowFat290 = OfficialProduct(
        id = "kc_lowfat_290",
        name = "光泉低脂鮮乳",
        volume = "290ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/Apy2UXFvosCSdpbsi91ECwtQLEjMQWeR0wWJKUhx.png",
    )
    private val kuangchuanWhole290 = OfficialProduct(
        id = "kc_whole_290",
        name = "光泉全脂鮮乳",
        volume = "290ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/zR4ce9an6HEmcp8zSW35TFGm7H5SuxPq216l61kp.png",
    )
    private val wandanFarmer290 = OfficialProduct(
        id = "wandan_farmer_290",
        name = "萬丹酪農戶限定鮮乳",
        volume = "290ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/eFNVWH0k3tWjfuVOe2klPTv1Cuzv8Gnxd8XXPrRp.png",
    )
    private val imeiUnsweetFiberSoy400 = OfficialProduct(
        id = "imei_unsweet_fiber_400",
        name = "義美無加糖高纖豆奶",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/VOoUoRzVmiD6HLoxeTLwWwuVEbALusPOMWUcjC1r.png",
    )
    private val imeiTradUnsweetSoy400 = OfficialProduct(
        id = "imei_trad_unsweet_400",
        name = "義美古早傳統無糖豆奶",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/wEMc2v41ztvy2IkFQqkbtCuTEiZib2Rhssp7XnTW.png",
    )
    private val dachunUnsweetSoy375 = OfficialProduct(
        id = "dachun_unsweet_375",
        name = "大醇豆無加糖豆漿",
        volume = "375ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/XuxrJznVzFYI6JRbRMpyYVT5LZqqRH5OHsuDA88E.png",
    )
    private val imeiWhole236 = OfficialProduct(
        id = "imei_whole_236",
        name = "義美全脂鮮乳",
        volume = "236ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/1fMrmJbv9mtUdVx9dsv3bO1qYzVB4TQiNyagT6X1.png",
    )
    private val linfengyingLowFat338 = OfficialProduct(
        id = "lfy_lowfat_338",
        name = "林鳳營低脂鮮乳",
        volume = "338ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/UrpzmMavJZ9lYjaVtJLepa2I0n89qCjJQ3nlzBxq.png",
    )
    private val linfengyingQuality338 = OfficialProduct(
        id = "lfy_quality_338",
        name = "林鳳營高品質鮮乳",
        volume = "338ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/uFpDGtLNS38m0rpzoPbE4bJXd5mqTO1jeQPjkNGR.png",
    )
    private val fuleFirstFresh300 = OfficialProduct(
        id = "fule_first_300",
        name = "福樂一番鮮鮮乳",
        volume = "300ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/Rkx3HlgHKylTm1rujv0MfzbzR5AHmUR1IiHyDp0u.png",
    )
    private val kuangchuanUnsweetRichSoy375 = OfficialProduct(
        id = "kc_unsweet_rich_soy_375",
        name = "光泉無加糖濃豆漿",
        volume = "375ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/lMrVpCupAmPQKFkg1Q8c4O7iFajbfBwdALL8yG5m.png",
    )
    private val kuangchuanUnsweetRichBlackSoy375 = OfficialProduct(
        id = "kc_unsweet_rich_blacksoy_375",
        name = "光泉無加糖濃黑豆漿",
        volume = "375ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/pKOaR3xjsC82foeGIxXb6tBIdxo7bxUzp8vBJTMX.png",
    )
    private val kuangchuanHighCalSoy450 = OfficialProduct(
        id = "kc_highcal_soy_450",
        name = "光泉高鈣鮮豆漿",
        volume = "450ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/o2qNtjMAbuFsYVetna2sCazzLrO1oqGaIcOdtCM0.png",
    )
    private val imeiTradLowSugarSoy400 = OfficialProduct(
        id = "imei_trad_lowsugar_400",
        name = "義美古早傳統豆奶－低糖",
        volume = "400ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/gNOTXp3jjRelfP71zwXsWG84qX5VLd05ETNvLc4u.png",
    )
    private val dachunLowSugarSoy375 = OfficialProduct(
        id = "dachun_lowsugar_375",
        name = "大醇豆低糖豆漿",
        volume = "375ml",
        type = ProductType.SOY_MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/scdmZ88mYK4PISXhXiA0byDxj6fqnte2o2wCcK2b.png",
    )
    private val xinpuMilk400 = OfficialProduct(
        id = "xinpu_milk_400",
        name = "心樸鮮乳",
        volume = "400ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/BiT86z4QqBDkZ2H2CtFYLLBgn7kvEEf5ZNzcIYJA.png",
    )
    private val muxuanGrassMilk380 = OfficialProduct(
        id = "muxuan_grass_380",
        name = "牧選草鮮乳",
        volume = "380ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/UQVFv0OpHIAoegzAaZawewID3j6ECmFKUzbyJQe4.png",
    )
    private val zhengkangSoy170 = OfficialProduct(
        id = "zk_soy_170",
        name = "正康豆奶",
        volume = "170ml",
        type = ProductType.SOY_MILK,
        exchangeCountPerQuota = 2,
        imageUrl = "https://milk.tp.edu.tw/storage/products/wYsL9BKQ98rCGjNliRoZ8coYFUx9UAZQ7X1Sl1FX.png",
    )
    private val zhengkangCalSoy170 = OfficialProduct(
        id = "zk_cal_soy_170",
        name = "正康加鈣豆奶",
        volume = "170ml",
        type = ProductType.SOY_MILK,
        exchangeCountPerQuota = 2,
        imageUrl = "https://milk.tp.edu.tw/storage/products/OLPnyuf71bDCtN3eGS4g52Yi6cf0g5pNy2DPliFU.png",
    )
    private val wandanFarmer200 = OfficialProduct(
        id = "wandan_farmer_200",
        name = "萬丹酪農戶限定鮮乳",
        volume = "200ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/GMxsxTHO3s7faOLGpLAGQ7ixxaSILdd2NMBlkes9.png",
    )
    private val fuleFirstWhole200 = OfficialProduct(
        id = "fule_first_whole_200",
        name = "福樂一番鮮全脂鮮乳",
        volume = "200ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/i4eAufx75cFSbmLCHYT1RmhdR4NbEr6hLyd2zW4P.png",
    )
    private val imeiWhole200 = OfficialProduct(
        id = "imei_whole_200",
        name = "義美全脂鮮乳",
        volume = "200ml",
        type = ProductType.MILK,
        imageUrl = "https://milk.tp.edu.tw/storage/products/FvSk3cEpv9xtji1qHcN8p0KTf8IAVK7tiX9TgIla.png",
    )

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
