package app.isma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.isma.R
import app.isma.data.Repetition
import kotlinx.coroutines.flow.collectLatest

/** The smallest number is at the bottom, where the thumb is. */
private val roundsToChoose = listOf(Repetition.WITHOUT_END, 10, 5, 3, 2, 1)

/** What can be repeated. Each has a list of its own. */
private enum class Repeated { VERSE, PART, RANGE }

/**
 * Lets the user choose how often to practise each verse, with one tap in a list. Fewer people need to
 * repeat each part, or all the verses together, so these are behind "More options".
 *
 * It looks the same for all verses, because the choice is kept for all of them.
 *
 * @param repeatRange says that all the chosen verses are repeated, with their name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepetitionSheet(
    initial: Repetition,
    repeatRange: String,
    onChange: (Repetition) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Saving takes a moment, and the next choice must not start from the old numbers
    var repetition by remember { mutableStateOf(initial) }
    var repeated by rememberSaveable { mutableStateOf(Repeated.VERSE) }
    // Whoever has changed them sees why more than the verse is repeated
    var isShowingMore by rememberSaveable { mutableStateOf(initial.partRounds > 1 || initial.rangeRounds > 1) }
    val scrollState = rememberScrollState()
    fun choose(rounds: Int) {
        repetition = when (repeated) {
            Repeated.VERSE -> repetition.copy(verseRounds = rounds)
            Repeated.PART -> repetition.copy(partRounds = rounds)
            Repeated.RANGE -> repetition.copy(rangeRounds = rounds)
        }
        if (repeated == Repeated.VERSE) onDismiss()
        repeated = Repeated.VERSE
        onChange(repetition)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier, sheetState = rememberFullSheetState()) {
        Column(
            modifier = Modifier
                .verticalScroll(scrollState)
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SheetTitle(
                when (repeated) {
                    Repeated.VERSE -> stringResource(R.string.repeat_each_verse)
                    Repeated.PART -> stringResource(R.string.each_part)
                    Repeated.RANGE -> repeatRange
                },
                Modifier.padding(horizontal = 8.dp),
            )
            val rounds = when (repeated) {
                Repeated.VERSE -> repetition.verseRounds
                Repeated.PART -> repetition.partRounds
                Repeated.RANGE -> repetition.rangeRounds
            }
            ChoiceList(
                choices = roundsToChoose(repeated, rounds).map { it to times(it) },
                selected = rounds,
                onSelect = ::choose,
            )
            if (repeated == Repeated.VERSE) {
                MoreOptionsButton(isShowingMore, onClick = { isShowingMore = !isShowingMore })
                if (isShowingMore) {
                    LaunchedEffect(Unit) { // A low screen has no room for them without scrolling
                        snapshotFlow { scrollState.maxValue }.collectLatest { scrollState.animateScrollTo(it) }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(JoinedGap)) {
                        Option(
                            label = stringResource(R.string.each_part),
                            value = times(repetition.partRounds),
                            onClick = { repeated = Repeated.PART },
                            shape = shapeInColumn(0, 2),
                        )
                        Option(
                            label = repeatRange,
                            value = times(repetition.rangeRounds),
                            onClick = { repeated = Repeated.RANGE },
                            shape = shapeInColumn(1, 2),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Without end, a part would never let the user reach the rest of its verse.
 *
 * @param current is in the list too. Version 1.0 also had the numbers between these.
 */
private fun roundsToChoose(repeated: Repeated, current: Int): List<Int> =
    (roundsToChoose + current).distinct().sortedDescending()
        .filter { repeated != Repeated.PART || it != Repetition.WITHOUT_END }

@Composable
fun times(rounds: Int): String = when (rounds) {
    Repetition.WITHOUT_END -> stringResource(R.string.without_end)
    else -> pluralStringResource(R.plurals.times, rounds, rounds)
}

@Composable
private fun MoreOptionsButton(isOpen: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = ControlHeight)) {
        Text(stringResource(R.string.more_options), style = MaterialTheme.typography.titleMedium)
        Icon(
            painter = painterResource(R.drawable.ic_expand),
            contentDescription = null,
            modifier = Modifier.padding(start = 8.dp).rotate(if (isOpen) 180f else 0f),
        )
    }
}

/** A row that opens the list with its choices. */
@Composable
private fun Option(label: String, value: String, onClick: () -> Unit, shape: Shape) {
    Surface(onClick = onClick, shape = shape, color = MaterialTheme.colorScheme.surfaceBright) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(value, style = MaterialTheme.typography.titleMedium)
            }
            Icon(painterResource(R.drawable.ic_expand), contentDescription = null)
        }
    }
}

@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineSmall)
}

@Composable
fun DoneButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = ControlHeight)) {
        Text(stringResource(R.string.done), style = MaterialTheme.typography.titleMedium)
    }
}

/** A sheet that is either open as far as it needs, or closed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberFullSheetState(): SheetState = rememberBottomSheetState(
    initialValue = SheetValue.Hidden,
    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
)
