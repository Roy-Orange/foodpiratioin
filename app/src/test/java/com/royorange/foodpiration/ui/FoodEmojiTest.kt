package com.royorange.foodpiration.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FoodEmojiTest {
    @Test fun `food name takes priority over category emoji`() {
        assertEquals("🥛", foodEmoji("低脂牛奶", "饮料"))
        assertEquals("🥚", foodEmoji("散养鸡蛋", "其他"))
        assertEquals("🍎", foodEmoji("苹果", null))
    }

    @Test fun `category remains the fallback`() {
        assertEquals("🥤", foodEmoji("新品", "饮料"))
        assertEquals("🍽️", foodEmoji("未知食品", null))
    }
}
