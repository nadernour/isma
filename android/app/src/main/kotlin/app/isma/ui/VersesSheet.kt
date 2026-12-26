package app.isma.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.isma.R
import kotlinx.coroutines.launch

/**
 * Lets the user choose the first and the last verse.
 *
 * The box with the border is the one that a tap on a verse sets. Nothing closes before "Done".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersesSheet(
    verseCount: Int,
    selected: IntRange,
    onSelect: (IntRange) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    var first by rememberSaveable { mutableIntStateOf(selected.first) }
    var last by rememberSaveable { mutableIntStateOf(selected.last) }
    var isSettingLast by rememberSaveable { mutableStateOf(false) }

    // However the sheet is closed, the choice counts. The surah is loaded only once, at the end
    val close = {
        if (first..last != selected) onSelect(first..last)
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = close, modifier = modifier, sheetState = sheetState) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetTitle(stringResource(R.string.which_verses))
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(JoinedGap),
            ) {
                val box = Modifier.weight(1f)
                VerseBox(R.string.from_verse, first, !isSettingLast, { isSettingLast = false }, shapeInRow(0, 2), box)
                VerseBox(R.string.to_verse, last, isSettingLast, { isSettingLast = true }, shapeInRow(1, 2), box)
            }
            VerseGrid(
                verseCount = verseCount,
                selected = first..last,
                onTap = { verse ->
                    if (isSettingLast) {
                        last = verse
                        first = minOf(first, verse)
                    } else {
                        first = verse
                        last = maxOf(last, verse)
                        isSettingLast = true
                    }
                },
                modifier = Modifier.weight(1f, fill = false),
            )
            TextButton(
                onClick = {
                    first = 1
                    last = verseCount
                    isSettingLast = false
                },
            ) {
                Text(stringResource(R.string.whole_surah), style = MaterialTheme.typography.titleMedium)
            }
            DoneButton(
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { close() } },
            )
        }
    }
}

/** Lets a listener continue with another verse. One tap is enough. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoToVerseSheet(
    verseCount: Int,
    current: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier, sheetState = sheetState) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetTitle(stringResource(R.string.go_to_verse))
            VerseGrid(
                verseCount = verseCount,
                selected = current..current,
                onTap = { verse ->
                    onSelect(verse)
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                },
            )
        }
    }
}

/** Shows the first or the last verse. */
@Composable
private fun VerseBox(
    label: Int,
    verse: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = isSelected,
        onClick = onClick,
        modifier = modifier.heightIn(min = 72.dp),
        shape = shape,
        color = colors.surfaceBright,
        border = if (isSelected) BorderStroke(3.dp, colors.primary) else null,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(label),
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.number, verse),
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun VerseGrid(
    verseCount: Int,
    selected: IntRange,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = ControlHeight),
        modifier = modifier,
        state = rememberLazyGridState(initialFirstVisibleItemIndex = selected.first - 1),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(JoinedGap),
        horizontalArrangement = Arrangement.spacedBy(JoinedGap),
    ) {
        items(verseCount) { index ->
            val verse = index + 1
            VerseButton(
                verse = verse,
                isSelected = verse in selected,
                isFirstOrLast = verse == selected.first || verse == selected.last,
                onClick = { onTap(verse) },
            )
        }
    }
}

/** The verses between the first and the last one: light blue, or dark blue on a dark screen. */
internal val ColorScheme.betweenChosen get() = inversePrimary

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
        shape = if (isFirstOrLast) CircleShape else InnerShape,
        color = when {
            isFirstOrLast -> colors.primary
            isSelected -> colors.betweenChosen
            else -> colors.surfaceBright
        },
        contentColor = when {
            isFirstOrLast -> colors.onPrimary
            isSelected -> colors.onPrimaryContainer
            else -> colors.onSurface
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
