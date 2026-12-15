package com.rendyhd.vicu.data.local

import com.rendyhd.vicu.data.repository.InMemoryPreferencesDataStore
import com.rendyhd.vicu.ui.navigation.DrawerSectionsExpanded
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DrawerFoldPrefsStoreTest {
    @Test
    fun `a drawer nobody folded anything in is all open`() = runTest {
        val store = DrawerFoldPrefsStore(InMemoryPreferencesDataStore())

        assertEquals(DrawerSectionsExpanded(), store.folds.first())
    }

    @Test
    fun `what is folded is read back by a new store over the same file`() = runTest {
        val file = InMemoryPreferencesDataStore()
        val folds = DrawerSectionsExpanded(
            projects = true,
            lists = false,
            tags = false,
            collapsedProjectIds = setOf(4, 9),
            collapsedCategoryIds = setOf("work", "home"),
        )

        DrawerFoldPrefsStore(file).update { folds }

        assertEquals(folds, DrawerFoldPrefsStore(file).folds.first())
    }

    @Test
    fun `opening everything again leaves nothing folded`() = runTest {
        val store = DrawerFoldPrefsStore(InMemoryPreferencesDataStore())
        store.update { DrawerSectionsExpanded(projects = false, collapsedProjectIds = setOf(4), collapsedCategoryIds = setOf("work")) }

        store.update { DrawerSectionsExpanded() }

        assertEquals(DrawerSectionsExpanded(), store.folds.first())
    }

    @Test
    fun `a change of account forgets the folded projects and categories and keeps the sections`() = runTest {
        val store = DrawerFoldPrefsStore(InMemoryPreferencesDataStore())
        store.update { DrawerSectionsExpanded(tags = false, collapsedProjectIds = setOf(4), collapsedCategoryIds = setOf("work")) }

        store.clearAccount()

        assertEquals(DrawerSectionsExpanded(tags = false), store.folds.first())
    }
}
