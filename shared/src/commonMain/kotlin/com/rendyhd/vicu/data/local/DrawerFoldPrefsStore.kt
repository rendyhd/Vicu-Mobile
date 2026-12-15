package com.rendyhd.vicu.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.rendyhd.vicu.ui.navigation.DrawerSectionsExpanded
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * What is folded in the drawer, kept on this device and never synced (cross-app semantics 13.3):
 * the Projects, Lists and Labels sections, and the projects and categories folded inside Projects.
 * The desktop keeps the same in `config.json` (`sidebar_collapsed_blocks`,
 * `sidebar_collapsed_projects`, `sidebar_collapsed_categories`).
 *
 * Only what is folded is written, so a section that was never touched stays open.
 */
class DrawerFoldPrefsStore(
    private val dataStore: DataStore<Preferences>,
) {
    companion object {
        private val KEY_PROJECTS_FOLDED = booleanPreferencesKey("projects_folded")
        private val KEY_LISTS_FOLDED = booleanPreferencesKey("lists_folded")
        private val KEY_LABELS_FOLDED = booleanPreferencesKey("labels_folded")
        private val KEY_FOLDED_PROJECTS = stringSetPreferencesKey("folded_project_ids")
        private val KEY_FOLDED_CATEGORIES = stringSetPreferencesKey("folded_category_ids")
    }

    val folds: Flow<DrawerSectionsExpanded> = dataStore.data.map { it.folds() }.distinctUntilChanged()

    /**
     * Applies [change] to what is stored. A change, not a whole state: one made while an earlier
     * one is still being written, or just after a sign-out cleared the ids, loses nothing.
     */
    suspend fun update(change: (DrawerSectionsExpanded) -> DrawerSectionsExpanded) {
        dataStore.edit { prefs ->
            val folds = change(prefs.folds())
            prefs.setFolded(KEY_PROJECTS_FOLDED, !folds.projects)
            prefs.setFolded(KEY_LISTS_FOLDED, !folds.lists)
            prefs.setFolded(KEY_LABELS_FOLDED, !folds.tags)
            prefs.setIds(KEY_FOLDED_PROJECTS, folds.collapsedProjectIds.mapTo(mutableSetOf()) { it.toString() })
            prefs.setIds(KEY_FOLDED_CATEGORIES, folds.collapsedCategoryIds)
        }
    }

    /**
     * Forgets the folded projects and categories: their ids belong to the account that is gone.
     * Which sections are folded is a choice about this device's drawer and stays.
     */
    suspend fun clearAccount() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_FOLDED_PROJECTS)
            prefs.remove(KEY_FOLDED_CATEGORIES)
        }
    }

    private fun Preferences.folds() = DrawerSectionsExpanded(
        projects = this[KEY_PROJECTS_FOLDED] != true,
        lists = this[KEY_LISTS_FOLDED] != true,
        tags = this[KEY_LABELS_FOLDED] != true,
        collapsedProjectIds = this[KEY_FOLDED_PROJECTS].orEmpty().mapNotNullTo(mutableSetOf()) { it.toLongOrNull() },
        collapsedCategoryIds = this[KEY_FOLDED_CATEGORIES].orEmpty(),
    )

    private fun MutablePreferences.setFolded(key: Preferences.Key<Boolean>, folded: Boolean) {
        if (folded) this[key] = true else remove(key)
    }

    private fun MutablePreferences.setIds(key: Preferences.Key<Set<String>>, ids: Set<String>) {
        if (ids.isEmpty()) remove(key) else this[key] = ids
    }
}
