package com.yexingyu.howtocook.tv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CATALOG-UX P0：UserStore 焦点记忆 API 单测（对齐 Builder 契约：screenKey + FocusMemory 字段）。
 * 覆盖：默认 null / 保存读取 / 持久化 / 归一与容错 / 覆盖 / clear / 条数上限 / 与其它用户态隔离。
 * 纯 JVM，用 [MemoryStorageBackend]。
 */
class UserFocusMemoryTest {

    @Test
    fun focusMemoryDefaultsToNullAndReadingDoesNotWriteDisk() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 100L }
        assertEquals(listOf("recommend", "catalog", "favorites", "recent", "search"), FocusScreens.ALL)
        for (screen in FocusScreens.ALL) {
            assertNull("新 store 不应有 $screen 焦点记忆", store.focusMemory(screen))
        }
        assertNull(store.focusMemory(""))
        assertNull(store.focusMemory("   "))
        assertEquals(0, backend.writes)
    }

    @Test
    fun saveAndReadAllFieldsSurvivesReload() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 100L }
        val memory = FocusMemory(
            focusTag = "dish:howtocook:soup/朱雀汤/朱雀汤",
            recipeUid = "howtocook:soup/朱雀汤/朱雀汤",
            itemIndex = 7,
            scrollY = 320,
            scrollX = 48,
            context = FocusMemoryContext(categoryKey = "soup", filterKey = "quick", query = "汤"),
        )
        assertTrue(store.saveFocusMemory(FocusScreens.CATALOG, memory))
        val got = store.focusMemory(FocusScreens.CATALOG)
        assertNotNull(got)
        assertEquals("dish:howtocook:soup/朱雀汤/朱雀汤", got!!.focusTag)
        assertEquals("howtocook:soup/朱雀汤/朱雀汤", got.recipeUid)
        assertEquals(7, got.itemIndex)
        assertEquals(320, got.scrollY)
        assertEquals(48, got.scrollX)
        assertEquals("soup", got.context?.categoryKey)
        assertEquals("quick", got.context?.filterKey)
        assertEquals("汤", got.context?.query)
        assertEquals(100L, got.updatedAt)
        assertTrue(backend.writes >= 1)

        // 进程重启后仍在
        val reloaded = UserStore(backend) { 200L }
        val again = reloaded.focusMemory(FocusScreens.CATALOG)
        assertNotNull(again)
        assertEquals(7, again!!.itemIndex)
        assertEquals("soup", again.context?.categoryKey)
    }

    @Test
    fun onlySomeFieldsAreFineAndEmptyMemoryIsRejected() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 5L }
        // 只有 recipeUid
        assertTrue(store.saveFocusMemory(FocusScreens.FAVORITES, FocusMemory(recipeUid = "howtocook:a")))
        assertEquals("howtocook:a", store.focusMemory(FocusScreens.FAVORITES)?.recipeUid)
        assertNull(store.focusMemory(FocusScreens.FAVORITES)?.focusTag)

        // 只有 scrollY
        assertTrue(store.saveFocusMemory(FocusScreens.RECENT, FocusMemory(scrollY = 120)))
        assertEquals(120, store.focusMemory(FocusScreens.RECENT)?.scrollY)

        // 全 null（或只有空白串 / 空 context）→ 视为无效，不写盘、返回 false
        val writes = backend.writes
        assertFalse(store.saveFocusMemory(FocusScreens.SEARCH, FocusMemory()))
        assertFalse(
            store.saveFocusMemory(
                FocusScreens.SEARCH,
                FocusMemory(focusTag = "  ", recipeUid = "", context = FocusMemoryContext()),
            ),
        )
        assertEquals("无效记忆不写盘", writes, backend.writes)
        assertNull(store.focusMemory(FocusScreens.SEARCH))

        // 空白 screenKey → false
        assertFalse(store.saveFocusMemory("  ", FocusMemory(recipeUid = "howtocook:a")))
        assertFalse(store.saveFocusMemory("", FocusMemory(recipeUid = "howtocook:a")))
    }

    @Test
    fun saveIsPerScreenAndOverwritesSameScreen() {
        val backend = MemoryStorageBackend()
        var now = 10L
        val store = UserStore(backend) { now }

        store.saveFocusMemory(FocusScreens.RECOMMEND, FocusMemory(recipeUid = "uid-a"))
        now = 20L
        store.saveFocusMemory(FocusScreens.FAVORITES, FocusMemory(recipeUid = "uid-b"))
        now = 30L
        store.saveFocusMemory(FocusScreens.RECOMMEND, FocusMemory(recipeUid = "uid-c", focusTag = "dish"))

        assertEquals("uid-c", store.focusMemory(FocusScreens.RECOMMEND)?.recipeUid)
        assertEquals("uid-b", store.focusMemory(FocusScreens.FAVORITES)?.recipeUid)
        assertEquals(30L, store.focusMemory(FocusScreens.RECOMMEND)?.updatedAt)
        assertEquals(2, UserStore(backend) { 40L }.snapshot().focusMemory.size)
    }

    @Test
    fun screenKeyIsNormalizedToLowercaseTrimmed() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 5L }
        assertTrue(store.saveFocusMemory("  RECOMMEND \t", FocusMemory(recipeUid = "uid-x")))
        assertEquals("uid-x", store.focusMemory(FocusScreens.RECOMMEND)?.recipeUid)
        assertTrue(store.snapshot().focusMemory.containsKey(FocusScreens.RECOMMEND))
    }

    @Test
    fun sameContentDoesNotRewriteDiskAndUpdatedAtStays() {
        val backend = MemoryStorageBackend()
        var now = 1L
        val store = UserStore(backend) { now }
        assertTrue(store.saveFocusMemory(FocusScreens.SEARCH, FocusMemory(focusTag = "result:2", itemIndex = 2)))
        val writesAfterFirst = backend.writes
        now = 999L
        assertTrue(store.saveFocusMemory(FocusScreens.SEARCH, FocusMemory(focusTag = "result:2", itemIndex = 2)))
        assertEquals("内容没变不重复写盘", writesAfterFirst, backend.writes)
        assertEquals(1L, store.focusMemory(FocusScreens.SEARCH)?.updatedAt)

        // 内容变了 → 写盘并刷新 updatedAt
        now = 1000L
        assertTrue(store.saveFocusMemory(FocusScreens.SEARCH, FocusMemory(focusTag = "result:3", itemIndex = 3)))
        assertEquals(writesAfterFirst + 1, backend.writes)
        assertEquals(1000L, store.focusMemory(FocusScreens.SEARCH)?.updatedAt)
    }

    @Test
    fun clearOneScreenOnlyRemovesThatScreenAndNoOpsWhenMissing() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 7L }
        store.saveFocusMemory(FocusScreens.RECOMMEND, FocusMemory(recipeUid = "a"))
        store.saveFocusMemory(FocusScreens.RECENT, FocusMemory(recipeUid = "b"))
        val writes = backend.writes
        store.clearFocusMemory("  ")                       // 空白 → 什么都不做
        store.clearFocusMemory(FocusScreens.SEARCH)        // 本来就没有 → 不写盘
        assertEquals(writes, backend.writes)

        store.clearFocusMemory(FocusScreens.RECOMMEND)
        assertNull(store.focusMemory(FocusScreens.RECOMMEND))
        assertEquals("b", store.focusMemory(FocusScreens.RECENT)?.recipeUid)
        assertNull(UserStore(backend) { 8L }.focusMemory(FocusScreens.RECOMMEND))
        assertNotNull(UserStore(backend) { 8L }.focusMemory(FocusScreens.RECENT))
    }

    @Test
    fun clearAllFocusMemoryClearsEverythingAndNoOpsWhenEmpty() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 7L }
        val writes = backend.writes
        store.clearAllFocusMemory()
        assertEquals("空记忆不写盘", writes, backend.writes)

        store.saveFocusMemory(FocusScreens.RECOMMEND, FocusMemory(recipeUid = "a"))
        store.saveFocusMemory(FocusScreens.FAVORITES, FocusMemory(recipeUid = "b"))
        store.clearAllFocusMemory()
        assertTrue(store.snapshot().focusMemory.isEmpty())
        assertTrue(UserStore(backend) { 8L }.snapshot().focusMemory.isEmpty())
    }

    @Test
    fun userStateOperationsDoNotTouchFocusMemory() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 11L }
        store.saveFocusMemory(FocusScreens.RECOMMEND, FocusMemory(recipeUid = "howtocook:a"))
        store.toggleFavorite("howtocook:a")
        store.markViewed("howtocook:a")
        store.toggleTonightMenu("howtocook:a")
        store.clearFavorites()
        store.clearRecents()
        store.clearTonightMenu()
        assertEquals("清空收藏/最近/今晚菜单不影响焦点记忆", "howtocook:a", store.focusMemory(FocusScreens.RECOMMEND)?.recipeUid)

        // 反过来：清焦点记忆也不影响收藏 / 最近
        store.toggleFavorite("howtocook:b")
        store.clearAllFocusMemory()
        assertTrue(store.isFavorite("howtocook:b"))
        assertNull(store.focusMemory(FocusScreens.RECOMMEND))
    }

    @Test
    fun legacyFileWithoutFocusMemoryLoadsFine() {
        val legacy = """{"favorites":[{"uid":"howtocook:a","addedAt":1}],"recents":[{"uid":"howtocook:b","viewedAt":2}]}"""
        val store = UserStore(MemoryStorageBackend(legacy)) { 3L }
        assertTrue(store.snapshot().focusMemory.isEmpty())
        assertNull(store.focusMemory(FocusScreens.RECOMMEND))
        assertEquals(listOf("howtocook:a"), store.favoriteUids())
        assertEquals(1, store.recentCount())
    }

    @Test
    fun unknownFieldsInStoredJsonAreIgnored() {
        val raw = """{"schemaVersion":1,"focusMemory":{"recommend":{"recipeUid":"uid-1","focusTag":"dish","itemIndex":3,"futureField":true,"context":{"categoryKey":"soup","unknownCtx":1}}},"futureTopLevel":123}"""
        val store = UserStore(MemoryStorageBackend(raw)) { 6L }
        val m = store.focusMemory(FocusScreens.RECOMMEND)
        assertNotNull(m)
        assertEquals("uid-1", m!!.recipeUid)
        assertEquals(3, m.itemIndex)
        assertEquals("soup", m.context?.categoryKey)
    }

    @Test
    fun corruptEntriesAreDroppedAndFieldsCleanedOnLoad() {
        val raw = """
            {"focusMemory":{
              "":{"focusTag":"empty-key"},
              "  ":{"focusTag":"blank-key"},
              "recommend":{"focusTag":"   ","recipeUid":null},
              "CATALOG":{"recipeUid":"cat-uid","itemIndex":-3,"scrollY":-10,"scrollX":24,"context":{"categoryKey":"","filterKey":"  ","query":"汤"}},
              "search":{"focusTag":"result:1","itemIndex":0}
            }}
        """.trimIndent()
        val store = UserStore(MemoryStorageBackend(raw)) { 10L }
        assertNull("全空记忆载入时被丢弃", store.focusMemory(FocusScreens.RECOMMEND))
        val catalog = store.focusMemory(FocusScreens.CATALOG)   // 键被归一成小写
        assertNotNull(catalog)
        assertEquals("cat-uid", catalog!!.recipeUid)
        assertNull("负数 itemIndex 置 null", catalog.itemIndex)
        assertNull("负数 scrollY 置 null", catalog.scrollY)
        assertEquals(24, catalog.scrollX)
        assertEquals("汤", catalog.context?.query)
        assertNull(catalog.context?.categoryKey)
        assertNull(catalog.context?.filterKey)
        assertEquals("result:1", store.focusMemory(FocusScreens.SEARCH)?.focusTag)
        assertEquals("itemIndex=0 合法", 0, store.focusMemory(FocusScreens.SEARCH)?.itemIndex)
    }

    @Test
    fun totalScreensAreCappedAtMaxFocusScreens() {
        var now = 0L
        val store = UserStore(MemoryStorageBackend()) { now++ }
        for (i in 1..(UserStore.MAX_FOCUS_SCREENS + 5)) {
            store.saveFocusMemory("screen-$i", FocusMemory(recipeUid = "uid-$i"))
        }
        val saved = store.snapshot().focusMemory
        assertEquals(UserStore.MAX_FOCUS_SCREENS, saved.size)
        assertNull("最早的一屏被淘汰", store.focusMemory("screen-1"))
        assertNotNull(store.focusMemory("screen-${UserStore.MAX_FOCUS_SCREENS + 5}"))
    }

    @Test
    fun overlongStringsAreTruncatedAndControlCharsStripped() {
        var now = 0L
        val store = UserStore(MemoryStorageBackend()) { now++ }
        val longTag = "t".repeat(UserStore.MAX_FOCUS_TEXT_LEN + 50)
        assertTrue(
            store.saveFocusMemory(
                FocusScreens.RECOMMEND,
                FocusMemory(
                    focusTag = longTag,
                    recipeUid = "u".repeat(UserStore.MAX_FOCUS_TEXT_LEN + 10),
                    context = FocusMemoryContext(categoryKey = "c".repeat(UserStore.MAX_FOCUS_TEXT_LEN + 10)),
                ),
            ),
        )
        val m = store.focusMemory(FocusScreens.RECOMMEND)!!
        assertEquals(UserStore.MAX_FOCUS_TEXT_LEN, m.focusTag!!.length)
        assertEquals(UserStore.MAX_FOCUS_TEXT_LEN, m.recipeUid!!.length)
        assertEquals(UserStore.MAX_FOCUS_TEXT_LEN, m.context!!.categoryKey!!.length)

        assertTrue(store.saveFocusMemory(FocusScreens.SEARCH, FocusMemory(focusTag = "uid:\u0000\u0007x")))
        assertEquals("uid:x", store.focusMemory(FocusScreens.SEARCH)?.focusTag)

        assertTrue(store.saveFocusMemory("s".repeat(200), FocusMemory(recipeUid = "uid-y")))
        assertEquals(UserStore.MAX_FOCUS_SCREEN_LEN, store.snapshot().focusMemory.keys.maxByOrNull { it.length }!!.length)
    }

    @Test
    fun fullStateJsonKeepsAllSectionsTogether() {
        val backend = MemoryStorageBackend()
        val store = UserStore(backend) { 42L }
        store.toggleFavorite("howtocook:a")
        store.markViewed("howtocook:a")
        store.toggleTonightMenu("howtocook:a")
        store.saveFocusMemory(FocusScreens.RECOMMEND, FocusMemory(recipeUid = "howtocook:a", focusTag = "hero:detail"))
        store.saveFocusMemory(
            FocusScreens.CATALOG,
            FocusMemory(recipeUid = "howtocook:b", context = FocusMemoryContext(categoryKey = "soup", filterKey = "all")),
        )

        val reloaded = UserStore(backend) { 43L }
        assertEquals(listOf("howtocook:a"), reloaded.favoriteUids())
        assertEquals(1, reloaded.recentCount())
        assertEquals(listOf("howtocook:a"), reloaded.tonightMenuUids())
        assertEquals("howtocook:a", reloaded.focusMemory(FocusScreens.RECOMMEND)?.recipeUid)
        assertEquals("soup", reloaded.focusMemory(FocusScreens.CATALOG)?.context?.categoryKey)

        // 空记忆时不写 focusMemory 字段（不把默认值塞进状态文件）
        val fresh = HowToCookJson.encodeToString(UserState.serializer(), UserState())
        assertFalse(fresh.contains("focusMemory"))
    }
}
