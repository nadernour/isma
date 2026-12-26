package app.isma.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.isma.R
import app.isma.data.DownloadState
import app.isma.data.Reciter

/** Downloads or removes all surahs of a sheikh. A single surah is downloaded in the list of surahs. */
@Composable
fun DownloadsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = viewModel(factory = DownloadsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DownloadsScreen(
        reciters = uiState.orEmpty(),
        onBack = onBack,
        onDownloadAll = viewModel::downloadAll,
        onCancelDownload = viewModel::cancelDownload,
        onRemoveAll = viewModel::removeAll,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadsScreen(
    reciters: List<ReciterDownloads>,
    onBack: () -> Unit,
    onDownloadAll: (Reciter) -> Unit,
    onCancelDownload: (Reciter) -> Unit,
    onRemoveAll: (Reciter) -> Unit,
    modifier: Modifier = Modifier,
) {
    var reciterToDownload by rememberSaveable { mutableStateOf<String?>(null) }
    var reciterToRemove by rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(stringResource(R.string.downloads), style = MaterialTheme.typography.headlineSmall)
                },
                modifier = Modifier.padding(horizontal = 4.dp),
                navigationIcon = { BackButton(onBack) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(reciters, key = { it.reciter.id }) { downloads ->
                ReciterCard(
                    downloads = downloads,
                    onDownloadAll = { reciterToDownload = downloads.reciter.id },
                    onCancelDownload = { onCancelDownload(downloads.reciter) },
                    onRemoveAll = { reciterToRemove = downloads.reciter.id },
                )
            }
        }
    }

    reciters.find { it.reciter.id == reciterToDownload }?.let { downloads ->
        QuestionDialog(
            question = stringResource(R.string.download_all_question),
            explanation =
                stringResource(R.string.download_all_explanation, megabytes(downloads.missingBytes)),
            yes = stringResource(R.string.download),
            no = stringResource(R.string.not_now),
            onYes = { onDownloadAll(downloads.reciter) },
            onDismiss = { reciterToDownload = null },
        )
    }
    reciters.find { it.reciter.id == reciterToRemove }?.let { downloads ->
        QuestionDialog(
            question = stringResource(R.string.remove_all_question),
            explanation = stringResource(
                R.string.remove_all_explanation,
                stringResource(downloads.reciter.name),
                megabytes(downloads.downloadedBytes),
            ),
            yes = stringResource(R.string.remove),
            no = stringResource(R.string.keep),
            onYes = { onRemoveAll(downloads.reciter) },
            onDismiss = { reciterToRemove = null },
        )
    }
}

/** What is on the phone of one sheikh, and at most two buttons to change it. */
@Composable
private fun ReciterCard(
    downloads: ReciterDownloads,
    onDownloadAll: () -> Unit,
    onCancelDownload: () -> Unit,
    onRemoveAll: () -> Unit,
) {
    val name = stringResource(downloads.reciter.name)
    val count = downloads.downloadedCount
    val state = downloads.downloadOfAll
    Surface(shape = SingleShape, color = MaterialTheme.colorScheme.surfaceBright) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.padding(horizontal = 8.dp)) {
                Text(name, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (count == 0) {
                        stringResource(R.string.no_downloads)
                    } else {
                        pluralStringResource(R.plurals.surah_count, count, count) + " · " +
                            megabytes(downloads.downloadedBytes)
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (state is DownloadState.Downloading) {
                DownloadOfAllProgress(state.progress, count, downloads.surahCount, onCancelDownload)
                return@Column
            }
            val canDownload = count < downloads.surahCount
            val buttonCount = if (canDownload && count > 0) 2 else 1
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(JoinedGap),
            ) {
                if (canDownload) {
                    FilledTonalButton(
                        onClick = onDownloadAll,
                        modifier = Modifier.weight(1f).cardButton(R.string.download_all, name),
                        shape = shapeInRow(0, buttonCount),
                    ) {
                        ButtonText(stringResource(R.string.download_all))
                    }
                }
                if (count > 0) {
                    FilledTonalButton(
                        onClick = onRemoveAll,
                        modifier = Modifier.weight(1f).cardButton(R.string.remove_all, name),
                        shape = shapeInRow(buttonCount - 1, buttonCount),
                    ) {
                        ButtonText(stringResource(R.string.remove_all))
                    }
                }
            }
            if (state is DownloadState.Failed) {
                Text(
                    text = stringResource(
                        if (state.isStorageFull) R.string.all_storage_full else R.string.all_failed,
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

/** Every card has the same buttons, so a screen reader also says whose they are. */
@Composable
private fun Modifier.cardButton(@StringRes text: Int, reciter: String): Modifier {
    val description = "${stringResource(text)}: $reciter"
    return this
        .fillMaxHeight()
        .heightIn(min = ControlHeight)
        .semantics { contentDescription = description }
}

@Composable
private fun ButtonText(text: String) {
    Text(
        text = text,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
fun DownloadOfAllProgress(
    progress: Float?,
    downloadedCount: Int,
    surahCount: Int,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = SingleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (progress == null) {
                        stringResource(R.string.waiting_for_internet)
                    } else {
                        stringResource(R.string.downloading_all, downloadedCount, surahCount)
                    },
                )
                LinearProgressIndicator(progress = { progress ?: 0f }, Modifier.fillMaxWidth())
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(ControlHeight)) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.cancel_download))
            }
        }
    }
}

/** Takes the place of the progress, and stays until the user has seen it. */
@Composable
fun DownloadOfAllStopped(
    isStorageFull: Boolean,
    downloadedCount: Int,
    surahCount: Int,
    onTryAgain: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = SingleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.download_stopped, downloadedCount, surahCount),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    if (isStorageFull) Text(stringResource(R.string.all_storage_full))
                }
                IconButton(onClick = onClose, modifier = Modifier.size(ControlHeight)) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.close))
                }
            }
            Button(
                onClick = onTryAgain,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = ControlHeight),
                shape = SingleShape,
            ) {
                ButtonText(stringResource(R.string.try_again))
            }
        }
    }
}

@Composable
private fun QuestionDialog(
    question: String,
    explanation: String,
    yes: String,
    no: String,
    onYes: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(question, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(explanation) },
        confirmButton = {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(JoinedGap),
            ) {
                val button = Modifier.weight(1f).fillMaxHeight().heightIn(min = ControlHeight)
                FilledTonalButton(onDismiss, button, shape = shapeInRow(0, 2)) { ButtonText(no) }
                Button(
                    onClick = {
                        onDismiss()
                        onYes()
                    },
                    modifier = button,
                    shape = shapeInRow(1, 2),
                ) {
                    ButtonText(yes)
                }
            }
        },
        shape = SingleShape,
        containerColor = MaterialTheme.colorScheme.surfaceBright,
    )
}

@Composable
fun megabytes(bytes: Long): String =
    stringResource(R.string.megabytes, (bytes / 1e6).coerceAtLeast(0.1))
