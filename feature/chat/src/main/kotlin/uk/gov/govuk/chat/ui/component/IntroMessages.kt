package uk.gov.govuk.chat.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.tooling.preview.Devices.PHONE
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import uk.gov.govuk.chat.R
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.FootnoteRegularLabelTrailingLink
import uk.gov.govuk.design.ui.component.GovUkOutlinedCard
import uk.gov.govuk.design.ui.component.MediumVerticalSpacer
import uk.gov.govuk.design.ui.component.SmallVerticalSpacer
import uk.gov.govuk.design.ui.extension.talkBackText
import uk.gov.govuk.design.ui.theme.GovUkTheme

private const val ENTER_ANIMATION_DELAY = 1000L
private const val ANIMATION_DURATION = 200

/**
 * The welcome state shown on a new chat: the welcome message, example questions and the
 * data-use (privacy notice) footer. Cleared as soon as the user sends their first question.
 *
 * [isPromptVisible] hides just the example questions and footer, e.g. while the user is typing.
 */
@Composable
internal fun IntroMessages(
    isWelcomeVisible: Boolean,
    isPromptVisible: Boolean,
    onExampleQuestionsViewed: () -> Unit,
    onExampleQuestionClicked: (String, Int) -> Unit,
    chatExampleQuestions: List<String>?,
    onPrivacyNoticeClicked: () -> Unit,
    modifier: Modifier = Modifier,
    enterDelayMillis: Long = ENTER_ANIMATION_DELAY
) {
    var hasEntered by remember { mutableStateOf(enterDelayMillis <= 0) }

    LaunchedEffect(Unit) {
        if (!hasEntered) {
            delay(enterDelayMillis)
            hasEntered = true
        }
    }

    AnimatedVisibility(
        visible = isWelcomeVisible && hasEntered,
        enter = fadeIn(
            animationSpec = tween(durationMillis = ANIMATION_DURATION),
            initialAlpha = 0f
        ) + slideInVertically(
            animationSpec = tween(durationMillis = ANIMATION_DURATION),
            initialOffsetY = { 16 }
        ),
        exit = fadeOut(animationSpec = tween(durationMillis = ANIMATION_DURATION)),
        modifier = modifier
    ) {
        Column {
            Message()

            // The example questions and footer make way for the user's own question
            AnimatedVisibility(
                visible = isPromptVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column {
                    ExampleQuestions(
                        isVisible = isPromptVisible,
                        onViewed = onExampleQuestionsViewed,
                        onClick = onExampleQuestionClicked,
                        chatExampleQuestions = chatExampleQuestions
                    )
                    MediumVerticalSpacer()
                    PrivacyNoticeFooter(onClick = onPrivacyNoticeClicked)
                }
            }
        }
    }
}

@Composable
private fun Message(
    modifier: Modifier = Modifier
) {
    val botName = stringResource(R.string.bot_header_text)
    val welcomeMessage = stringResource(R.string.bot_message, botName)

    BodyRegularLabel(
        text = welcomeMessage,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = GovUkTheme.spacing.medium)
    )
}

@Composable
private fun ExampleQuestions(
    isVisible: Boolean,
    onViewed: () -> Unit,
    onClick: (String, Int) -> Unit,
    chatExampleQuestions: List<String>?,
    modifier: Modifier = Modifier
) {
    if (chatExampleQuestions.isNullOrEmpty()) return

    var hasBeenViewed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isVisible) {
        if (isVisible && !hasBeenViewed) {
            onViewed()
            hasBeenViewed = true
        }
    }

    val prompt = stringResource(R.string.example_question_prompt)

    Column(modifier = modifier.fillMaxWidth()) {
        BodyRegularLabel(
            text = prompt,
            modifier = Modifier.clearAndSetSemantics {}
        )

        // Left aligned, with a gap on the right so the questions don't run to the edge
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = GovUkTheme.spacing.medium)
                .semantics { isTraversalGroup = true }
        ) {
            chatExampleQuestions.forEachIndexed { index, exampleQuestion ->
                SmallVerticalSpacer()
                ExampleQuestion(
                    text = exampleQuestion,
                    prompt = prompt,
                    onClick = { onClick(exampleQuestion, index) },
                    modifier = Modifier
                        .testTag("exampleQuestion_$index")
                        .semantics {
                            isTraversalGroup = true
                            traversalIndex = index.toFloat()
                        }
                )
            }
        }
    }
}

