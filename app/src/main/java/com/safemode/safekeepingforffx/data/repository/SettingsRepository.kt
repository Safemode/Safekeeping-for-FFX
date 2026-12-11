package com.safemode.safekeepingforffx.data.repository

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.safemode.safekeepingforffx.data.reference.GameVersion
import com.safemode.safekeepingforffx.data.reference.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * User preferences. Kept in DataStore rather than the Room database because these are single
 * scalar settings, not progress data - nothing to query or join.
 */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val gameVersion: Flow<GameVersion> = dataStore.data.map { preferences ->
        // Stored by name so the value survives reordering the enum.
        preferences[GAME_VERSION]
            ?.let { stored -> GameVersion.entries.firstOrNull { it.name == stored } }
            ?: GameVersion.DEFAULT
    }

    val theme: Flow<ThemePreference> = dataStore.data.map { preferences ->
        preferences[THEME]
            ?.let { stored -> ThemePreference.entries.firstOrNull { it.name == stored } }
            ?: ThemePreference.DEFAULT
    }

    /**
     * Whether the top bar shows a help button on screens that have tips. Defaults to true, so the
     * guidance is a tap away the first time a list is opened. Turning it off hides the button on
     * every screen.
     */
    val showHelp: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[SHOW_HELP] ?: true
    }

    /**
     * How a tap behaves on the Sphere Grid. When true, a tap activates the node for the current
     * character and a long-press opens details, which is the faster way to build a path; when false,
     * a tap opens the node's details. Defaults to true. Installs from before 1.0.6, when the
     * default was false, are kept on false by [TapActivatesDefault].
     */
    val sphereGridTapActivates: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[SPHERE_GRID_TAP_ACTIVATES] ?: true
    }

    /**
     * Pins the tap-to-activate setting on the first launch of 1.0.6, when its default changed
     * from false to true. A setting the player never touched isn't stored, so changing the default
     * alone would also flip it for everyone who has been using the planner with tap-to-open. An
     * update writes the old default (false) and a fresh install writes the new one (true). Writing
     * it either way means this runs only once: after that the key is present.
     *
     * [isExistingInstall] is asked only when the key is missing, and must be true for an update and
     * false for a first install.
     */
    class TapActivatesDefault(
        private val isExistingInstall: () -> Boolean
    ) : DataMigration<Preferences> {
        override suspend fun shouldMigrate(currentData: Preferences): Boolean =
            SPHERE_GRID_TAP_ACTIVATES !in currentData

        override suspend fun migrate(currentData: Preferences): Preferences =
            currentData.toMutablePreferences().apply {
                this[SPHERE_GRID_TAP_ACTIVATES] = !isExistingInstall()
            }

        override suspend fun cleanUp() = Unit
    }

    /**
     * What the Sphere Grid node editor offers. Defaults to false, the short list: the spheres a
     * max-stats plan actually places - HP +300, MP +40 and the +4 attributes - and no abilities.
     * True restores the full catalog, every attribute value and all 85 abilities.
     */
    val sphereGridFullNodeEditor: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[SPHERE_GRID_FULL_NODE_EDITOR] ?: false
    }

    /**
     * How one list is ordered, as a stored enum name, or null if the player never chose. Kept per
     * list under its own key rather than as one shared setting: the orders mean different things
     * list by list, so putting Celestial Weapons in story order should not disturb anything else.
     * Resolving the name is left to the caller - the orders are a UI concern, each screen has its
     * own set of them, and an unrecognised name here is the same "never chose" case as null.
     *
     * [categoryId] is any stable key. It is a category id for the checklists and a fixed constant
     * for Favorites, which orders itself the same way without being a category.
     */
    fun checklistSort(categoryId: String): Flow<String?> = dataStore.data.map { preferences ->
        preferences[checklistSortKey(categoryId)]
    }

    suspend fun setChecklistSort(categoryId: String, sort: String) {
        dataStore.edit { it[checklistSortKey(categoryId)] = sort }
    }

    /**
     * Whether one list hides what has already been found. Kept per list, like [checklistSort]:
     * clearing the found primers out of view says nothing about how the Monster Arena should look.
     * False until the player turns it on.
     *
     * [listId] is a category id for the checklists and a fixed key for the Monster Arena and the
     * Missables Timeline.
     */
    fun hideFound(listId: String): Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[hideFoundKey(listId)] ?: false
    }

    suspend fun setHideFound(listId: String, hide: Boolean) {
        dataStore.edit { it[hideFoundKey(listId)] = hide }
    }

    /**
     * The order the Home progress cards are shown in, as a list of route ids, or empty if the player
     * never reordered them. Stored as a single delimited string rather than a key per card: it is one
     * ordering, always read and written whole. A route the current build no longer has is harmless
     * here - Home resolves these against the cards it actually has and ignores the rest.
     */
    val homeOrder: Flow<List<String>> = dataStore.data.map { preferences ->
        preferences[HOME_ORDER].toIdList()
    }

    /** Route ids the player has hidden from Home. Their screens stay reachable from the drawer. */
    val homeHidden: Flow<Set<String>> = dataStore.data.map { preferences ->
        preferences[HOME_HIDDEN].toIdList().toSet()
    }

    suspend fun setHomeOrder(order: List<String>) {
        dataStore.edit { it[HOME_ORDER] = order.joinToString(ID_DELIMITER) }
    }

    suspend fun setHomeHidden(hidden: Set<String>) {
        dataStore.edit { it[HOME_HIDDEN] = hidden.joinToString(ID_DELIMITER) }
    }

    suspend fun setGameVersion(version: GameVersion) {
        dataStore.edit { it[GAME_VERSION] = version.name }
    }

    suspend fun setShowHelp(show: Boolean) {
        dataStore.edit { it[SHOW_HELP] = show }
    }

    suspend fun setSphereGridTapActivates(value: Boolean) {
        dataStore.edit { it[SPHERE_GRID_TAP_ACTIVATES] = value }
    }

    suspend fun setSphereGridFullNodeEditor(value: Boolean) {
        dataStore.edit { it[SPHERE_GRID_FULL_NODE_EDITOR] = value }
    }

    /**
     * The saved Sphere Grid route the live grid was loaded from or last saved to, or null for none.
     * Lets "Save route" offer to update that route instead of only creating a new one. Deliberately
     * left out of [snapshot]/[restore]: route row ids are reassigned on restore, so a backed-up id
     * would point at the wrong route - the planner resolves this id against the live library and
     * treats a miss as "no route loaded".
     */
    val activeSphereGridRouteId: Flow<Long?> = dataStore.data.map { preferences ->
        preferences[ACTIVE_SPHERE_GRID_ROUTE_ID]
    }

    suspend fun setActiveSphereGridRouteId(id: Long?) {
        dataStore.edit { preferences ->
            if (id == null) preferences.remove(ACTIVE_SPHERE_GRID_ROUTE_ID)
            else preferences[ACTIVE_SPHERE_GRID_ROUTE_ID] = id
        }
    }

    suspend fun setTheme(theme: ThemePreference) {
        dataStore.edit { it[THEME] = theme.name }
    }

    /**
     * Every setting at once, for writing a backup file. Enums are read as their stored names rather
     * than resolved values, so a name this build no longer recognises still round-trips through a
     * backup instead of being silently rewritten to the default.
     */
    suspend fun snapshot(): Snapshot {
        val preferences = dataStore.data.first()
        return Snapshot(
            gameVersion = preferences[GAME_VERSION],
            theme = preferences[THEME],
            showHelp = preferences[SHOW_HELP],
            sphereGridTapActivates = preferences[SPHERE_GRID_TAP_ACTIVATES],
            sphereGridFullNodeEditor = preferences[SPHERE_GRID_FULL_NODE_EDITOR],
            // Null when the player never set one, so a restore can tell "leave Home as it is" apart
            // from "the player deliberately cleared the order / hid nothing".
            homeOrder = preferences[HOME_ORDER]?.let { it.toIdList() },
            homeHidden = preferences[HOME_HIDDEN]?.let { it.toIdList() },
            // Collected by prefix rather than listed one by one, since there is a key per category
            // and the set of categories is not this class's business.
            checklistSorts = preferences.asMap()
                .mapNotNull { (key, value) ->
                    val categoryId = key.name.removePrefix(CHECKLIST_SORT_PREFIX)
                        .takeIf { it != key.name && it.isNotEmpty() } ?: return@mapNotNull null
                    (value as? String)?.let { categoryId to it }
                }
                .toMap(),
            // Collected the same way, one key per list.
            hideFound = preferences.asMap()
                .mapNotNull { (key, value) ->
                    val listId = key.name.removePrefix(HIDE_FOUND_PREFIX)
                        .takeIf { it != key.name && it.isNotEmpty() } ?: return@mapNotNull null
                    (value as? Boolean)?.let { listId to it }
                }
                .toMap()
        )
    }

    /**
     * Applies a snapshot from a backup in one edit, so the app never observes half-restored
     * settings. A null field is left as-is, and an enum name this build doesn't know is dropped
     * rather than written - that way a bad value can't wedge the app into an unreadable state.
     */
    suspend fun restore(snapshot: Snapshot) {
        dataStore.edit { preferences ->
            snapshot.gameVersion
                ?.takeIf { stored -> GameVersion.entries.any { it.name == stored } }
                ?.let { preferences[GAME_VERSION] = it }
            snapshot.theme
                ?.takeIf { stored -> ThemePreference.entries.any { it.name == stored } }
                ?.let { preferences[THEME] = it }
            snapshot.showHelp?.let { preferences[SHOW_HELP] = it }
            snapshot.sphereGridTapActivates?.let { preferences[SPHERE_GRID_TAP_ACTIVATES] = it }
            snapshot.sphereGridFullNodeEditor?.let { preferences[SPHERE_GRID_FULL_NODE_EDITOR] = it }
            // A file from before this feature has null for both, which leaves Home untouched. A file
            // that does carry them applies them exactly, empty list included, so restoring a backup
            // where nothing was hidden really does un-hide everything.
            snapshot.homeOrder?.let { preferences[HOME_ORDER] = it.joinToString(ID_DELIMITER) }
            snapshot.homeHidden?.let { preferences[HOME_HIDDEN] = it.joinToString(ID_DELIMITER) }
            // Same rule as the fields above: a category the file doesn't mention keeps whatever
            // order it already had, rather than being reset by an unrelated restore.
            snapshot.checklistSorts.forEach { (categoryId, sort) ->
                if (categoryId.isNotBlank() && sort.isNotBlank()) {
                    preferences[checklistSortKey(categoryId)] = sort
                }
            }
            snapshot.hideFound.forEach { (listId, hide) ->
                if (listId.isNotBlank()) preferences[hideFoundKey(listId)] = hide
            }
        }
    }

    /** Every setting as stored. A null field means the player never set it, so it's at its default. */
    data class Snapshot(
        val gameVersion: String?,
        val theme: String?,
        val showHelp: Boolean?,
        val sphereGridTapActivates: Boolean?,
        val sphereGridFullNodeEditor: Boolean?,
        /** Category id to stored order name. Absent categories are at their default. */
        val checklistSorts: Map<String, String> = emptyMap(),
        /** Home card order as route ids, or null if the player never reordered them. */
        val homeOrder: List<String>? = null,
        /** Route ids hidden from Home, or null if the player never changed what's shown. */
        val homeHidden: List<String>? = null,
        /** List id to whether it hides what is found. Absent lists show everything. */
        val hideFound: Map<String, Boolean> = emptyMap()
    )

    private companion object {
        val GAME_VERSION = stringPreferencesKey("game_version")
        val THEME = stringPreferencesKey("theme")
        val SHOW_HELP = booleanPreferencesKey("show_help")
        val SPHERE_GRID_TAP_ACTIVATES = booleanPreferencesKey("sphere_grid_tap_activates")
        val SPHERE_GRID_FULL_NODE_EDITOR = booleanPreferencesKey("sphere_grid_full_node_editor")
        val ACTIVE_SPHERE_GRID_ROUTE_ID = longPreferencesKey("active_sphere_grid_route_id")
        val HOME_ORDER = stringPreferencesKey("home_order")
        val HOME_HIDDEN = stringPreferencesKey("home_hidden")

        /** One key per category, e.g. `checklist_sort_celestial_weapons`. */
        const val CHECKLIST_SORT_PREFIX = "checklist_sort_"

        fun checklistSortKey(categoryId: String) =
            stringPreferencesKey("$CHECKLIST_SORT_PREFIX$categoryId")

        /** One key per list, e.g. `hide_found_al_bhed_primers`. */
        const val HIDE_FOUND_PREFIX = "hide_found_"

        fun hideFoundKey(listId: String) = booleanPreferencesKey("$HIDE_FOUND_PREFIX$listId")

        /**
         * Newline rather than comma so an id that ever contained a comma couldn't split into two.
         * Route ids don't today, but the store shouldn't depend on that staying true.
         */
        const val ID_DELIMITER = "\n"

        /** A stored list back to ids, dropping blanks so a trailing delimiter can't yield an empty id. */
        fun String?.toIdList(): List<String> =
            this?.split(ID_DELIMITER)?.filter { it.isNotEmpty() } ?: emptyList()
    }
}
