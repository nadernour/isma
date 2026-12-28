package app.isma.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.isma.R
import app.isma.data.DownloadState
import app.isma.data.Reciter
import app.isma.data.Surah
import app.isma.data.reciters
import app.isma.writeToDeveloper

/** Lists all surahs. A tap plays a surah, and first downloads it when it isn't on the phone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahListScreen(
    reciters: List<Reciter>,
    uiState: SurahListUiState,
    openSurah: Int?,
    onReciterChange: (Reciter) -> Unit,
    onLanguageChange: (String) -> Unit,
    onPlay: (Surah) -> Unit,
    onDownloadAndPlay: (Surah) -> Unit,
    onPause: () -> Unit,
    onDownload: (Surah) -> Unit,
    onCancelDownload: (Surah) -> Unit,
    onCancelDownloadOfAll: () -> Unit,
    onDownloadAllAgain: () -> Unit,
    onCloseFailedDownload: () -> Unit,
    onManageDownloads: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) = BoxWithConstraints(modifier) {
    val hasLargeLetters = hasLargeLetters(maxWidth)
    var isChoosingReciter by rememberSaveable { mutableStateOf(false) }
    val surahs = uiState.surahs
    val lastSurah = uiState.lastSurah?.let { surahs[it - 1].surah }
        ?.takeIf { it.number != openSurah } // On a wide screen it can already be open
    val isDownloadShown = uiState.downloadOfAll !is DownloadState.Missing &&
        uiState.downloadOfAll !is DownloadState.Ready
    LaunchedEffect(lastSurah != null, isDownloadShown) {
        // A new card appears above the visible items, where nobody would see it
        if (listState.firstVisibleItemIndex <= 2) listState.scrollToItem(0)
    }
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .fillMaxWidth()
                    .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(JoinedGap),
            ) {
                ReciterName(
                    reciter = uiState.reciter,
                    onClick = { isChoosingReciter = true }.takeIf { reciters.size > 1 },
                    hasLargeLetters = hasLargeLetters,
                    modifier = Modifier.weight(1f),
                )
                MainMenu(onLanguageChange, onManageDownloads)
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = innerPadding +
                PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(JoinedGap),
        ) {
            if (lastSurah != null) {
                item(key = "continue") {
                    ContinueCard(
                        surah = lastSurah,
                        verse = uiState.lastVerse,
                        isPlaying = lastSurah.number == uiState.playingSurah,
                        onClick = { onPlay(lastSurah) },
                        onPause = onPause,
                    )
                }
            }
            if (uiState.downloadOfAll is DownloadState.Downloading) {
                item(key = "all") {
                    DownloadOfAllProgress(
                        progress = uiState.downloadOfAll.progress,
                        downloadedCount = surahs.count { it.download == DownloadState.Ready },
                        surahCount = surahs.size,
                        onCancel = onCancelDownloadOfAll,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }
            if (uiState.downloadOfAll is DownloadState.Failed) {
                item(key = "all") {
                    DownloadOfAllStopped(
                        isStorageFull = uiState.downloadOfAll.isStorageFull,
                        downloadedCount = surahs.count { it.download == DownloadState.Ready },
                        surahCount = surahs.size,
                        onTryAgain = onDownloadAllAgain,
                        onClose = onCloseFailedDownload,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
            }
            itemsIndexed(surahs, key = { _, it -> it.surah.number }) { index, (surah, download) ->
                SurahItem(
                    surah = surah,
                    download = download,
                    isOpen = surah.number == openSurah,
                    isPlaying = surah.number == uiState.playingSurah,
                    hasLargeLetters = hasLargeLetters,
                    shapes = joinedShapes(index, surahs.size),
                    onClick = {
                        if (download == DownloadState.Ready) onPlay(surah) else onDownloadAndPlay(surah)
                    },
                    onPause = onPause,
                    onDownload = { onDownload(surah) },
                    onCancelDownload = { onCancelDownload(surah) },
                )
            }
        }
    }

    if (isChoosingReciter) {
        RecitersSheet(
            reciters = reciters,
            selected = uiState.reciter,
            onSelect = onReciterChange,
            onDismiss = { isChoosingReciter = false },
        )
    }
}

/** The largest button of the list goes on where the user stopped. */
@Composable
private fun ContinueCard(
    surah: Surah,
    verse: Int,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onPause: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.padding(bottom = 12.dp),
        shape = SingleShape,
        color = MaterialTheme.colorScheme.primary,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 14.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                val typography = MaterialTheme.typography
                Text(stringResource(R.string.continue_practice), style = typography.bodyMedium)
                Text(surahName(surah.number), style = typography.headlineSmall)
                Text(versesName(verse..verse), style = typography.bodyMedium)
            }
            val colors = MaterialTheme.colorScheme
            PlaySign(isPlaying, onPause, ControlHeight, colors.onPrimary)
        }
    }
}

