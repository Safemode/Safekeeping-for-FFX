package com.safemode.safekeepingforffx.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * What a list calls an entry that is done, in both numbers: "found item" and "found items" on the
 * checklists, "fully captured fiend" in the Monster Arena.
 */
data class FoundNoun(val one: String, val many: String) {
    fun count(n: Int): String = "$n ${if (n == 1) one else many}"
}

/** The checklists' word for a ticked entry, matching their "X / Y found" count. */
val FOUND_ITEMS = FoundNoun("found item", "found items")

/**
 * Hides or shows what a list has already found. One icon whose container fills in while hiding is on,
 * rather than two icons that swap, so it reads as a filter that is either active or not. Long-press
 * names it, and a screen reader hears it as a toggle with its state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HideFoundToggle(
    hiding: Boolean,
    onHidingChange: (Boolean) -> Unit,
    noun: FoundNoun,
    modifier: Modifier = Modifier
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(if (hiding) "Show ${noun.many}" else "Hide ${noun.many}") } },
        state = rememberTooltipState(),
        modifier = modifier
    ) {
        FilledTonalIconToggleButton(
            checked = hiding,
            onCheckedChange = onHidingChange,
            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(
                imageVector = Icons.Outlined.VisibilityOff,
                contentDescription = "Hide ${noun.many}",
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Says how much a list is holding back and offers it back. Sits at the end of the list, so a list
 * with everything hidden still says why it is empty and how to undo that.
 */
@Composable
fun HiddenFoundNote(
    count: Int,
    noun: FoundNoun,
    onShow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${noun.count(count)} hidden",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onShow) { Text("Show") }
    }
}