@Composable
private fun ExampleQuestion(
    text: String,
    prompt: String,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    GovUkOutlinedCard(
        onClick = { onClick(text) },
        backgroundColour = GovUkTheme.colourScheme.surfaces.cardDefault,
        borderColour = GovUkTheme.colourScheme.strokes.chatExampleQuestionCardBorder,
        shape = RoundedCornerShape(18.dp),
        padding = GovUkTheme.spacing.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        ExampleQuestionText(
            text = text,
            modifier = Modifier
                .fillMaxWidth()
                .talkBackText("$prompt $text")
        )
    }
}

@Composable
private fun ExampleQuestionText(
    text: String,
    modifier: Modifier = Modifier
) {
    // don't hyphenate words and use paragraph line breaking so questions are easier to read
    Text(
        text = text,
        color = GovUkTheme.colourScheme.textAndIcons.chatExampleQuestionText,
        style = GovUkTheme.typography.bodyRegular.copy(
            hyphens = Hyphens.None,
            lineBreak = LineBreak.Paragraph
        ),
        modifier = modifier
    )
}

@Composable
private fun PrivacyNoticeFooter(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val text = stringResource(R.string.privacy_notice_footer_text)
    val linkText = stringResource(R.string.privacy_notice_footer_link_text)
    val altText = "$text $linkText. ${stringResource(R.string.sources_open_in_text)}"

    FootnoteRegularLabelTrailingLink(
        text = text,
        linkText = linkText,
        outroText = ".",
        onClick = onClick,
        altText = altText,
        isLinkUnderlined = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("privacyNoticeFooter")
    )
}

@PreviewLightDark
@Composable
internal fun IntroMessagesPreview() {
    GovUkTheme {
        IntroMessages(
            modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.chatBackground),
            isWelcomeVisible = true,
            isPromptVisible = true,
            onExampleQuestionsViewed = {},
            onExampleQuestionClicked = { _, _ -> },
            chatExampleQuestions = listOf(
                "How do I renew my driving licence?",
                "What support can I get as a carer for my partner?",
                "What can GOV.UK Chat help me with?"
            ),
            onPrivacyNoticeClicked = {},
            enterDelayMillis = 0
        )
    }
}

@PreviewLightDark
@Composable
internal fun MessagePreview() {
    GovUkTheme {
        Message(modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.chatBackground))
    }
}

private val previewExampleQuestions = listOf(
    "How do I renew my passport?",
    "What do I need to do to register a death or a stillbirth in England?",
    "How do I get a replacement birth certificate?",
    "Can I get help with childcare costs?"
)

@Composable
private fun ExampleQuestionsPreviewContent() {
    GovUkTheme {
        ExampleQuestions(
            isVisible = true,
            onViewed = {},
            onClick = { _, _ -> },
            chatExampleQuestions = previewExampleQuestions,
            modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.chatBackground)
        )
    }
}

@PreviewLightDark
@Composable
internal fun ExampleQuestionsPreview() {
    ExampleQuestionsPreviewContent()
}

@Preview(device = "$PHONE, orientation=landscape")
@Composable
internal fun ExampleQuestionsLandscapePreview() {
    ExampleQuestionsPreviewContent()
}

@Preview(fontScale = 2f)
@Composable
internal fun ExampleQuestionsLargeFontPreview() {
    ExampleQuestionsPreviewContent()
}
