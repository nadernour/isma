package app.isma.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withAnnotation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.isma.R
import app.isma.data.SurahText
import app.isma.data.Translation
import app.isma.playback.POSITION_INTERVAL
import app.isma.playback.PlayerState
import kotlinx.coroutines.delay

const val QURAN_TEXT_TAG = "quran text"
const val QURAN_AREA_TAG = "room for the quran text"

/** After the user has moved the translation, it stays there for so long. */
private const val STAY_MS = 5_000L

private const val FOOTNOTE = "footnote"

/** Compared with the letters of the translation. */
private val NumberSize = 0.6.em
private const val NUMBER_SHIFT = 0.38f
private const val NUMBER_MIDDLE = 0.57f

private val QuranFont = FontFamily(Font(R.font.amiri_quran))

/** Only the longest parts on a small screen need it, so it doesn't grow with the letters of the phone. */
val SmallestArabic = 12.dp
private val LargestArabic = 40.sp

/** The signs above and below the letters need room. */
val ArabicStyle = TextStyle(
    fontFamily = QuranFont,
    lineHeight = 2.1.em,
    textAlign = TextAlign.Center,
    textDirection = TextDirection.Rtl,
)

/** A sign for stopping, with the space before it. */
private val StopMark = Regex("\u00A0[\u06D6-\u06DC]")

/**
 * The font draws the signs for stopping so high that they seem to belong to the line above. Lower,
 * they are beside the end of their own word. There they need one more space, to not touch it.
 */
private val BesideTheWord = SpanStyle(baselineShift = BaselineShift(-0.48f))

fun withStopMarksBesideTheirWords(text: String): AnnotatedString = buildAnnotatedString {
    var end = 0
    for (mark in StopMark.findAll(text)) {
        append(text, end, mark.range.first)
        append('\u00A0')
        withStyle(BesideTheWord) { append(mark.value) }
        end = mark.range.last + 1
    }
    append(text, end, text.length)
}

/** In Arabic what the sheikh recites now, and in other languages the meaning of the whole verse. */
@Composable
fun QuranTextView(text: SurahText, player: PlayerState, modifier: Modifier = Modifier) {
    Box(modifier.testTag(QURAN_AREA_TAG), contentAlignment = Alignment.Center) {
        if (booleanResource(R.bool.shows_arabic)) {
            ArabicText(remember(text, player.phrase) { text.arabic(player.phrase) })
        } else {
            val verses = player.phrase.verses
            val progress = if (player.isUsersTurn) 1f else player.turnProgress
            // The sheet keeps its footnotes while the recitation goes on to other verses
            var openVerses by rememberSaveable(text) { mutableStateOf<List<Int>?>(null) }
            TranslationText(
                translation = remember(text, verses) { text.translation(verses) },
                recited = text.recited(player.phrase, progress),
                onFootnotesClick = { openVerses = listOf(verses.first, verses.last) },
            )
            openVerses?.let { (first, last) ->
                FootnotesSheet(text.translation(first..last).footnotes, onDismiss = { openVerses = null })
            }
        }
    }
}

/** The text is as large as fits, and is never scrolled. */
@Composable
private fun ArabicText(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text = remember(text) { withStopMarksBesideTheirWords(text) },
        modifier = modifier.testTag(QURAN_TEXT_TAG),
        style = ArabicStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        autoSize = TextAutoSize.StepBased(
            minFontSize = with(LocalDensity.current) { SmallestArabic.toSp() },
            maxFontSize = LargestArabic,
            stepSize = 1.sp,
        ),
    )
}

/** The number of a footnote is small and high, on a round background. It never starts a line. */
private fun withFootnoteNumbers(translation: Translation, color: Color): AnnotatedString = buildAnnotatedString {
    var end = 0
    for (footnote in translation.footnotes) {
        append(translation.text, end, footnote.place)
        val style = SpanStyle(color, NumberSize, FontWeight.Medium, baselineShift = BaselineShift(NUMBER_SHIFT))
        withAnnotation(FOOTNOTE, footnote.number) {
            withStyle(style) { append("\u00A0${footnote.number}\u00A0") }
        }
        end = footnote.place
    }
    append(translation.text, end, translation.text.length)
}

private fun DrawScope.drawFootnoteBackgrounds(layout: TextLayoutResult, color: Color) {
    val text = layout.layoutInput.text
    val letters = layout.layoutInput.style.fontSize.toPx()
    val height = letters * NumberSize.value * 1.35f
    for (number in text.getStringAnnotations(FOOTNOTE, 0, text.length)) {
        val left = layout.getBoundingBox(number.start).left
        val right = layout.getBoundingBox(number.end - 1).right
        val middle = layout.getLineBaseline(layout.getLineForOffset(number.start)) - letters * NUMBER_MIDDLE
        drawRoundRect(color, Offset(left, middle - height / 2), Size(right - left, height), CornerRadius(height / 2))
    }
}

/**
 * Scrolls by itself, so that what is recited now is about in the middle.
 *
 * @param recited how much of the text is over, from 0 to 1.
 * @param onFootnotesClick is for a tap anywhere on a text with footnotes, because their numbers are small.
 */
@Composable
private fun TranslationText(
    translation: Translation,
    recited: Float,
    onFootnotesClick: () -> Unit,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
    val scrollState = remember(translation) { ScrollState(0) }
    var textHeight by remember(translation) { mutableIntStateOf(0) }
    var isFollowing by remember(translation) { mutableStateOf(true) }
    val isDragged by scrollState.interactionSource.collectIsDraggedAsState()

    LaunchedEffect(translation, isDragged) {
        if (isDragged) {
            isFollowing = false
        } else if (!isFollowing) {
            delay(STAY_MS)
            isFollowing = true
        }
    }
    val target = ((textHeight * recited).toInt() - constraints.maxHeight / 2).coerceAtLeast(0)
    LaunchedEffect(scrollState, target, isFollowing) {
        if (isFollowing) {
            val duration = POSITION_INTERVAL.inWholeMilliseconds.toInt()
            scrollState.animateScrollTo(target, tween(duration, easing = LinearEasing))
        }
    }

    val colors = MaterialTheme.colorScheme
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val click = when {
        translation.footnotes.isEmpty() -> Modifier
        else -> Modifier.clickable(
            interactionSource = null,
            indication = null,
            onClickLabel = stringResource(R.string.footnotes),
            onClick = onFootnotesClick,
        )
    }
    Text(
        text = remember(translation, colors) { withFootnoteNumbers(translation, colors.primary) },
        modifier = Modifier
            .testTag(QURAN_TEXT_TAG)
            .fillMaxWidth()
            .then(click)
            .verticalScroll(scrollState)
            .onSizeChanged { textHeight = it.height }
            .drawBehind { layout?.let { drawFootnoteBackgrounds(it, colors.primaryContainer) } },
        onTextLayout = { layout = it },
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal),
    )
}
