package uk.gov.govuk.chat.ui.component

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import uk.gov.govuk.chat.R
import uk.gov.govuk.design.ui.component.Title2BoldLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme

private const val ANIMATION_DURATION = 200
private val WELCOME_CIRCLES_HEIGHT = 48.dp

// The animation's canvas is 945 x 690
private const val WELCOME_CIRCLES_ASPECT_RATIO = 945f / 690f

/**
 * The chat screen's header. The welcome state shows the coloured circles in place of the title,
 * which replaces them once the user sends their first question.
 *
 * Both are the screen's heading, so TalkBack users land on "GOV.UK Chat" either way.
 */
@Composable
internal fun ChatHeader(
    isWelcomeVisible: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val headerText = stringResource(R.string.bot_header_text)

    Crossfade(
        targetState = isWelcomeVisible,
        animationSpec = tween(durationMillis = ANIMATION_DURATION),
        modifier = modifier.fillMaxWidth(),
        label = "chatHeader"
    ) { showCircles ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = GovUkTheme.spacing.medium)
        ) {
            if (showCircles) {
                WelcomeCircles(
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        .focusable()
                        .semantics {
                            heading()
                            contentDescription = headerText
                        }
                )
            } else {
                Title2BoldLabel(
                    text = headerText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .focusable()
                        .semantics { heading() },
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun WelcomeCircles(
    modifier: Modifier = Modifier
) {
    // Lottie loads compositions asynchronously, which previews and screenshot tests don't wait for,
    // so load it synchronously there and show the final, paused frame
    if (LocalInspectionMode.current) {
        val context = LocalContext.current
        val composition = remember {
            LottieCompositionFactory.fromRawResSync(context, R.raw.chat_header_animation).value
        }
        LottieAnimation(
            composition = composition,
            progress = { 1f },
            modifier = modifier.welcomeCirclesSize()
        )
        return
    }

    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.chat_header_animation)
    )

    // Plays once, then stays paused on the final frame
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = true
    )

    LottieAnimation(
        composition = composition,
        progress = { progress },
        modifier = modifier.welcomeCirclesSize()
    )
}

private fun Modifier.welcomeCirclesSize() = this
    .height(WELCOME_CIRCLES_HEIGHT)
    .aspectRatio(WELCOME_CIRCLES_ASPECT_RATIO)

@PreviewLightDark
@Composable
internal fun ChatHeaderWelcomePreview() {
    GovUkTheme {
        ChatHeader(
            isWelcomeVisible = true,
            focusRequester = FocusRequester(),
            modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.chatBackground)
        )
    }
}

@PreviewLightDark
@Composable
internal fun ChatHeaderConversationPreview() {
    GovUkTheme {
        ChatHeader(
            isWelcomeVisible = false,
            focusRequester = FocusRequester(),
            modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.chatBackground)
        )
    }
}
