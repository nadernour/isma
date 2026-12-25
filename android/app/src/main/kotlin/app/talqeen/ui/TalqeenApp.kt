package app.talqeen.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.talqeen.R
import app.talqeen.data.reciters
import app.talqeen.data.surahName
import app.talqeen.switchLanguage

private val TwoPanesMinWidth = 840.dp
private val ListPaneWidth = 400.dp

/** Opens the last practice. The surahs are beside it on a wide screen, and behind it on a phone. */
@Composable
fun TalqeenApp(viewModel: SurahListViewModel = viewModel(factory = SurahListViewModel.Factory)) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surfaceContainer) {
        uiState?.let { TalqeenApp(it, viewModel) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TalqeenApp(uiState: SurahListUiState, viewModel: SurahListViewModel) {
    // Another reciter starts with the list, unless this phone has the same surah by him
    var openSurah by rememberSaveable(uiState.reciter.id) { mutableStateOf(uiState.lastSurah) }
    // The player goes on to the next surah by itself, also while this screen is closed
    var lastSurah by rememberSaveable(uiState.reciter.id) { mutableStateOf(uiState.lastSurah) }
    if (lastSurah != uiState.lastSurah) {
        if (openSurah != null && openSurah == lastSurah) openSurah = uiState.lastSurah
        lastSurah = uiState.lastSurah
    }
    val activity = LocalActivity.current
    val otherLanguage = stringResource(R.string.other_language)
    // Kept here, so the list looks the same after a practice. With a taller title, the surah could be out of sight.
    val listState = rememberLazyListState()
    val topBarState = rememberTopAppBarState()
    val hasTwoPanes = LocalWindowInfo.current.containerDpSize.width >= TwoPanesMinWidth

    val surahList = @Composable { modifier: Modifier ->
        SurahListScreen(
            reciters = reciters,
            reciter = uiState.reciter,
            surahs = uiState.surahs,
            downloadOfAll = uiState.downloadOfAll,
            openSurah = openSurah.takeIf { hasTwoPanes },
            onReciterChange = viewModel::setReciter,
            onLanguageSwitch = {
                activity?.switchLanguage(otherLanguage)
                viewModel.languageChanged()
            },
            onOpen = { openSurah = it.number },
            onDownload = viewModel::download,
            onCancelDownload = viewModel::cancelDownload,
            onDownloadAll = viewModel::downloadAll,
            onCancelDownloadOfAll = viewModel::cancelDownloadOfAll,
            onDeleteDownloads = viewModel::deleteDownloads,
            modifier = modifier,
            listState = listState,
            topBarState = topBarState,
        )
    }
    val practice = @Composable { number: Int, onBack: (() -> Unit)? ->
        PracticeScreen(surah = uiState.surahs[number - 1].surah, onBack = onBack)
    }

    if (hasTwoPanes) {
        Row {
            surahList(Modifier.width(ListPaneWidth))
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                openSurah?.let { practice(it, null) } ?: ChooseSurahHint()
            }
        }
    } else {
        BackHandler(enabled = openSurah != null) { openSurah = null }
        AnimatedContent(openSurah, label = "screen", contentKey = { it != null }) { number ->
            if (number == null) surahList(Modifier) else practice(number) { openSurah = null }
        }
    }
}

@Composable
private fun ChooseSurahHint(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.choose_surah),
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
fun surahName(number: Int): String = LocalResources.current.surahName(number)
