package com.safemode.safekeepingforffx.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

/**
 * The one search field in the app, used by Home (searches everything) and by each category screen
 * (searches only itself). Filtering happens as you type; the search button is there to dismiss the
 * keyboard once you can see the results.
 *
 * The field owns its text through [state] rather than taking a value and a callback. A value read
 * back from a ViewModel arrives a moment after the keystroke, and a field fed a stale value resets
 * the keyboard's text under it, which is what scrambled letters typed in quick succession.
 */
@Composable
fun SearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current

    OutlinedTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        placeholder = { Text(placeholder) },
        leadingIcon = {
            IconButton(onClick = { keyboard?.hide() }) {
                Icon(Icons.Filled.Search, contentDescription = "Search")
            }
        },
        trailingIcon = {
            if (state.text.isNotEmpty()) {
                // Deliberately leaves the keyboard up: clearing is almost always the start of a
                // different search, not the end of searching.
                IconButton(onClick = { state.clearText() }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { keyboard?.hide() },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
    )
}

/**
 * The text of a [SearchField] whose filtering happens in a ViewModel. Every edit is passed on to
 * [onQueryChange], including the restored text after rotation or process death, so the ViewModel
 * catches up with whatever the field shows. To clear the search from outside the field, clear this
 * state, not the ViewModel's copy.
 *
 * [key] starts a fresh, empty search when it changes, so one list's search never shows on another.
 */
@Composable
fun rememberSearchState(key: Any?, onQueryChange: (String) -> Unit): TextFieldState {
    val state = rememberSaveable(key, saver = TextFieldState.Saver) { TextFieldState() }
    val report by rememberUpdatedState(onQueryChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { report(it) }
    }
    return state
}
