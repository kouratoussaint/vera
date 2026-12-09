package com.fasosoft.vera.feature.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class AppCatalogTest {
    private val own = "com.fasosoft.vera"
    private val vera = AppEntry(own, "MainActivity", "Vera")
    private val radio = AppEntry("com.syu.radio", "Main", "Radio FM")
    private val gallery = AppEntry("com.android.gallery3d", "Main", "Galerie", AppCategory.IMAGE)
    private val camera = AppEntry("com.syu.camera", "Main", "Caméra de recul")
    private val calc = AppEntry("com.android.calculator2", "Main", "Calculatrice")
    private val apps = listOf(calc, camera, gallery, radio, vera)

    @Test
    fun `Vera comes first, then by family and name`() {
        assertEquals(listOf(vera, radio, camera, gallery, calc), AppCatalog.filter(apps, AppFilter.ALL, own))
    }

    @Test
    fun `filters`() {
        assertEquals(listOf(vera, radio), AppCatalog.filter(apps, AppFilter.DRIVING, own))
        assertEquals(listOf(gallery), AppCatalog.filter(apps, AppFilter.MEDIA, own))
        assertEquals(listOf(vera, camera, radio), AppCatalog.filter(apps, AppFilter.CAR, own))
        assertEquals(listOf(calc), AppCatalog.filter(apps, AppFilter.TOOLS, own))
    }

    @Test
    fun `search ignores accents and hidden apps stay hidden`() {
        assertEquals(listOf(camera), AppCatalog.filter(apps, AppFilter.ALL, own, query = "camera"))
        assertEquals(
            listOf(vera, gallery, radio),
            AppCatalog.filter(apps, AppFilter.ALL, own, hidden = setOf(calc.key, camera.key)),
        )
    }

    @Test
    fun `colour groups`() {
        assertEquals(AppGroup.DRIVING, AppCatalog.groupOf(radio, own))
        assertEquals(AppGroup.MEDIA, AppCatalog.groupOf(camera, own))
        assertEquals(AppGroup.TOOLS, AppCatalog.groupOf(calc, own))
    }
}
