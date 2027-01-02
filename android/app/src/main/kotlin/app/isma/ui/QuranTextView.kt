package app.isma.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.isma.R
import app.isma.data.SurahText
import app.isma.data.Translation
import app.isma.playback.POSITION_INTERVAL
import app.isma.playback.PlayerState
import kotlinx.coroutines.delay

const val ARABIC_TEXT_TAG = "arabic text"
const val MEANING_TEXT_TAG = "meaning of the verse"
const val QURAN_AREA_TAG = "room for the quran text"

/** After the user has moved the translation, it stays there for so long. */
private const val STAY_MS = 5_000L

/** How far from the number of a footnote a tap still opens it. */
private val TapReach = 24.dp

private val QuranFont = FontFamily(Font(R.font.amiri_quran))

/** Only the longest parts on a small screen need it, so it doesn't grow with the letters of the phone. */
val SmallestArabic = 12.dp
private val LargestArabic = 40.sp

/** The most of the room that the Arabic text gets, unless its smallest letters need more. */
private const val ARABIC_SHARE = 0.6f

/**
 * Smaller than the Arabic text, which is what the user learns, but still easy to read from further away.
 * Always the same: letters that change with every part would be restless. A long meaning is scrolled.
 */
private val MeaningSize = 20.sp
private val MeaningLineHeight = 28.sp

/** Around the meaning. A tap there still reaches a footnote at its edge. */
private val MeaningPadding = 8.dp

/** Where the meaning goes on above or below, its lines fade out. */
private val FadeHeight = 16.dp

/** The signs above and below the letters need room. */
val ArabicStyle = TextStyle(
    fontFamily = QuranFont,
    lineHeight = 2.1.em,
    textAlign = TextAlign.Center,
    textDirection = TextDirection.Rtl,
)

/** The word that opens six surahs. Others that start with the same letters, such as in al-A'raf, don't need it. */
private val AlifLamMim = Regex("(\u0627\u0644\u0653)(\u0645\u0653)(?!\\S)")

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

/**
 * The text as it is drawn. The font puts the Lam of Alif Lam Mim on top of its Mim, so the two signs of
 * the madd above them run into each other. A short line between the letters gives both signs room.
 */
fun arabicAsDrawn(text: String): AnnotatedString =
    withStopMarksBesideTheirWords(text.replace(AlifLamMim, "$1\u0640$2"))

/** What the sheikh recites now. Other languages than Arabic have its meaning below it. */
@Composable
fun QuranTextView(text: SurahText, player: PlayerState, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.testTag(QURAN_AREA_TAG), contentAlignment = Alignment.Center) {
        val arabic = remember(text, player.phrase) { arabicAsDrawn(text.arabic(player.phrase)) }
        // After a switch from Arabic, the translation is still being read
        val hasMeaning = booleanResource(R.bool.shows_meaning) && text.hasTranslation
        val room = constraints
        val arabicHeight = if (hasMeaning) arabicHeight(arabic, room) else room.maxHeight
        // The verses and the index of a footnote in all of them. It stays open while the recitation goes on to other verses
        var openFootnote by rememberSaveable(text) { mutableStateOf<List<Int>?>(null) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val density = LocalDensity.current
            ArabicText(arabic, Modifier.heightIn(max = with(density) { arabicHeight.toDp() }))
            if (hasMeaning && arabicHeight < room.maxHeight) {
                val verses = player.phrase.verses
                val progress = if (player.isUsersTurn) 1f else player.turnProgress
                val meaning = remember(text, player.phrase) { text.meaning(player.phrase) }
                TranslationText(
                    translation = meaning,
                    recited = text.recited(player.phrase, progress),
                    onFootnoteClick = { openFootnote = listOf(verses.first, verses.last, meaning.footnotes[it].number - 1) },
                    // Not all that is left: that changes with every part of the verse, and the meaning would jump
                    modifier = Modifier.heightIn(max = with(density) { (room.maxHeight - arabicHeight).toDp() }),
                )
            }
        }
        openFootnote?.takeIf { hasMeaning }?.let { (first, last, index) ->
            val footnotes = text.translation(first..last).footnotes
            FootnoteSheet(footnotes[index], hasTitle = footnotes.size > 1, onDismiss = { openFootnote = null })
        }
    }
}

