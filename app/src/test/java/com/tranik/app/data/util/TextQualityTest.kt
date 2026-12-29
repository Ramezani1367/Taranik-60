package com.tranik.app.data.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextQualityTest {

    @Test
    fun `clean title is left untouched`() {
        assertNull(TextQuality.cleanedIfDirty("شب‌های تهران"))
    }

    @Test
    fun `brackets are removed`() {
        assertEquals("آهنگ زیبا", TextQuality.cleanedIfDirty("آهنگ زیبا [320kbps]"))
    }

    @Test
    fun `parentheses are removed`() {
        assertEquals("ترانه", TextQuality.cleanedIfDirty("ترانه (Official Video)"))
    }

    @Test
    fun `urls are removed`() {
        assertEquals("موزیک تازه", TextQuality.cleanedIfDirty("موزیک تازه http://example.com"))
        assertEquals("موزیک تازه", TextQuality.cleanedIfDirty("موزیک تازه www.example.com"))
    }

    @Test
    fun `domain suffix is removed but normal words stay`() {
        assertEquals("آهنگ من", TextQuality.cleanedIfDirty("آهنگ من mysite.com"))
        // کلمه‌ی معمولی نباید حذف شود
        assertNull(TextQuality.cleanedIfDirty("آهنگ کامپیوتر من"))
    }

    @Test
    fun `html like tags are removed`() {
        assertEquals("عنوان", TextQuality.cleanedIfDirty("<audio:tagged-by>عنوان"))
    }

    @Test
    fun `ripper credits are removed`() {
        assertEquals("عنوان تمیز", TextQuality.cleanedIfDirty("عنوان تمیز added by SomeRipper"))
    }

    @Test
    fun `blank input is not considered dirty`() {
        assertNull(TextQuality.cleanedIfDirty(""))
        assertNull(TextQuality.cleanedIfDirty("   "))
    }

    @Test
    fun `result never becomes empty`() {
        // اگر تمام متن نامطلوب بود، نسخه‌ی پاک‌شده خالی است و «کثیف» گزارش نمی‌شود
        assertNull(TextQuality.cleanedIfDirty("[HQ]"))
    }

    @Test
    fun `isDirty checks every value`() {
        assertTrue(TextQuality.isDirty("پاک", "خواننده [promo]"))
        assertFalse(TextQuality.isDirty("پاک", "سالم"))
    }
}
