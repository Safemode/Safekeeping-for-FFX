package com.safemode.safekeepingforffx.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Badge
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforffx.data.reference.Caution
import com.safemode.safekeepingforffx.domain.ChecklistItem

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ChecklistItemRow(
    item: ChecklistItem,
    onCheckedChange: (Boolean) -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    trackProgress: Boolean = true,
    /**
     * Where a reference row leads, for the lists that have somewhere to send you. Null leaves the
     * row inert, which is still the normal case.
     */
    onClick: (() -> Unit)? = null,
    /** Spoken after the title when [onClick] is set, so the destination isn't a surprise. */
    onClickLabel: String? = null,
    /**
     * A mark on the title saying where [onClick] leads. Only worth showing where some rows lead
     * somewhere and others don't - on a list where every row behaves the same it would repeat itself
     * down the screen without telling you anything.
     */
    onClickIcon: ImageVector? = null,
    /**
     * Toggles the star. Null leaves the row without one - the reserved width goes away with it, so a
     * list that doesn't favorite reads exactly as it did before.
     */
    onFavoriteChange: ((Boolean) -> Unit)? = null,
    /**
     * Ticks the item from a screen that gathers items from other lists, where a tap on the row opens
     * the item rather than ticking it. Shows a checkbox of its own with its own touch target, so the
     * two taps can't be confused. Ignored where [trackProgress] already makes the whole row tick.
     */
    onTickInPlace: ((Boolean) -> Unit)? = null,
    /**
     * Which list this row came from, for the screens that mix several. Styled apart from the item's
     * own [ChecklistItem.tag] so "Item List" and "Restorative" don't read as the same kind of fact.
     * Null wherever a header already says it.
     */
    sourceLabel: String? = null
) {
    val interaction = when {
        // The whole row toggles, not just the checkbox - a wall of tiny tap targets is the
        // main usability failure mode for lists this long. Long-press opens the screenshot.
        trackProgress -> Modifier.combinedClickable(
            role = Role.Checkbox,
            onClick = { onCheckedChange(!item.isChecked) },
            onLongClick = if (item.imageRes != null) onLongPress else null,
            onLongClickLabel = "Show location screenshot"
        )

        onClick != null -> Modifier.clickable(
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick
        )

        // Reference-only lists with nowhere to go take no clicks at all rather than looking
        // interactive and doing nothing.
        else -> Modifier
    }

    // A checkbox that takes its own taps brings 48dp of touch target, so the row gives back its start
    // inset to keep the box and the title where a list row has them.
    val tickInPlace = !trackProgress && onTickInPlace != null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(interaction)
            // The star brings its own 48dp of padding, so the row gives back its end inset rather
            // than pushing the icon a thumb's width in from the edge.
            .padding(
                start = if (tickInPlace) 4.dp else 16.dp,
                end = if (onFavoriteChange != null) 4.dp else 16.dp,
                top = 12.dp,
                bottom = 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (trackProgress) {
            Checkbox(checked = item.isChecked, onCheckedChange = null)
        } else if (onTickInPlace != null) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = onTickInPlace,
                modifier = Modifier.semantics { contentDescription = "Found: ${item.title}" }
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = when {
                        trackProgress -> 16.dp
                        tickInPlace -> 4.dp
                        else -> 0.dp
                    }
                )
        ) {
            // Flows rather than a plain Row: a title can carry a group badge, a screenshot hint and
            // a Dark Aeon name at once, and "Dark Magus Sisters" alone is wider than most phones
            // have left over. Wrapping beats silently clipping the warning.
            FlowRow(itemVerticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null
                )
                sourceLabel?.let {
                    // Quieter than the item's own tag on purpose: it says where the row is filed,
                    // not what it is, and every row on the screen carries one.
                    Badge(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(it)
                    }
                }
                item.tag?.let {
                    Badge(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(it)
                    }
                }
                if (item.imageRes != null) {
                    // A quiet affordance so the long-press is discoverable per row, not just from
                    // the hint at the top of the list.
                    Icon(
                        imageVector = Icons.Outlined.Image,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(16.dp)
                    )
                }
                if (onClick != null && onClickIcon != null) {
                    // Same idea as the screenshot hint. The caller picks the glyph so it can match
                    // the drawer icon of wherever the tap actually goes, rather than only saying
                    // that a tap exists.
                    Icon(
                        imageVector = onClickIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .size(16.dp)
                    )
                }
                item.caution?.let { CautionBadge(it) }
            }
            // Reference lists such as the item list have no place to go and nothing to find, so
            // their rows leave these blank rather than rendering an empty line.
            if (item.location.isNotBlank()) {
                Text(
                    text = item.location,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (item.detail.isNotBlank()) {
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // Only ever set while the list is in story order, where the header above says "you can
            // have this now" and this says what that actually costs.
            item.stageNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            // Only set on a per-character list, where it follows the character picker. Primary
            // colour so it reads as the one line on the row that belongs to the selected character.
            item.characterNote?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            (item.caution as? Caution.Guarded)?.let { guarded ->
                Text(
                    // Phrased to sidestep verb agreement - "Dark Magus Sisters" is plural,
                    // every other Dark Aeon is singular.
                    text = "Guarded by ${guarded.aeon} once you leave Bevelle. Still obtainable, " +
                        "but expect to need endgame stats first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        // Outside the text column so it pins to the row's end and lines up all the way down the
        // list, whatever height the row above it happened to be.
        if (onFavoriteChange != null) {
            FavoriteStar(
                isFavorite = item.isFavorite,
                onFavoriteChange = onFavoriteChange,
                itemName = item.title
            )
        }
    }
}

/**
 * Red for gone-forever, amber for merely-guarded. Using one colour for both would tell the player
 * a Dark Aeon is as final as a destroyed Home, which is the opposite of true.
 */
@Composable
private fun CautionBadge(caution: Caution) {
    val container = when (caution) {
        Caution.Missable -> MaterialTheme.colorScheme.error
        is Caution.Guarded -> MaterialTheme.colorScheme.tertiary
    }
    val content = when (caution) {
        Caution.Missable -> MaterialTheme.colorScheme.onError
        is Caution.Guarded -> MaterialTheme.colorScheme.onTertiary
    }
    Badge(
        containerColor = container,
        contentColor = content,
        modifier = Modifier.padding(start = 8.dp)
    ) {
        Text(caution.label)
    }
}
