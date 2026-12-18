package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 收藏 / 最近观看 / 做饭进度 / 设置 的本地存储单测（JVM，内存后端 + 临时文件后端）。 */
class UserStoreTest {

    private var now = 1_000_000L
    private val backend = MemoryStorageBackend()
    private val store = UserStore(backend) { now }

    @Test
    fun favoriteToggleAndPersist() {
        assertFalse(store.isFavorite("howtocook:a"))
        assertTrue(store.toggleFavorite("howtocook:a"))
        assertTrue(store.isFavorite("howtocook:a"))
        assertEquals(listOf("howtocook:a"), store.favoriteUids())
        assertTrue(store.toggleFavorite("howtocook:b"))
        assertEquals(listOf("howtocook:b", "howtocook:a"), store.favoriteUids())
        assertFalse(store.toggleFavorite("howtocook:a"))
        assertEquals(listOf("howtocook:b"), store.favoriteUids())
        assertEquals(1, store.favoriteCount())

        // 重新加载（同一后端）后仍保留
        val reloaded = UserStore(backend) { now }
        assertEquals(listOf("howtocook:b"), reloaded.favoriteUids())
        reloaded.clearFavorites()
        assertTrue(reloaded.favoriteUids().isEmpty())
        assertTrue(UserStore(backend) { now }.favoriteUids().isEmpty())
    }

    @Test
    fun markViewedOrdersByTimeAndDedupes() {
        now = 1000
        store.markViewed("howtocook:a")
        now = 2000
        store.markViewed("howtocook:b")
        now = 3000
        store.markViewed("howtocook:a")
        assertEquals(listOf("howtocook:a", "howtocook:b"), store.recents().map { it.uid })
        assertEquals(3000L, store.recents()[0].viewedAt)
        assertEquals(2, store.recentCount())
    }

    @Test
    fun recentsAreCappedAt30() {
        for (i in 1..40) {
            now = i * 1000L
            store.markViewed("howtocook:r$i")
        }
        assertEquals(UserStore.MAX_RECENTS, store.recents().size)
        assertEquals("howtocook:r40", store.recents().first().uid)
        assertEquals("howtocook:r11", store.recents().last().uid)
    }

    @Test
    fun progressUpdateMovesToFrontAndComputesPercent() {
        now = 100
        store.markViewed("a")
        store.updateProgress("a", 0, 13)
        var entry = store.progressOf("a")!!
        assertTrue(entry.hasProgress)
        assertEquals(1, entry.stepNumber)
        assertEquals(13, entry.stepTotal)
        assertEquals(7, entry.percent) // (0+1)/13 = 7%

        store.updateProgress("a", 11, 13)
        entry = store.progressOf("a")!!
        assertEquals(12, entry.stepNumber)
        assertEquals(92, entry.percent) // (11+1)/13 = 92%

        assertEquals(1, store.inProgressRecents().size)
        assertEquals(listOf("a"), store.inProgressRecents().map { it.uid })

        // 观看不清进度
        now = 200
        store.markViewed("a")
        assertTrue(store.progressOf("a")!!.hasProgress)
        assertEquals(92, store.progressOf("a")!!.percent)

        // 清除进度后仍在最近观看里
        store.clearProgress("a")
        assertNull(store.progressOf("a"))
        assertTrue(store.inProgressRecents().isEmpty())
        assertEquals(1, store.recents().size)
        assertNull(store.recents()[0].stepIndex)
    }

    @Test
    fun progressIsClampedAndStepIndexValidated() {
        store.updateProgress("a", 99, 5)
        assertEquals(4, store.progressOf("a")!!.stepIndex)
        assertEquals(100, store.progressOf("a")!!.percent)
        store.updateProgress("b", -3, 5)
        assertEquals(0, store.progressOf("b")!!.stepIndex)
        assertEquals(20, store.progressOf("b")!!.percent)
        store.updateProgress("c", 0, 0)
        assertNull(store.progressOf("c"))
    }

