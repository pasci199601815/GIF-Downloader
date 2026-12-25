package io.github.pasci199601815.gifdownloader.ui

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollIndicatorState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.nonInteractiveScrollbar
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import io.github.pasci199601815.gifdownloader.R
import kotlinx.coroutines.launch

/** A sheet for a long text. Its title and close button stay in view while the text scrolls. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T : Any> TextSheet(
    title: String,
    subtitle: String?,
    text: T?,
    onDismiss: () -> Unit,
    content: LazyListScope.(T) -> Unit,
) {
    // The sheet opens to the height of its text, so it has to wait for the text.
    if (text == null) return
    // Material opens long sheets at half height to keep their actions in reach, but this one is there to be read.
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    val divider by animateColorAsState(
        if (list.canScrollBackward) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
        label = "divider",
    )
    ModalBottomSheet(onDismiss, Modifier.semantics { testTagsAsResourceId = true }, sheetState = sheet) {
        Row(
            Modifier.padding(start = 24.dp, end = 12.dp, bottom = 8.dp),
            verticalAlignment = if (subtitle == null) Alignment.CenterVertically else Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    Modifier.testTag("sheetTitle").semantics { heading() },
                    style = MaterialTheme.typography.titleLarge,
                )
                subtitle?.let { Hint(it) }
            }
            IconButton(
                onClick = { scope.launch { sheet.hide() }.invokeOnCompletion { onDismiss() } },
                IconButtonDefaults.shapes(),
                Modifier.testTag("closeSheet"),
            ) {
                Icon(Icons.Filled.Close, stringResource(R.string.close))
            }
        }
        HorizontalDivider(color = divider)
        LazyColumn(
            Modifier.scrollbar(list.scrollIndicatorState).testTag("sheetText"),
            list,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content(text)
        }
    }
}

@Composable
internal fun SheetLink(@StringRes text: Int, url: String) {
    val context = LocalContext.current
    TextButton({ context.openLink(url) }, contentPadding = PaddingValues(0.dp)) { Text(stringResource(text)) }
}

/** Shows how far the text is scrolled, but only while it moves. */
@Composable
internal fun Modifier.scrollbar(state: ScrollIndicatorState?): Modifier =
    if (state == null) this else nonInteractiveScrollbar(state, Orientation.Vertical)
