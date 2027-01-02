package app.isma.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.isma.BuildConfig
import app.isma.R
import app.isma.openPage
import app.isma.writeToDeveloper
import java.util.Locale

private const val PROJECT = "github.com/nadernour/isma"

/** Lines that are longer than this are hard to read. */
private val LargestWidth = 560.dp

private val LogoSize = 52.dp

private class Source(@param:StringRes val what: Int, @param:StringRes val name: Int, val page: String)

private val sources = listOf(
    Source(R.string.source_arabic, R.string.tanzil, "tanzil.net"),
    Source(R.string.source_english, R.string.saheeh_international, "quranenc.com"),
    Source(R.string.source_indonesian, R.string.king_fahd_complex, "quranenc.com"),
    Source(R.string.source_font, R.string.amiri_quran, "github.com/aliftype/amiri"),
)

/** What the app is, how to reach us, and where its texts are from. Its title is only read aloud. */
@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.about)
    Column(
        modifier = modifier
            .fillMaxSize()
            .semantics { paneTitle = title }
            .windowInsetsPadding(TopAppBarDefaults.windowInsets) // Nothing scrolls behind the clock
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            BackButton(onBack)
            Text(
                text = stringResource(R.string.about_basmala),
                modifier = Modifier.align(Alignment.Center).padding(horizontal = ControlHeight),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = ArabicStyle.copy(fontSize = 21.sp),
            )
        }
        Column(
            modifier = Modifier.widthIn(max = LargestWidth).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Verse()
            Description()
            Contact()
            Sources()
            Text(
                text = stringResource(R.string.version, versionFor(LocalConfiguration.current.locales[0])),
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

/** The version with the digits of the language. */
fun versionFor(locale: Locale, version: String = BuildConfig.VERSION_NAME): String =
    version.split('.').joinToString(".") { "%d".format(locale, it.toInt()) }

/** The verse that says what the app is for. AboutTextTest compares it with the text of the Quran. */
@Composable
private fun Verse() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val colors = MaterialTheme.colorScheme
        val typography = MaterialTheme.typography
        Text(
            text = stringResource(R.string.about_verse),
            color = colors.primary,
            style = ArabicStyle.copy(fontSize = 28.sp),
        )
        if (booleanResource(R.bool.shows_meaning)) {
            Text(
                text = stringResource(R.string.about_verse_meaning),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = typography.bodyLarge,
            )
        }
        Text(stringResource(R.string.about_verse_place), color = colors.onSurfaceVariant, style = typography.bodyMedium)
    }
}

@Composable
private fun Description() {
    Surface(shape = SingleShape, color = MaterialTheme.colorScheme.surfaceBright) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Logo()
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Text(stringResource(R.string.about_text), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The icon of the app. Phones show only the middle two thirds of its drawing, and so does this. */
@Composable
private fun Logo() {
    Box(
        modifier = Modifier
            .size(LogoSize)
            .clip(RoundedCornerShape(14.dp))
            .background(colorResource(R.color.ic_launcher_background)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(LogoSize * 1.5f),
        )
    }
}

@Composable
private fun Contact() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(JoinedGap)) {
        PressableRow(0, 2, context::writeToDeveloper, R.drawable.ic_mail) {
            Text(stringResource(R.string.contact_us), style = MaterialTheme.typography.titleMedium)
            Note(stringResource(R.string.contact_us_for))
        }
        PressableRow(1, 2, { context.openPage("https://$PROJECT") }, R.drawable.ic_code) {
            Text(stringResource(R.string.project), style = MaterialTheme.typography.titleMedium)
            Note(stringResource(R.string.project_for))
        }
    }
}

@Composable
private fun Sources() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(JoinedGap)) {
        Text(
            text = stringResource(R.string.sources),
            modifier = Modifier.padding(start = 12.dp, bottom = 4.dp).semantics { heading() },
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium,
        )
        sources.forEachIndexed { index, source ->
            PressableRow(index, sources.size, { context.openPage("https://${source.page}") }) {
                Note(stringResource(source.what))
                Text(stringResource(source.name), style = MaterialTheme.typography.titleMedium)
                Text(
                    text = source.page,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

/** One of [count] joined rows. */
@Composable
private fun PressableRow(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    @DrawableRes icon: Int? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shapeInColumn(index, count),
        color = MaterialTheme.colorScheme.surfaceBright,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
        }
    }
}

@Preview
@Composable
private fun AboutPreview() {
    IsmaTheme { Surface(color = MaterialTheme.colorScheme.surfaceContainer) { AboutScreen(onBack = {}) } }
}
