package app.isma.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.isma.AppTheme
import app.isma.R
import app.isma.appLanguages
import app.isma.appTheme
import app.isma.data.Reciter
import app.isma.switchTheme

/** Lets the user choose who recites. */
@Composable
fun RecitersSheet(
    reciters: List<Reciter>,
    selected: Reciter,
    onSelect: (Reciter) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChoiceSheet(
        choices = reciters.map { it to stringResource(it.name) },
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/** Lets the user choose the language of the app and of the translation. */
@Composable
fun LanguageSheet(onSelect: (String) -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    ChoiceSheet(
        choices = appLanguages,
        selected = stringResource(R.string.language_code),
        onSelect = onSelect,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/** Lets the user choose the colors of the app. */
@Composable
fun ThemeSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val activity = LocalActivity.current ?: return
    ChoiceSheet(
        choices = listOf(
            AppTheme.PHONE to stringResource(R.string.theme_phone),
            AppTheme.LIGHT to stringResource(R.string.theme_light),
            AppTheme.DARK to stringResource(R.string.theme_dark),
            AppTheme.BLACK to stringResource(R.string.theme_black),
        ),
        selected = activity.appTheme,
        onSelect = activity::switchTheme,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/** A sheet with a list, in which one tap chooses something and closes the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceSheet(
    choices: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberFullSheetState(),
    ) {
        ChoiceList(
            choices = choices,
            selected = selected,
            onSelect = {
                onDismiss()
                onSelect(it)
            },
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        )
    }
}

/** A list in which one tap chooses something. The chosen one is blue. */
@Composable
fun <T> ChoiceList(
    choices: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(JoinedGap)) {
        choices.forEachIndexed { index, (choice, name) ->
            val isSelected = choice == selected
            SegmentedListItem(
                selected = isSelected,
                onClick = { onSelect(choice) },
                shapes = joinedShapes(index, choices.size),
                modifier = Modifier.heightIn(min = ControlHeight),
                colors = choiceColors(),
                verticalAlignment = Alignment.CenterVertically,
                trailingContent = if (isSelected) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                } else {
                    null
                },
                content = { Text(name, style = MaterialTheme.typography.titleMedium) },
            )
        }
    }
}
