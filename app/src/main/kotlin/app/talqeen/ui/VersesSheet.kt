package app.talqeen.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.talqeen.R
import kotlinx.coroutines.launch

/** Lets the user choose verses with two taps: on the first one and on the last one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersesSheet(
    verseCount: Int,
    selected: IntRange,
    onSelect: (IntRange) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    var firstTapped by remember { mutableStateOf<Int?>(null) }

    fun select(verses: IntRange) {
        onSelect(verses)
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier, sheetState = sheetState) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    if (firstTapped == null) R.string.tap_first_verse else R.string.tap_last_verse,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(onClick = { select(1..verseCount) }) {
                Text(stringResource(R.string.whole_surah))
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 56.dp),
            state = rememberLazyGridState(initialFirstVisibleItemIndex = selected.first - 1),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val verses = firstTapped?.let { it..it } ?: selected
            items(verseCount) { index ->
                val verse = index + 1
                VerseButton(
                    verse = verse,
                    isSelected = verse in verses,
                    isFirstOrLast = verse == verses.first || verse == verses.last,
                    onClick = {
                        firstTapped?.let { select(minOf(it, verse)..maxOf(it, verse)) }
                            ?: run { firstTapped = verse }
                    },
                )
            }
        }
    }
}

@Composable
private fun VerseButton(
    verse: Int,
    isSelected: Boolean,
    isFirstOrLast: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = isSelected,
        onClick = onClick,
        modifier = Modifier.aspectRatio(1f),
        shape = if (isSelected) MaterialTheme.shapes.large else CircleShape,
        color = when {
            isFirstOrLast -> colors.primary
            isSelected -> colors.secondaryContainer
            else -> colors.surfaceContainerHighest
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.number, verse),
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}