/**
 * The most room for the Arabic text above the meaning. It is never cut off: when even its smallest
 * letters leave no line for the meaning, it gets everything.
 */
@Composable
private fun arabicHeight(arabic: AnnotatedString, room: Constraints): Int {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(arabic, room, density) {
        with(density) {
            val smallest = ArabicStyle.copy(fontSize = SmallestArabic.toSp())
            val needed = measurer.measure(arabic, smallest, constraints = Constraints(maxWidth = room.maxWidth)).size.height
            val lineOfMeaning = (MeaningLineHeight.toPx() + MeaningPadding.toPx() * 2).toInt()
            val most = room.maxHeight - lineOfMeaning
            if (needed <= most) minOf((room.maxHeight * ARABIC_SHARE).toInt(), most).coerceAtLeast(needed) else room.maxHeight
        }
    }
}

/** The text is as large as fits, and is never scrolled. */
@Composable
private fun ArabicText(text: AnnotatedString, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        modifier = modifier.testTag(ARABIC_TEXT_TAG),
        style = ArabicStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        autoSize = TextAutoSize.StepBased(
            minFontSize = with(LocalDensity.current) { SmallestArabic.toSp() },
            maxFontSize = LargestArabic,
            stepSize = 1.sp,
        ),
    )
}

/**
 * Scrolls by itself, so that what is recited now is about in the middle.
 *
 * @param recited how much of the text is over, from 0 to 1.
 * @param onFootnoteClick gets the index of the footnote.
 */
@Composable
private fun TranslationText(
    translation: Translation,
    recited: Float,
    onFootnoteClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier) {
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
    val padding = with(LocalDensity.current) { MeaningPadding.roundToPx() }
    val visibleHeight = constraints.maxHeight - padding * 2
    val target = ((textHeight * recited).toInt() - visibleHeight / 2).coerceAtLeast(0)
    LaunchedEffect(scrollState, target, isFollowing) {
        if (isFollowing) {
            val duration = POSITION_INTERVAL.inWholeMilliseconds.toInt()
            scrollState.animateScrollTo(target, tween(duration, easing = LinearEasing))
        }
    }

    val colors = MaterialTheme.colorScheme
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentOnFootnoteClick by rememberUpdatedState(onFootnoteClick)
    val text = remember(translation, colors) {
        withFootnoteNumbers(translation, colors.primary) { currentOnFootnoteClick(it) }
    }
    // Around the text too, because a number can be at its edge
    val taps = Modifier.pointerInput(translation) {
        detectTapGestures { tap ->
            val top = padding - scrollState.value
            layout?.let { footnoteNear(tap - Offset(0f, top.toFloat()), it, TapReach.toPx()) }
                ?.let { currentOnFootnoteClick(it) }
        }
    }
    Box(Modifier.fillMaxWidth().then(taps).padding(vertical = MeaningPadding)) {
        Text(
            text = text,
            modifier = Modifier
                .testTag(MEANING_TEXT_TAG)
                .fillMaxWidth()
                .fadeWhereItGoesOn(scrollState, colors.surfaceContainer)
                .verticalScroll(scrollState)
                .onSizeChanged { textHeight = it.height }
                .drawBehind { layout?.let { drawFootnoteBackgrounds(it, colors.primaryContainer) } },
            onTextLayout = { layout = it },
            textAlign = TextAlign.Center,
            color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = MeaningSize, lineHeight = MeaningLineHeight),
        )
    }
}

/** Draws the background over the first and the last line, which needs less than making the text transparent. */
private fun Modifier.fadeWhereItGoesOn(scrollState: ScrollState, background: Color) = drawWithContent {
    drawContent()
    val height = FadeHeight.toPx()
    val clear = background.copy(alpha = 0f)
    if (scrollState.canScrollBackward) {
        drawRect(Brush.verticalGradient(listOf(background, clear), endY = height), size = size.copy(height = height))
    }
    if (scrollState.canScrollForward) {
        val top = size.height - height
        drawRect(Brush.verticalGradient(listOf(clear, background), top, size.height), Offset(0f, top))
    }
}
