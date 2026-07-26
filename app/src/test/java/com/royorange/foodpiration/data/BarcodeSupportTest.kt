package com.royorange.foodpiration.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeSupportTest {
    @Test fun `normalizes valid UPC A to GTIN 13`() {
        assertEquals("0036000291452", BarcodeNormalizer.normalize("036000291452"))
    }

    @Test fun `keeps valid EAN codes and rejects invalid check digits`() {
        assertEquals("96385074", BarcodeNormalizer.normalize("96385074"))
        assertEquals("4006381333931", BarcodeNormalizer.normalize("4006381333931"))
        assertNull(BarcodeNormalizer.normalize("4006381333932"))
        assertNull(BarcodeNormalizer.normalize("not-a-barcode"))
    }

    @Test fun `Chinese product name wins over default name`() {
        val json = """{"product":{"product_name_zh":"纯牛奶","product_name":"Milk"}}"""
        assertEquals("纯牛奶", OpenFoodFactsProductLookupService.parseProductName(json))
    }

    @Test fun `default name is used when Chinese name is absent`() {
        val json = """{"product":{"product_name":"Milk"}}"""
        assertEquals("Milk", OpenFoodFactsProductLookupService.parseProductName(json))
        assertNull(OpenFoodFactsProductLookupService.parseProductName("""{"product":{}}"""))
    }

    @Test fun `delivery gate accepts only the first camera result`() {
        val gate = BarcodeDeliveryGate()
        assertTrue(gate.tryDeliver())
        assertFalse(gate.tryDeliver())
    }
}
