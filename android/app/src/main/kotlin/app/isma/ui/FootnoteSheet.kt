package app.isma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import app.isma.R
import app.isma.data.Footnote
import app.isma.data.surahName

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
fun FootnoteSheet(number: Int, footnote: Footnote, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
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
            SheetTitle(stringResource(R.string.footnote, number))
            Text(footnote.text(LocalResources.current::surahName), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
