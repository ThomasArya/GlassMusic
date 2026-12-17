package com.music.bitchord.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.ic_google_g
import com.music.bitchord.ui.icons.BitChordIcons
import org.jetbrains.compose.resources.painterResource

/**
 * A warm, quiet welcome. Deliberately flat and typographic: no gradient mesh
 * or rainbow glow that dates quickly. Each step is one clear idea — what the
 * app is, what to call you, and how to bring an account — with the same ink,
 * paper and terracotta palette throughout.
 */
private val Ink = Color(0xFFF4EDE1)
private val Muted = Color(0xFFA79D8E)
private val Faint = Color(0xFF6F675C)
private val Paper = Color(0xFF13110E)
private val Surface = Color(0xFF1E1A16)
private val Line = Color(0xFF2E2923)
private val Accent = Color(0xFFD9794E)
private val OnAccent = Color(0xFF17120E)

@Composable
fun OnboardingScreen(
    signedIn: Boolean,
    initialName: String,
    /** Saves the party name. Called on Next, before the second page. */
    onNameChosen: (String) -> Unit,
    /** Opens the Google sign-in. The caller finishes onboarding once it lands. */
    onSignIn: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_WELCOME) }
    var name by rememberSaveable { mutableStateOf(initialName) }
    val focusManager = LocalFocusManager.current

    BackHandler(enabled = page > PAGE_WELCOME) {
        page = (page - 1).coerceAtLeast(PAGE_WELCOME)
    }
    // "Sign in with Google" goes through the app's own sign-in WebView, raised
    // over this page; the account landing is what ends the welcome.
    LaunchedEffect(signedIn, page) {
        if (signedIn && page == PAGE_CONNECT) onFinish()
    }

    Box(
        modifier
            .fillMaxSize()
            .background(Paper)
            .pointerInput(Unit) { detectTapGestures { focusManager.clearFocus() } },
    ) {
        WelcomeBackdrop()

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .systemBarsPadding()
                    .imePadding()
                    .padding(horizontal = 24.dp),
            ) {
                WelcomeHeader(page)
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val forward = targetState > initialState
                        val slide = tween<IntOffset>(380)
                        val enter = slideInHorizontally(slide) { if (forward) it / 5 else -it / 5 } +
                            fadeIn(tween(280))
                        val exit = slideOutHorizontally(tween(260)) { if (forward) -it / 7 else it / 7 } +
                            fadeOut(tween(160))
                        enter togetherWith exit
                    },
                    label = "welcomePage",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { shown ->
                    when (shown) {
                        PAGE_WELCOME -> WelcomePage(
                            onNext = {
                                focusManager.clearFocus()
                                page = PAGE_NAME
                            },
                        )
                        PAGE_NAME -> NamePage(
                            name = name,
                            onNameChange = { name = it.take(NAME_LIMIT) },
                            onBack = { page = PAGE_WELCOME },
                            onNext = next@{
                                val chosen = name.trim()
                                if (chosen.isEmpty()) return@next
                                focusManager.clearFocus()
                                onNameChosen(chosen)
                                if (signedIn) onFinish() else page = PAGE_CONNECT
                            },
                        )
                        else -> ConnectPage(
                            onBack = { page = PAGE_NAME },
                            onSignIn = onSignIn,
                            onSkip = onFinish,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Concentric vinyl grooves sit off the top-right corner — geometry instead of
 * a gradient, drawn in one hairline weight so the type stays the hero.
 */
@Composable
private fun WelcomeBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        val center = Offset(size.width * 0.88f, size.height * 0.14f)
        val base = size.minDimension * 0.52f
        val hairline = 1.dp.toPx()
        for (i in 0 until 8) {
            val radius = base * (0.34f + i * 0.095f)
            drawCircle(
                color = Line.copy(alpha = if (i % 3 == 0) 0.72f else 0.42f),
                radius = radius,
                center = center,
                style = Stroke(width = hairline),
            )
        }
        drawCircle(color = Accent.copy(alpha = 0.85f), radius = 4.dp.toPx(), center = center)
    }
}

@Composable
private fun WelcomeHeader(page: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(color = Accent, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            fontSize = 17.sp,
            fontWeight = FontWeight.W700,
            letterSpacing = (-0.2).sp,
            color = Ink,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "0${page + 1} / 03",
            style = MaterialTheme.typography.labelMedium,
            fontSize = 11.sp,
            fontWeight = FontWeight.W600,
            letterSpacing = 1.4.sp,
            color = Faint,
        )
    }
}

