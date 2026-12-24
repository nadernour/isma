package app.talqeen.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.talqeen.R
import app.talqeen.data.LongPhrases
import app.talqeen.data.Phrase
import app.talqeen.data.Surah
import app.talqeen.playback.PlayerState
import java.io.File

private val MaxContentWidth = 480.dp
private val MinRingSize = 160.dp
private val MaxRingSize = 280.dp
private val HeightWithoutRing = 432.dp
private val ShortScreenHeight = 480.dp

/** Practises one surah: the sheikh recites a phrase, then the user. */
@Composable
fun PracticeScreen(
    surah: Surah,
    onBack: (() -> Unit)?,
    viewModel: PracticeViewModel = viewModel(factory = PracticeViewModel.Factory),
) {
    LaunchedEffect(surah) { viewModel.open(surah) }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PracticeScreen(
        surah = surah,
        uiState = uiState,
        onBack = onBack,
        onPlayOrPause = viewModel::playOrPause,
        onPreviousPhrase = viewModel::previousPhrase,
        onNextPhrase = viewModel::nextPhrase,
        onListeningChange = viewModel::setListening,
        onVersesChange = viewModel::setVerses,
        onLongPhrasesChange = viewModel::setLongPhrases,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PracticeScreen(
    surah: Surah,
    uiState: PracticeUiState?,
    onBack: (() -> Unit)?,
    onPlayOrPause: () -> Unit,
    onPreviousPhrase: () -> Unit,
    onNextPhrase: () -> Unit,
    onListeningChange: (Boolean) -> Unit,
    onVersesChange: (IntRange) -> Unit,
    onLongPhrasesChange: (LongPhrases) -> Unit,
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(surahName(surah.number)) },
                navigationIcon = { onBack?.let { BackButton(it) } },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        val player = uiState?.player ?: return@Scaffold
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding)) {
            // A phone that is held sideways has no room for the ring above the controls
            val isSideways = maxHeight < ShortScreenHeight && maxWidth > maxHeight
            val ringHeight = if (isSideways) maxHeight * 0.8f else maxHeight - HeightWithoutRing
            val ringSize = minOf(maxWidth * 0.7f, ringHeight).coerceIn(MinRingSize, MaxRingSize)

            val ring = @Composable {
                val rounds = uiState.longPhrases.roundsOf(player.phrase)
                TurnRing(player, rounds, Modifier.size(ringSize))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isSideways) ring()
                Column(
                    modifier = Modifier.widthIn(max = MaxContentWidth).weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ModeSwitch(uiState.isListening, onListeningChange)
                    if (!isSideways) ring()
                    PhraseName(player.phrase, Modifier.hiddenIf(player.isListening))
                    PlayerControls(player, onPlayOrPause, onPreviousPhrase, onNextPhrase)
                    PracticeChoices(surah, uiState, onVersesChange, onLongPhrasesChange)
                }
            }
        }
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
    }
}

/** Two rows that show what is practised. Each one opens a sheet to change it. */
@Composable
private fun PracticeChoices(
    surah: Surah,
    uiState: PracticeUiState,
    onVersesChange: (IntRange) -> Unit,
    onLongPhrasesChange: (LongPhrases) -> Unit,
) {
    var isChoosingVerses by rememberSaveable { mutableStateOf(false) }
    var isChangingLongPhrases by rememberSaveable { mutableStateOf(false) }
    val verses = uiState.verses
    val rounds = uiState.longPhrases.rounds

    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        Choice(
            label = stringResource(R.string.practised_verses),
            value = when {
                verses == 1..surah.verseCount -> stringResource(R.string.whole_surah)
                verses.first == verses.last -> stringResource(R.string.number, verses.first)
                else -> stringResource(R.string.range, verses.first, verses.last)
            },
            shapes = ListItemDefaults.segmentedShapes(0, count = if (uiState.isListening) 1 else 2),
            onClick = { isChoosingVerses = true },
        )
        Choice(
            label = stringResource(R.string.long_phrases),
            value = pluralStringResource(R.plurals.times, rounds, rounds),
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
            onClick = { isChangingLongPhrases = true },
            modifier = Modifier.hiddenIf(uiState.isListening),
        )
    }

    if (isChoosingVerses) {
        VersesSheet(
            verseCount = surah.verseCount,
            selected = verses,
            onSelect = onVersesChange,
            onDismiss = { isChoosingVerses = false },
        )
    }
    if (isChangingLongPhrases) {
        LongPhrasesSheet(
            longPhrases = uiState.longPhrases,
            onChange = onLongPhrasesChange,
            onDismiss = { isChangingLongPhrases = false },
        )
    }
}

@Composable
private fun Choice(
    label: String,
    value: String,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        onClick = onClick,
        modifier = modifier,
        shapes = shapes,
        colors = listItemColors(),
        trailingContent = { Text(value, style = MaterialTheme.typography.bodyLarge) },
        content = { Text(label) },
    )
}

/** Leaves the space of something empty, so that nothing else moves when it disappears. */
private fun Modifier.hiddenIf(isHidden: Boolean): Modifier = if (!isHidden) this else {
    clearAndSetSemantics {}.layout { measurable, constraints ->
        val size = measurable.measure(constraints)
        layout(size.width, size.height) {}
    }
}

@Composable
fun versesName(verses: IntRange): String = when {
    verses.last == 0 -> stringResource(R.string.basmala)
    verses.first == verses.last -> stringResource(R.string.verse, verses.first)
    else -> stringResource(R.string.verses, verses.first, verses.last)
}

@Preview
@Composable
private fun PracticePreview() {
    val phrase = Phrase("", 2, 40, 26..26, 2, 6, recitedMs = 18_000, audio = File(""))
    TalqeenTheme {
        PracticeScreen(
            surah = Surah(2, 286, 17_000_000),
            uiState = PracticeUiState(20..29, false, LongPhrases(), PlayerState(phrase, 2, 7_000, true)),
            onBack = {},
            onPlayOrPause = {},
            onPreviousPhrase = {},
            onListeningChange = {},
            onNextPhrase = {},
            onVersesChange = {},
            onLongPhrasesChange = {},
        )
    }
}
