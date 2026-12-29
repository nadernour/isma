package app.isma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.isma.R
import app.isma.data.Footnote
import app.isma.data.Quote

/** Of the height of the screen. Higher, the sheet would be hard to pull down. */
private const val LARGEST_SHEET = 2 / 3f

/**
 * Closes the sheet also when the finger rests after pulling it down. Without any speed, the sheet would
 * close only from below its middle. With the slightest speed, it closes after a short way.
 */
private object ClosesAfterRest : NestedScrollConnection {
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
        if (available.y == 0f) Velocity(0f, -1f) else Velocity.Zero
}

/** What the translators explain at one place of the verse. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FootnoteSheet(footnote: Footnote, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier, sheetState = rememberFullSheetState()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = LocalWindowInfo.current.containerDpSize.height * LARGEST_SHEET)
                .nestedScroll(ClosesAfterRest)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetTitle(stringResource(R.string.footnote, footnote.number))
            FootnoteText(footnote)
        }
    }
}

/** The text of a footnote, and under it the verses that it refers to. */
@Composable
private fun FootnoteText(footnote: Footnote, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(footnote.text, style = MaterialTheme.typography.bodyLarge)
        footnote.quotes.forEach { QuotedVerse(it) }
    }
}

/** The verse, and under it its footnotes. One of them can refer to yet another verse. */
@Composable
private fun QuotedVerse(quote: Quote) {
    val colors = MaterialTheme.colorScheme
    val (surah, verse) = quote.verse
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "${surahName(surah)} · ${stringResource(R.string.verse, verse)}",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = remember(quote, colors) { withFootnoteNumbers(quote.translation, colors.primary) },
            modifier = Modifier.drawBehind { layout?.let { drawFootnoteBackgrounds(it, colors.primaryContainer) } },
            color = colors.onSurfaceVariant,
            onTextLayout = { layout = it },
            style = MaterialTheme.typography.bodyMedium,
        )
        for (footnote in quote.translation.footnotes) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${footnote.number}",
                    color = colors.primary,
                    fontWeight = FontWeight.Medium,
                    style = MaterialTheme.typography.bodyLarge,
                )
                FootnoteText(footnote)
            }
        }
    }
}
