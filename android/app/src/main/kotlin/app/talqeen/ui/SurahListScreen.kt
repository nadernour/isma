package app.talqeen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.talqeen.R
import app.talqeen.data.DownloadState
import app.talqeen.data.Reciter
import app.talqeen.data.Surah
import app.talqeen.data.reciters

/** Lists all surahs. A tap downloads a surah, or opens it when it is on the phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahListScreen(
    reciters: List<Reciter>,
    reciter: Reciter,
    surahs: List<SurahUiState>,
    openSurah: Int?,
    onReciterChange: (Reciter) -> Unit,
    onLanguageSwitch: () -> Unit,
    onOpen: (Surah) -> Unit,
    onDownload: (Surah) -> Unit,
    onCancelDownload: (Surah) -> Unit,
    onDeleteDownload: (Surah) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    topBarState: TopAppBarState = rememberTopAppBarState(),
) {
    var isChoosingReciter by rememberSaveable { mutableStateOf(false) }
    var surahToDelete by rememberSaveable { mutableStateOf<Int?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(topBarState)
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                subtitle = {
                    ReciterName(
                        reciter = reciter,
                        onClick = { isChoosingReciter = true }.takeIf { reciters.size > 1 },
                    )
                },
                actions = {
                    TextButton(onClick = onLanguageSwitch) {
                        Text(stringResource(R.string.other_language_name))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = innerPadding + PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            itemsIndexed(
                items = surahs,
                key = { _, item -> item.surah.number },
            ) { index, (surah, download) ->
                SurahItem(
                    surah = surah,
                    download = download,
                    shapes = ListItemDefaults.segmentedShapes(index, surahs.size),
                    isOpen = surah.number == openSurah,
                    onClick = {
                        if (download == DownloadState.Ready) onOpen(surah) else onDownload(surah)
                    },
                    onCancelDownload = { onCancelDownload(surah) },
                    onDeleteDownload = { surahToDelete = surah.number },
                )
            }
        }
    }

    if (isChoosingReciter) {
        RecitersSheet(
            reciters = reciters,
            selected = reciter,
            onSelect = onReciterChange,
            onDismiss = { isChoosingReciter = false },
        )
    }
    surahToDelete?.let { number ->
        val surah = surahs[number - 1].surah
        DeleteDialog(
            surah = surah,
            onConfirm = {
                surahToDelete = null
                onDeleteDownload(surah)
            },
            onDismiss = { surahToDelete = null },
        )
    }
}

@Composable
private fun DeleteDialog(surah: Surah, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remove_surah, surahName(surah.number))) },
        text = { Text(stringResource(R.string.remove_explanation, megabytes(surah.downloadBytes))) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.remove)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.keep)) }
        },
    )
}

/** The name of the sheikh. It looks like a button only when there is somebody else to choose. */
@Composable
private fun ReciterName(reciter: Reciter, onClick: (() -> Unit)?) {
    val name = stringResource(reciter.name)
    if (onClick == null) {
        Text(name)
    } else {
        FilledTonalButton(onClick = onClick) {
            Text(name)
            Icon(painterResource(R.drawable.ic_expand), contentDescription = null)
        }
    }
}

@Composable
private fun SurahItem(
    surah: Surah,
    download: DownloadState,
    shapes: ListItemShapes,
    isOpen: Boolean,
    onClick: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
) {
    SegmentedListItem(
        selected = isOpen,
        onClick = onClick,
        shapes = shapes,
        colors = listItemColors(),
        leadingContent = { SurahNumber(surah.number, isReady = download == DownloadState.Ready) },
        supportingContent = { Text(description(surah, download)) },
        trailingContent = {
            when (download) {
                DownloadState.Missing, is DownloadState.Failed -> DownloadSize(surah.downloadBytes)
                is DownloadState.Downloading -> CancelButton(download.progress, onCancelDownload)
                DownloadState.Ready -> IconButton(onClick = onDeleteDownload) {
                    Icon(
                        painter = painterResource(R.drawable.ic_downloaded),
                        contentDescription = stringResource(R.string.remove_download),
                    )
                }
            }
        },
        content = { Text(surahName(surah.number)) },
    )
}

@Composable
private fun description(surah: Surah, download: DownloadState): String = when (download) {
    DownloadState.Downloading(progress = null) -> stringResource(R.string.waiting_for_internet)
    DownloadState.Failed(isStorageFull = true) -> stringResource(R.string.storage_full)
    is DownloadState.Failed -> stringResource(R.string.download_failed)
    else -> pluralStringResource(R.plurals.verse_count, surah.verseCount, surah.verseCount)
}

@Composable
private fun SurahNumber(number: Int, isReady: Boolean) {
    val colors = MaterialTheme.colorScheme
    val downloaded = stringResource(R.string.downloaded)
    Box(
        modifier = Modifier
            .semantics { if (isReady) stateDescription = downloaded }
            .size(40.dp)
            .background(if (isReady) colors.primary else colors.surfaceContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.number, number),
            color = if (isReady) colors.onPrimary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun DownloadSize(bytes: Long) {
    Row(
        modifier = Modifier.padding(end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = megabytes(bytes),
            style = MaterialTheme.typography.bodyMedium,
        )
        Icon(painterResource(R.drawable.ic_download), stringResource(R.string.download))
    }
}

@Composable
private fun megabytes(bytes: Long): String =
    stringResource(R.string.megabytes, (bytes / 1e6).coerceAtLeast(0.1))

/** Cancels a download, and shows in a ring around the button how much has arrived. */
@Composable
private fun CancelButton(progress: Float?, onCancel: () -> Unit) {
    IconButton(onClick = onCancel) {
        CircularProgressIndicator(progress = { progress ?: 0f }, modifier = Modifier.size(40.dp))
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = stringResource(R.string.cancel_download),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Preview
@Composable
private fun SurahListPreview() {
    val states = listOf(
        DownloadState.Ready,
        DownloadState.Downloading(progress = 0.4f),
        DownloadState.Downloading(progress = null),
        DownloadState.Failed(),
        DownloadState.Missing,
    )
    TalqeenTheme {
        SurahListScreen(
            reciters = reciters,
            reciter = reciters.first(),
            surahs = states.mapIndexed { index, state ->
                SurahUiState(Surah(index + 1, verseCount = 7, downloadBytes = 900_000), state)
            },
            openSurah = null,
            onReciterChange = {},
            onLanguageSwitch = {},
            onOpen = {},
            onDownload = {},
            onCancelDownload = {},
            onDeleteDownload = {},
        )
    }
}
