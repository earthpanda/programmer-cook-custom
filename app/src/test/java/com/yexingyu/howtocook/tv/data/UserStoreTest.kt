package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 收藏 / 最近观看 / 今晚菜单 的本地存储单测（JVM，内存后端 + 临时文件后端）。
 * 0.5.0 整改①：做饭进度（stepIndex / stepTotal / percent）、keepScreenOn、speakEnabled 已删除；
 * 这里额外固化「旧 JSON 带这些字段仍能正常读取、不崩、且再次落盘时不再写旧字段」。
 */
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
    fun clearRecentsEmptiesRecents() {
        store.markViewed("howtocook:a")
        store.markViewed("howtocook:b")
        assertEquals(2, store.recentCount())
        store.clearRecents()
        assertEquals(0, store.recentCount())
        assertTrue(store.recents().isEmpty())
        assertTrue(UserStore(backend) { now }.recents().isEmpty())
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
            s.markViewed("r1")
            assertTrue(file.isFile)
            assertFalse(File(dir, UserStore.STATE_FILE_NAME + ".tmp").exists())

            val reloaded = UserStore(AtomicFileBackend(file)) { 10L }
            assertTrue(reloaded.isFavorite("r1"))
            assertEquals(listOf("r1"), reloaded.recents().map { it.uid })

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
        // 0.2.0 及以前的旧状态文件：只有 recipeId，没有 uid；最近观看还带 0.4.0 的做饭进度字段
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
        // 旧进度字段被忽略：最近观看照常迁移，时间保留
        assertEquals(listOf(recentUid), migrated.recents().map { it.uid })
        assertEquals(7L, migrated.recents()[0].viewedAt)

        // 迁移后重新落盘：不再写旧 recipeId 字段，也不再写做饭进度字段，只写 uid
        migrated.markViewed("howtocook:other")
        val raw = legacyBackend.text!!
        assertFalse(raw.contains("\"recipeId\""))
        assertFalse(raw.contains("\"stepIndex\""))
        assertFalse(raw.contains("\"stepTotal\""))
        assertFalse(raw.contains("\"percent\""))
        assertTrue(raw.contains("howtocook:vegetable_dish/拔丝土豆/拔丝土豆"))
        assertEquals(favUid, UserStore(legacyBackend) { 1L }.favoriteUids().first())
    }

    @Test
    fun tonightMenuToggleKeepsOrderAndPersists() {
        assertTrue(store.tonightMenuUids().isEmpty())
        assertEquals(0, store.tonightMenuCount())
        assertFalse(store.isInTonightMenu("howtocook:a"))

        assertTrue(store.toggleTonightMenu("howtocook:a"))
        assertTrue(store.toggleTonightMenu("howtocook:b"))
        assertEquals(listOf("howtocook:a", "howtocook:b"), store.tonightMenuUids())
        assertTrue(store.isInTonightMenu("howtocook:a"))
        assertEquals(2, store.tonightMenuCount())

        // 再切一次 = 移出，保持其余顺序
        assertFalse(store.toggleTonightMenu("howtocook:a"))
        assertEquals(listOf("howtocook:b"), store.tonightMenuUids())

        // 空白 uid 忽略
        assertFalse(store.toggleTonightMenu("   "))
        assertFalse(store.toggleTonightMenu(""))
        assertEquals(listOf("howtocook:b"), store.tonightMenuUids())

        // 落盘后重新加载仍在
        assertEquals(listOf("howtocook:b"), UserStore(backend) { now }.tonightMenuUids())

        store.clearTonightMenu()
        assertTrue(store.tonightMenuUids().isEmpty())
        assertTrue(UserStore(backend) { now }.tonightMenuUids().isEmpty())
    }

    @Test
    fun tonightMenuSetReplacesSanitizesAndDoesNotTouchOtherState() {
        store.toggleFavorite("howtocook:fav")
        store.markViewed("howtocook:viewed")

        store.setTonightMenu(listOf("howtocook:a", " howtocook:b ", "howtocook:a", "", "  "))
        assertEquals(listOf("howtocook:a", "howtocook:b"), store.tonightMenuUids())
        val reloaded = UserStore(backend) { now }
        assertEquals(listOf("howtocook:a", "howtocook:b"), reloaded.tonightMenuUids())
        assertTrue(reloaded.isFavorite("howtocook:fav"))
        assertEquals(listOf("howtocook:viewed"), reloaded.recents().map { it.uid })

        // 清空今晚菜单不影响收藏 / 最近观看
        store.clearTonightMenu()
        assertTrue(store.tonightMenuUids().isEmpty())
        assertTrue(store.isFavorite("howtocook:fav"))
        assertEquals(1, store.recentCount())
        assertEquals(1, store.favoriteCount())
    }

    @Test
    fun legacyJsonWithRemovedProgressAndSettingsStillLoads() {
        // 0.4.0 的旧状态文件：带做饭进度（stepIndex / stepTotal / percent）、keepScreenOn、speakEnabled，
        // 且没有 tonightMenu —— 0.5.0 删除这些字段后反序列化必须忽略未知字段、不崩、既有数据不丢
        val legacy = """
            {
              "schemaVersion": 1,
              "favorites": [{"uid": "howtocook:a", "addedAt": 5}],
              "recents": [{"uid": "howtocook:b", "viewedAt": 7,
                           "stepIndex": 2, "stepTotal": 6, "percent": 50}],
              "settings": {"keepScreenOn": false, "speakEnabled": true}
            }
        """.trimIndent()
        val legacyBackend = MemoryStorageBackend(legacy)
        val migrated = UserStore(legacyBackend) { 1L }

        assertTrue(migrated.tonightMenuUids().isEmpty())
        assertTrue(migrated.isFavorite("howtocook:a"))
        assertEquals(listOf("howtocook:b"), migrated.recents().map { it.uid })
        assertEquals(7L, migrated.recents()[0].viewedAt)

        // 加一道今晚菜单后落盘：新字段写入，已删除的进度 / 设置字段不再出现，收藏 / 最近保留
        assertTrue(migrated.toggleTonightMenu("howtocook:b"))
        val raw = legacyBackend.text!!
        assertTrue(raw.contains("\"tonightMenu\""))
        assertFalse(raw.contains("\"settings\""))
        assertFalse(raw.contains("\"speakEnabled\""))
        assertFalse(raw.contains("\"keepScreenOn\""))
        assertFalse(raw.contains("\"stepIndex\""))
        val reloaded = UserStore(legacyBackend) { 1L }
        assertEquals(listOf("howtocook:b"), reloaded.tonightMenuUids())
        assertTrue(reloaded.isFavorite("howtocook:a"))
        assertEquals(1, reloaded.recentCount())
    }

    @Test
    fun tonightMenuJsonIsNormalizedOnLoad() {
        // 重复 / 空白条目在读取时归一
        val messy = """{"tonightMenu": ["howtocook:a", "howtocook:a", "", " ", "howtocook:b"]}"""
        assertEquals(listOf("howtocook:a", "howtocook:b"), UserStore(MemoryStorageBackend(messy)) { 1L }.tonightMenuUids())

        // null 字段回落到默认空列表，不影响收藏
        val nullMenu = """{"tonightMenu": null, "favorites": [{"uid": "howtocook:z", "addedAt": 1}]}"""
        val s = UserStore(MemoryStorageBackend(nullMenu)) { 1L }
        assertTrue(s.tonightMenuUids().isEmpty())
        assertTrue(s.isFavorite("howtocook:z"))

        // 完全非法 JSON 仍回落空状态（既有行为不变）
        val broken = UserStore(MemoryStorageBackend("not json")) { 1L }
        assertTrue(broken.tonightMenuUids().isEmpty())
        assertTrue(broken.toggleTonightMenu("howtocook:new"))
    }

    @Test
    fun snapshotExposesStateWithoutRemovedFields() {
        store.toggleFavorite("howtocook:a")
        store.markViewed("howtocook:a")
        val snap = store.snapshot()
        assertEquals(1, snap.favorites.size)
        assertEquals(1, snap.recents.size)
        assertEquals("howtocook:a", snap.recents[0].uid)
        // 旧进度 / 设置入口已删除：快照只有 schemaVersion / favorites / recents / tonightMenu
        val raw = HowToCookJson.encodeToString(UserState.serializer(), snap)
        assertFalse(raw.contains("settings"))
        assertFalse(raw.contains("stepIndex"))
        assertNull(store.recents().firstOrNull { it.uid == "howtocook:missing" })
    }
}
