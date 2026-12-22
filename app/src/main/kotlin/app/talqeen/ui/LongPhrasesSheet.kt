package app.talqeen.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.talqeen.R
import app.talqeen.data.LongPhrases

private val secondsRange = 5..30 step 5
private val roundsRange = 1..10

/** Lets the user choose which phrases are long and how often they are practised. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LongPhrasesSheet(
    longPhrases: LongPhrases,
    onChange: (LongPhrases) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (seconds, rounds) = longPhrases
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            Text(
                text = stringResource(R.string.long_phrases),
                modifier = Modifier.padding(bottom = 16.dp),
                style = MaterialTheme.typography.titleLarge,
            )
            Stepper(
                label = stringResource(R.string.longer_than),
                value = seconds,
                range = secondsRange,
                text = pluralStringResource(R.plurals.seconds, seconds, seconds),
                onChange = { onChange(longPhrases.copy(seconds = it)) },
            )
            Stepper(
                label = stringResource(R.string.practise_each),
                value = rounds,
                range = roundsRange,
                text = pluralStringResource(R.plurals.times, rounds, rounds),
                onChange = { onChange(longPhrases.copy(rounds = it)) },
            )
        }
    }
}

@Composable
private fun Stepper(
    label: String,
    value: Int,
    range: IntProgression,
    text: String,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        FilledTonalIconButton(
            onClick = { onChange(value - range.step) },
            enabled = value > range.first,
        ) {
            Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.less, label))
        }
        Text(
            text = text,
            modifier = Modifier.widthIn(min = 104.dp),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        FilledTonalIconButton(
            onClick = { onChange(value + range.step) },
            enabled = value < range.last,
        ) {
            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.more, label))
        }
    }
}