    @Test
    fun clearRecentsRemovesProgressToo() {
        store.updateProgress("a", 2, 5)
        store.updateProgress("b", 0, 3)
        assertEquals(2, store.inProgressRecents().size)
        store.clearRecents()
        assertEquals(0, store.recentCount())
        assertTrue(store.inProgressRecents().isEmpty())
        assertNull(UserStore(backend) { now }.progressOf("a"))
    }

    @Test
    fun corruptJsonFallsBackToEmptyState() {
        val broken = MemoryStorageBackend("{not json")
        val s = UserStore(broken) { 1L }
        assertTrue(s.favoriteUids().isEmpty())
        assertTrue(s.recents().isEmpty())
        assertTrue(s.toggleFavorite("x"))
        assertTrue(UserStore(broken) { 1L }.isFavorite("x"))
    }

    @Test
    fun atomicFileBackendRoundTripAndNoTempLeftover() {
        val dir = File(System.getProperty("java.io.tmpdir") ?: ".", "howtocook-store-test-${System.nanoTime()}")
        assertTrue(dir.mkdirs())
        try {
            val file = File(dir, UserStore.STATE_FILE_NAME)
            val s = UserStore(AtomicFileBackend(file)) { 10L }
            s.toggleFavorite("r1")
            s.updateProgress("r1", 4, 10)
            assertTrue(file.isFile)
            assertFalse(File(dir, UserStore.STATE_FILE_NAME + ".tmp").exists())

            val reloaded = UserStore(AtomicFileBackend(file)) { 10L }
            assertTrue(reloaded.isFavorite("r1"))
            assertEquals(50, reloaded.progressOf("r1")!!.percent)

            // 覆盖写入第二次仍然成功（先写 tmp 再替换）
            reloaded.toggleFavorite("r2")
            val third = UserStore(AtomicFileBackend(file)) { 10L }
            assertEquals(listOf("r2", "r1"), third.favoriteUids())
            assertFalse(File(dir, UserStore.STATE_FILE_NAME + ".tmp").exists())
            val raw = file.readText(Charsets.UTF_8)
            assertTrue(raw.contains("r1"))
            assertTrue(raw.contains("r2"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun legacyRecipeIdEntriesMigrateToUidKeys() {
        // 0.2.0 及以前的旧状态文件：只有 recipeId，没有 uid
        val legacy = """
            {
              "schemaVersion": 1,
              "favorites": [{"recipeId": "vegetable_dish/拔丝土豆/拔丝土豆", "addedAt": 5}],
              "recents": [{"recipeId": "meat_dish/红烧茄子/红烧茄子", "viewedAt": 7,
                           "stepIndex": 2, "stepTotal": 6, "percent": 50}]
            }
        """.trimIndent()
        val legacyBackend = MemoryStorageBackend(legacy)
        val migrated = UserStore(legacyBackend) { 1L }
        val favUid = "howtocook:vegetable_dish/拔丝土豆/拔丝土豆"
        val recentUid = "howtocook:meat_dish/红烧茄子/红烧茄子"

        assertTrue(migrated.isFavorite(favUid))
        assertFalse(migrated.isFavorite("vegetable_dish/拔丝土豆/拔丝土豆"))
        assertEquals(listOf(favUid), migrated.favoriteUids())
        val progress = migrated.progressOf(recentUid)!!
        assertTrue(progress.hasProgress)
        assertEquals(3, progress.stepNumber)
        assertEquals(50, progress.percent)

        // 迁移后重新落盘：不再写旧 recipeId 字段，只写 uid
        migrated.markViewed("howtocook:other")
        val raw = legacyBackend.text!!
        assertFalse(raw.contains("\"recipeId\""))
        assertTrue(raw.contains("howtocook:vegetable_dish/拔丝土豆/拔丝土豆"))
        assertEquals(favUid, UserStore(legacyBackend) { 1L }.favoriteUids().first())
    }

    @Test
    fun keepScreenOnSettingDefaultsToTrueAndPersists() {
        assertTrue(store.keepScreenOn())
        store.setKeepScreenOn(false)
        assertFalse(store.keepScreenOn())
        assertFalse(UserStore(backend) { 1L }.keepScreenOn())
    }
}
