package com.safemode.safekeepingforffx.ui.screens.spheregrid

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforffx.data.repository.SphereGridRepository

/** The two kinds of thing the planner keeps, one tab each in the [LibrarySheet]. */
internal enum class LibraryTab(val label: String) {
    /**
     * The whole party's progress in the order it was taken - for keeping track of where everyone is
     * headed and planning ahead - replayed step by step and made live if wanted.
     */
    ROUTES("Party plans"),

    /** A direct way from one node to another that the path finder planned, stepped through node by node. */
    PATHS("Paths")
}

/**
 * Everything the planner has saved, in one sheet with a tab for each kind: party plans, for the
 * whole party's way through the grid, and paths, for getting from one node to another. One place to
 * look, with names that say what each is for.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibrarySheet(
    tab: LibraryTab,
    onTabChange: (LibraryTab) -> Unit,
    routes: List<SphereGridRepository.SavedRoute>,
    paths: List<SphereGridRepository.PointRoute>,
    /** Whether a tap activates a node, which decides the gesture the empty paths hint names. */
    tapActivates: Boolean,
    onDismiss: () -> Unit,
    onViewRoute: (Long) -> Unit,
    onShareRoute: (Long) -> Unit,
    onRenameRoute: (SphereGridRepository.SavedRoute) -> Unit,
    onDeleteRoute: (SphereGridRepository.SavedRoute) -> Unit,
    onDeleteAllRoutes: () -> Unit,
    onImportCode: () -> Unit,
    onViewPath: (Long) -> Unit,
    onRenamePath: (SphereGridRepository.PointRoute) -> Unit,
    onDeletePath: (SphereGridRepository.PointRoute) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                "Library",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)
            )
            PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                LibraryTab.entries.forEach { entry ->
                    val count = when (entry) {
                        LibraryTab.ROUTES -> routes.size
                        LibraryTab.PATHS -> paths.size
                    }
                    Tab(
                        selected = entry == tab,
                        onClick = { onTabChange(entry) },
                        text = { Text("${entry.label} ($count)", maxLines = 1) }
                    )
                }
            }
            Column(modifier = Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
                when (tab) {
                    LibraryTab.ROUTES -> RoutesTab(
                        routes = routes,
                        onView = onViewRoute,
                        onShare = onShareRoute,
                        onRename = onRenameRoute,
                        onDelete = onDeleteRoute,
                        onDeleteAll = onDeleteAllRoutes,
                        onImportCode = onImportCode
                    )

                    LibraryTab.PATHS -> PathsTab(
                        paths = paths,
                        tapActivates = tapActivates,
                        onView = onViewPath,
                        onRename = onRenamePath,
                        onDelete = onDeletePath
                    )
                }
            }
        }
    }
}

/** Party plans: view, share, rename or delete one, or bring one in from a code. */
@Composable
private fun RoutesTab(
    routes: List<SphereGridRepository.SavedRoute>,
    onView: (Long) -> Unit,
    onShare: (Long) -> Unit,
    onRename: (SphereGridRepository.SavedRoute) -> Unit,
    onDelete: (SphereGridRepository.SavedRoute) -> Unit,
    onDeleteAll: () -> Unit,
    onImportCode: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        if (routes.isNotEmpty()) {
            TextButton(onClick = onDeleteAll) {
                Text("Delete all", color = MaterialTheme.colorScheme.error)
            }
        }
        TextButton(onClick = onImportCode) { Text("Import code") }
    }
    if (routes.isEmpty()) {
        Text(
            "No party plans yet. Use \"Save as party plan\" to keep every character's path in the " +
                "order you took it, or import a code someone shared.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
        items(routes, key = { it.id }) { route ->
            RouteRow(
                route = route,
                onView = { onView(route.id) },
                onShare = { onShare(route.id) },
                onRename = { onRename(route) },
                onDelete = { onDelete(route) }
            )
            HorizontalDivider()
        }
    }
}

/** Paths: step through, rename or delete one. */
@Composable
private fun PathsTab(
    paths: List<SphereGridRepository.PointRoute>,
    tapActivates: Boolean,
    onView: (Long) -> Unit,
    onRename: (SphereGridRepository.PointRoute) -> Unit,
    onDelete: (SphereGridRepository.PointRoute) -> Unit
) {
    if (paths.isEmpty()) {
        Text(
            "No paths yet. ${openNodeGesture(tapActivates)} and choose \"Path to here\", " +
                "then Save from the path bar to keep it here and step through it later.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        return
    }
    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
        items(paths, key = { it.id }) { path ->
            PointRouteRow(
                route = path,
                onView = { onView(path.id) },
                onRename = { onRename(path) },
                onDelete = { onDelete(path) }
            )
            HorizontalDivider()
        }
    }
}
