package com.royorange.foodpiration.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class CommonChoicesTest {
    @Test fun `choices are ordered by descending usage frequency`() {
        val choices = listOf("零食", "饮料", "水果", "自定义")
        val used = listOf("水果", "饮料", "水果", "自定义", "水果", null)

        assertEquals(
            listOf("水果", "饮料", "自定义", "零食"),
            choicesByUsage(choices, used),
        )
    }

    @Test fun `choices with the same frequency keep their original order`() {
        val choices = listOf("冰箱", "外面", "柜子", "储藏室")
        val used = listOf("柜子", "外面")

        assertEquals(
            listOf("外面", "柜子", "冰箱", "储藏室"),
            choicesByUsage(choices, used),
        )
    }

    @Test fun `duplicate choices are only shown once`() {
        assertEquals(
            listOf("盒", "瓶", "袋"),
            choicesByUsage(listOf("盒", "瓶", "盒", "袋"), listOf("盒", "盒", "瓶")),
        )
    }
}
