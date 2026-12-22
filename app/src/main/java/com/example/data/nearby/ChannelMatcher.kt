package com.example.data.nearby

import com.example.data.model.Channel

/**
 * 依據 OpenStreetMap 節點/建物標籤（name、brand、operator 等）辨識
 * 臺北市鮮奶週報七大合作通路，未符合七大通路者回傳 null。
 */
object ChannelMatcher {
    private fun normalize(raw: String): String = raw
        .replace('\u3000', ' ')
        .replace('－', '-')
        .replace('—', '-')
        .replace('–', '-')
        .trim()
        .lowercase()

    fun matchName(rawName: String?): Channel? {
        val cleaned = rawName?.trim().orEmpty()
        if (cleaned.isEmpty()) return null
        return match(mapOf("name" to cleaned))
    }

    fun match(tags: Map<String, String>): Channel? {
        val candidates = listOfNotNull(
            tags["brand"],
            tags["brand:zh"],
            tags["brand:zh-Hant"],
            tags["brand:en"],
            tags["name"],
            tags["name:zh"],
            tags["name:zh-Hant"],
            tags["name:en"],
            tags["operator"],
            tags["short_name"],
        ).map { normalize(it) }.filter { it.isNotEmpty() }

        if (candidates.isEmpty()) return null
        val joined = candidates.joinToString(" | ")

        // 7-ELEVEN
        if (
            joined.contains("7-eleven") ||
            joined.contains("7-11") ||
            joined.contains("7 eleven") ||
            joined.contains("seven-eleven") ||
            joined.contains("seven eleven") ||
            joined.contains("統一超商")
        ) {
            return Channel.SEVEN_ELEVEN
        }

        // 全家 FamilyMart
        if (
            joined.contains("全家") ||
            joined.contains("familymart") ||
            joined.contains("family mart") ||
            joined.contains("family-mart")
        ) {
            return Channel.FAMILY_MART
        }

        // 萊爾富 Hi-Life
        if (
            joined.contains("萊爾富") ||
            joined.contains("hi-life") ||
            joined.contains("hilife") ||
            joined.contains("hi life")
        ) {
            return Channel.HI_LIFE
        }

        // 全聯福利中心
        if (
            joined.contains("全聯") ||
            joined.contains("px mart") ||
            joined.contains("pxmart") ||
            joined.contains("px-mart")
        ) {
            return Channel.PX_MART
        }

        // 美廉社 Simple Mart
        if (
            joined.contains("美廉社") ||
            joined.contains("simple mart") ||
            joined.contains("simplemart") ||
            joined.contains("simple-mart")
        ) {
            return Channel.SIMPLE_MART
        }

        // 樂家康超市
        if (
            joined.contains("樂家康") ||
            joined.contains("le jia kang") ||
            joined.contains("lejiakang")
        ) {
            return Channel.LE_JIA_KANG
        }

        // OK 超商（避免誤判包含 "ok" 的一般單字如 book / cookie）
        if (
            joined.contains("ok超商") ||
            joined.contains("ok便利") ||
            joined.contains("ok mart") ||
            joined.contains("ok-mart") ||
            joined.contains("okmart") ||
            joined.contains("來來超商") ||
            candidates.any {
                it == "ok" ||
                    it.startsWith("ok ") ||
                    it.startsWith("ok(") ||
                    it.startsWith("ok（") ||
                    it.startsWith("ok-")
            }
        ) {
            return Channel.OK_MART
        }

        return null
    }
}