/** Five bars: a simple waveform that also reads as a quiet "play" mark. */
@Composable
private fun BrandMark(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val weights = listOf(0.42f, 0.74f, 1f, 0.62f, 0.34f)
        val gap = size.width * 0.11f
        val barWidth = (size.width - gap * (weights.size - 1)) / weights.size
        weights.forEachIndexed { index, weight ->
            val barHeight = size.height * weight
            val left = index * (barWidth + gap)
            drawRoundRect(
                color = color,
                topLeft = Offset(left, (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun WelcomePage(onNext: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(30.dp))
        Overline(stringResource(R.string.welcome_step))
        Spacer(Modifier.height(14.dp))
        WelcomeTitle(stringResource(R.string.welcome_title))
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.welcome_body),
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = Muted,
        )
        Spacer(Modifier.height(26.dp))

        FeatureRow(
            number = "01",
            title = stringResource(R.string.welcome_feature_1_title),
            body = stringResource(R.string.welcome_feature_1_body),
        )
        Rule()
        FeatureRow(
            number = "02",
            title = stringResource(R.string.welcome_feature_2_title),
            body = stringResource(R.string.welcome_feature_2_body),
        )
        Rule()
        FeatureRow(
            number = "03",
            title = stringResource(R.string.welcome_feature_3_title),
            body = stringResource(R.string.welcome_feature_3_body),
        )

        Spacer(Modifier.height(32.dp))
        PrimaryButton(
            label = stringResource(R.string.welcome_start),
            onClick = onNext,
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NamePage(
    name: String,
    onNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(10.dp))
        BackLink(onBack)
        Spacer(Modifier.height(24.dp))
        Overline(stringResource(R.string.welcome_step_name))
        Spacer(Modifier.height(12.dp))
        WelcomeTitle(stringResource(R.string.onboarding_name_prompt), fontSize = 38, lineHeight = 42)
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.onboarding_name_footer),
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = Muted,
        )
        Spacer(Modifier.height(28.dp))
        NameField(value = name, onValueChange = onNameChange, onDone = onNext)
        Spacer(Modifier.height(32.dp))
        PrimaryButton(
            label = stringResource(R.string.onboarding_next),
            onClick = onNext,
            enabled = name.isNotBlank(),
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ConnectPage(
    onBack: () -> Unit,
    onSignIn: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.height(10.dp))
        BackLink(onBack)
        Spacer(Modifier.height(24.dp))
        Overline(stringResource(R.string.welcome_step_connect))
        Spacer(Modifier.height(12.dp))
        WelcomeTitle(stringResource(R.string.onboarding_connect_title), fontSize = 36, lineHeight = 40)
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.onboarding_connect_body),
            style = MaterialTheme.typography.bodyLarge,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            color = Muted,
        )
        Spacer(Modifier.height(32.dp))
        PrimaryButton(
            label = stringResource(R.string.onboarding_sign_in_google),
            onClick = onSignIn,
            leading = {
                Image(
                    painter = painterResource(Res.drawable.ic_google_g),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        SecondaryButton(
            label = stringResource(R.string.onboarding_skip_sign_in),
            onClick = onSkip,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.onboarding_connect_footer),
            style = MaterialTheme.typography.bodyMedium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = Faint,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Overline(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontSize = 11.sp,
        fontWeight = FontWeight.W700,
        letterSpacing = 2.2.sp,
        color = Accent,
    )
}

@Composable
private fun WelcomeTitle(text: String, fontSize: Int = 42, lineHeight: Int = 46) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge.copy(
            fontSize = fontSize.sp,
            lineHeight = lineHeight.sp,
            letterSpacing = (-1.3).sp,
        ),
        fontWeight = FontWeight.W800,
        color = Ink,
    )
}

@Composable
private fun Rule() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Line.copy(alpha = 0.8f)),
    )
}

@Composable
private fun FeatureRow(number: String, title: String, body: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 11.sp,
            fontWeight = FontWeight.W700,
            letterSpacing = 1.2.sp,
            color = Accent,
            modifier = Modifier.width(34.dp).padding(top = 3.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontSize = 15.sp,
                fontWeight = FontWeight.W600,
                color = Ink,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = Muted,
            )
        }
    }
}

@Composable
private fun NameField(value: String, onValueChange: (String) -> Unit, onDone: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val style = MaterialTheme.typography.titleLarge.copy(
        fontSize = 20.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
        fontWeight = FontWeight.W600,
        color = Ink,
    )
    Box(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(shape)
            .background(Surface)
            .border(BorderStroke(1.dp, Line), shape)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = stringResource(R.string.onboarding_name_hint),
                style = style,
                color = Faint,
                maxLines = 1,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            keyboardActions = KeyboardActions(onNext = { onDone() }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    ActionButton(
        label = label,
        onClick = onClick,
        enabled = enabled,
        background = Accent,
        foreground = OnAccent,
        border = null,
        leading = leading,
    )
}

@Composable
private fun SecondaryButton(label: String, onClick: () -> Unit) {
    ActionButton(
        label = label,
        onClick = onClick,
        enabled = true,
        background = Color.Transparent,
        foreground = Ink,
        border = BorderStroke(1.dp, Line),
        leading = null,
    )
}

@Composable
private fun ActionButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    background: Color,
    foreground: Color,
    border: BorderStroke?,
    leading: (@Composable () -> Unit)?,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.975f else 1f, spring(stiffness = 900f), label = "buttonScale")
    val alpha by animateFloatAsState(if (enabled) 1f else 0.42f, tween(180), label = "buttonAlpha")
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(shape)
            .background(background, shape)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontSize = 16.sp,
            fontWeight = FontWeight.W700,
            letterSpacing = 0.1.sp,
            color = foreground,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun BackLink(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = BitChordIcons.ChevronRight,
            contentDescription = null,
            tint = Muted,
            modifier = Modifier
                .size(16.dp)
                .graphicsLayer { scaleX = -1f },
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.onboarding_back),
            style = MaterialTheme.typography.labelMedium,
            fontSize = 13.sp,
            fontWeight = FontWeight.W600,
            color = Muted,
        )
    }
}

private const val PAGE_WELCOME = 0
private const val PAGE_NAME = 1
private const val PAGE_CONNECT = 2

/** Long enough for a full name; the party server keeps the first 80. */
private const val NAME_LIMIT = 40