/** What is rarely needed. The app looks and speaks like the phone until the user changes it. */
@Composable
private fun MainMenu(onLanguageChange: (String) -> Unit, onManageDownloads: () -> Unit) {
    val context = LocalContext.current
    var isOpen by rememberSaveable { mutableStateOf(false) }
    var isChoosingLanguage by rememberSaveable { mutableStateOf(false) }
    var isChoosingTheme by rememberSaveable { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(
            onClick = { isOpen = true },
            modifier = Modifier.size(ControlHeight),
            shape = shapeInRow(1, 2),
        ) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.menu))
        }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            shape = SingleShape,
            containerColor = MaterialTheme.colorScheme.surfaceBright, // The list has this color too
        ) {
            val item = @Composable { icon: Int, text: Int, onClick: () -> Unit ->
                DropdownMenuItem(
                    text = {
                        Text(stringResource(text), style = MaterialTheme.typography.titleMedium)
                    },
                    onClick = {
                        isOpen = false
                        onClick()
                    },
                    modifier = Modifier.heightIn(min = ControlHeight),
                    leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
                )
            }
            item(R.drawable.ic_language, R.string.language) { isChoosingLanguage = true }
            item(R.drawable.ic_brightness, R.string.theme) { isChoosingTheme = true }
            item(R.drawable.ic_download, R.string.downloads, onManageDownloads)
            item(R.drawable.ic_mail, R.string.contact_us, context::writeToDeveloper)
        }
    }
    if (isChoosingLanguage) LanguageSheet(onLanguageChange, onDismiss = { isChoosingLanguage = false })
    if (isChoosingTheme) ThemeSheet(onDismiss = { isChoosingTheme = false })
}

/** The name of the sheikh. It looks like a button only when there is somebody else to choose. */
@Composable
private fun ReciterName(
    reciter: Reciter,
    onClick: (() -> Unit)?,
    hasLargeLetters: Boolean,
    modifier: Modifier = Modifier,
) {
    val name = @Composable {
        Row(
            modifier = Modifier.heightIn(min = ControlHeight).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val style = MaterialTheme.typography.titleMedium
            if (hasLargeLetters) {
                TextInWholeWords(stringResource(reciter.name), style, Modifier.weight(1f).padding(vertical = 8.dp))
            } else {
                Text(
                    text = stringResource(reciter.name),
                    modifier = Modifier.weight(1f),
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 20.sp),
                    maxLines = 1,
                    style = style,
                )
            }
            if (onClick != null) Icon(painterResource(R.drawable.ic_expand), contentDescription = null)
        }
    }
    if (onClick == null) {
        Box(modifier) { name() }
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shapeInRow(0, 2),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            name()
        }
    }
}

@Composable
private fun SurahItem(
    surah: Surah,
    download: DownloadState,
    isOpen: Boolean,
    isPlaying: Boolean,
    hasLargeLetters: Boolean,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    onPause: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    val isReady = download == DownloadState.Ready
    val canDownload = download is DownloadState.Missing || download is DownloadState.Failed
    SegmentedListItem(
        selected = isOpen,
        onClick = onClick,
        shapes = shapes,
        colors = listItemColors(),
        verticalAlignment = Alignment.CenterVertically,
        leadingContent = { SurahNumber(surah.number, isReady, hasLargeLetters) },
        supportingContent = {
            Column {
                val description = description(surah, download)
                if (hasLargeLetters && ' ' !in description) { // Only one long word
                    TextInOneLine(AnnotatedString(description), LocalTextStyle.current)
                } else {
                    Text(description)
                }
                // Beside the name there would be no room for it
                if (hasLargeLetters && canDownload) Text(megabytes(surah.downloadBytes))
            }
        },
        trailingContent = {
            when (download) {
                DownloadState.Missing, is DownloadState.Failed ->
                    DownloadButton(surah.downloadBytes.takeIf { !hasLargeLetters }, onDownload)
                is DownloadState.Downloading -> CancelButton(download.progress, onCancelDownload)
                DownloadState.Ready ->
                    PlaySign(isPlaying, onPause, 48.dp, MaterialTheme.colorScheme.secondaryContainer)
            }
        },
        content = {
            val name = surahName(surah.number)
            val style = MaterialTheme.typography.titleLarge
            if (hasLargeLetters) TextInOneLine(AnnotatedString(name), style) else Text(name, style = style)
        },
    )
}

