package app.talqeen.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.talqeen.data.Reciter

/** Lets the user choose who recites. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecitersSheet(
    reciters: List<Reciter>,
    selected: Reciter,
    onSelect: (Reciter) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            reciters.forEachIndexed { index, reciter ->
                SegmentedListItem(
                    selected = reciter == selected,
                    onClick = {
                        onSelect(reciter)
                        onDismiss()
                    },
                    shapes = ListItemDefaults.segmentedShapes(index, reciters.size),
                    colors = listItemColors(),
                    content = { Text(stringResource(reciter.name)) },
                )
            }
        }
    }
}
