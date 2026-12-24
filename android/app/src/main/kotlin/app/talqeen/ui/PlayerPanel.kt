package app.talqeen.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.talqeen.R
import app.talqeen.data.Phrase
import app.talqeen.playback.POSITION_INTERVAL
import app.talqeen.playback.PlayerState

private val RingThickness = 10.dp
private val RingWavelength = 56.dp
private val MaxSwitchWidth = 280.dp

/** A ring that fills during a turn: as a wave while he recites, and as a calm line for the user. */
@Composable
fun TurnRing(player: PlayerState, rounds: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val color = if (player.isUsersTurn) colors.tertiary else colors.primary
    val text = when {
        player.isListening -> versesName(player.phrase.verses)
        player.isUsersTurn -> stringResource(R.string.your_turn)
        else -> stringResource(R.string.listen)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        // A new turn starts with an empty ring instead of winding the old one back
        key(player.phrase, player.round, player.isUsersTurn) { Ring(player, color) }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = text,
                color = color,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineLarge,
            )
            if (rounds > 1 && !player.isListening) RoundDots(player.round, rounds, color)
        }
    }
}

@Composable
private fun Ring(player: PlayerState, color: Color) {
    val progress by animateFloatAsState(
        targetValue = player.turnProgress,
        animationSpec = tween(POSITION_INTERVAL.inWholeMilliseconds.toInt(), easing = LinearEasing),
        label = "progress of the turn",
    )
    val stroke = with(LocalDensity.current) { Stroke(RingThickness.toPx(), cap = StrokeCap.Round) }
    CircularWavyProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxSize(),
        color = color,
        trackColor = MaterialTheme.colorScheme.outlineVariant,
        stroke = stroke,
        trackStroke = stroke,
        amplitude = { if (player.isUsersTurn) 0f else 1f },
        wavelength = RingWavelength,
        waveSpeed = if (player.isPlaying) RingWavelength / 2 else 0.dp,
    )
}

/** Shows how often a long phrase is practised, with a dot for every time. */
@Composable
private fun RoundDots(round: Int, rounds: Int, color: Color) {
    val description = stringResource(R.string.round, round, rounds)
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(rounds) { index ->
            val dotColor =
                if (index < round) color else MaterialTheme.colorScheme.outlineVariant
            Box(Modifier.size(8.dp).background(dotColor, CircleShape))
        }
    }
}

/** Switches between practising and only listening. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModeSwitch(
    isListening: Boolean,
    onChange: (isListening: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val modes = listOf(false to R.string.practise, true to R.string.listen)
    Row(
        modifier = modifier.widthIn(max = MaxSwitchWidth).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        modes.forEach { (isListeningMode, name) ->
            ToggleButton(
                checked = isListening == isListeningMode,
                onCheckedChange = { if (it) onChange(isListeningMode) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                shapes = if (isListeningMode) {
                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                } else {
                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                },
            ) {
                Text(stringResource(name))
            }
        }
    }
}

@Composable
fun PhraseName(phrase: Phrase, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = versesName(phrase.verses), style = MaterialTheme.typography.headlineSmall)
        Text(
            text = if (phrase.phrasesInVerse > 1) {
                stringResource(R.string.phrase, phrase.number, phrase.phrasesInVerse)
            } else {
                "" // Keeps the controls below in their place
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
fun PlayerControls(
    player: PlayerState,
    onPlayOrPause: () -> Unit,
    onPreviousPhrase: () -> Unit,
    onNextPhrase: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val playIcon = if (player.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
    val playLabel = if (player.isPlaying) R.string.pause else R.string.play

    // Media buttons keep their order in languages that are written from right to left
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(
                onClick = onPreviousPhrase,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_previous),
                    contentDescription = stringResource(R.string.previous_phrase),
                )
            }
            FilledIconButton(
                onClick = onPlayOrPause,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(IconButtonDefaults.largeContainerSize()),
            ) {
                Icon(
                    painter = painterResource(playIcon),
                    contentDescription = stringResource(playLabel),
                    modifier = Modifier.size(IconButtonDefaults.largeIconSize),
                )
            }
            FilledTonalIconButton(
                onClick = onNextPhrase,
                shapes = IconButtonDefaults.shapes(),
                modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
                enabled = player.hasNextPhrase,
            ) {
                Icon(painterResource(R.drawable.ic_next), stringResource(R.string.next_phrase))
            }
        }
    }
}
