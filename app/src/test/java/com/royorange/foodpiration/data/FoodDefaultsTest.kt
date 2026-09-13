package com.royorange.foodpiration.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodDefaultsTest {
    @Test fun `common categories include the requested food groups`() {
        assertTrue(DefaultFoodTags.containsAll(listOf("乳品", "配料", "调味料", "肉类")))
        assertEquals("零食", DefaultFoodTags.first())
    }

    @Test fun `other is not a default location`() {
        assertFalse("其他" in DefaultFoodLocations)
        assertEquals(listOf("冰箱", "外面", "柜子"), DefaultFoodLocations)
    }
}