@Composable
private fun description(surah: Surah, download: DownloadState): String = when (download) {
    DownloadState.Downloading(progress = null) -> stringResource(R.string.waiting_for_internet)
    DownloadState.Failed(isStorageFull = true) -> stringResource(R.string.storage_full)
    is DownloadState.Failed -> stringResource(R.string.download_failed)
    is DownloadState.Downloading -> stringResource(R.string.downloading)
    else -> pluralStringResource(R.plurals.verse_count, surah.verseCount, surah.verseCount)
}

@Composable
private fun SurahNumber(number: Int, isReady: Boolean, hasLargeLetters: Boolean) {
    val colors = MaterialTheme.colorScheme
    val downloaded = stringResource(R.string.downloaded)
    Box(
        modifier = Modifier
            .semantics { if (isReady) stateDescription = downloaded }
            .size(44.dp)
            .background(if (isReady) colors.primary else colors.surfaceContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        val text = stringResource(R.string.number, number)
        val style = MaterialTheme.typography.titleMedium
        val color = if (isReady) colors.onPrimary else colors.onSurfaceVariant
        if (hasLargeLetters) {
            CompositionLocalProvider(LocalContentColor provides color) {
                TextInOneLine(AnnotatedString(text), style, Modifier.padding(horizontal = 4.dp))
            }
        } else {
            Text(text, color = color, style = style)
        }
    }
}

/** Only downloads the surah, for later. The rest of the row also plays it. */
@Composable
private fun DownloadButton(bytes: Long?, onDownload: () -> Unit) {
    Row(
        modifier = Modifier.padding(end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bytes?.let { Text(megabytes(it), style = MaterialTheme.typography.bodyMedium) }
        // It reaches over the space around the picture, so that large letters keep their room
        IconButton(onClick = onDownload, modifier = Modifier.size(24.dp).requiredSize(48.dp)) {
            Icon(painterResource(R.drawable.ic_download), stringResource(R.string.download))
        }
    }
}

/**
 * Playing is what the whole row does, so then this is only its picture. While the surah plays, it is
 * a button to pause, and the rest of the row opens the lesson.
 */
@Composable
private fun PlaySign(isPlaying: Boolean, onPause: () -> Unit, size: Dp, color: Color) {
    val sign = @Composable { icon: Int, label: String? ->
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), label, Modifier.size(32.dp), MaterialTheme.colorScheme.primary)
        }
    }
    if (isPlaying) {
        Surface(onClick = onPause, shape = CircleShape, color = color) {
            sign(R.drawable.ic_pause, stringResource(R.string.pause))
        }
    } else {
        Surface(shape = CircleShape, color = color) { sign(R.drawable.ic_play, null) }
    }
}

/** Cancels a download, and shows in a ring around the button how much has arrived. */
@Composable
private fun CancelButton(progress: Float?, onCancel: () -> Unit) {
    IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
        CircularProgressIndicator(progress = { progress ?: 0f }, modifier = Modifier.size(44.dp))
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
    val surahs = states.mapIndexed { index, state ->
        SurahUiState(Surah(index + 1, verseCount = 7, downloadBytes = 900_000), state)
    }
    IsmaTheme {
        SurahListScreen(
            reciters = reciters,
            uiState = SurahListUiState(reciters.first(), surahs, DownloadState.Missing, 1, 5),
            openSurah = null,
            onReciterChange = {},
            onLanguageChange = {},
            onPlay = {},
            onPause = {},
            onDownloadAndPlay = {},
            onDownload = {},
            onCancelDownload = {},
            onCancelDownloadOfAll = {},
            onDownloadAllAgain = {},
            onCloseFailedDownload = {},
            onManageDownloads = {},
        )
    }
}
