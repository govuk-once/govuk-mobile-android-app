package uk.gov.govuk.chat.ui.component

import android.content.res.Configuration.UI_MODE_NIGHT_NO
import android.content.res.Configuration.UI_MODE_NIGHT_YES
import android.content.res.Configuration.UI_MODE_TYPE_NORMAL
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import uk.gov.govuk.chat.EarlierQuestions
import uk.gov.govuk.chat.R
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme

internal const val EARLIER_QUESTIONS_LOADING_TAG = "earlierQuestionsLoading"
internal const val EARLIER_QUESTIONS_END_TAG = "earlierQuestionsEnd"
internal const val EARLIER_QUESTIONS_ANNOUNCEMENT_TAG = "earlierQuestionsAnnouncement"

// Long enough for the live region to be seen by TalkBack before it's removed, as for an answer received
private const val ANNOUNCEMENT_DURATION_MILLIS = 1000L

/**
 * What's announced to TalkBack, once, as earlier questions load.
 */
internal enum class EarlierQuestionsAnnouncement {
    Loading,
    Loaded,
    End,
    LoadedAndEnd
}

/**
 * Shown between the header and the oldest loaded question, says when earlier questions are loading and
 * when there are none left.
 *
 * Nothing is shown when a load fails, as the error (AC4 on GOVUKAPP-4563) is on hold.
 */
@Composable
internal fun EarlierQuestionsStatus(
    earlierQuestions: EarlierQuestions,
    modifier: Modifier = Modifier
) {
    when (earlierQuestions) {
        is EarlierQuestions.Loading -> {
            val loadingText = stringResource(R.string.earlier_questions_loading)
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(bottom = GovUkTheme.spacing.medium),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .size(36.dp)
                        .testTag(EARLIER_QUESTIONS_LOADING_TAG)
                        .semantics { contentDescription = loadingText },
                    color = GovUkTheme.colourScheme.surfaces.primary
                )
            }
        }

        is EarlierQuestions.End -> BodyRegularLabel(
            text = stringResource(R.string.earlier_questions_end),
            color = GovUkTheme.colourScheme.textAndIcons.secondary,
            textAlign = TextAlign.Center,
            modifier = modifier
                .fillMaxWidth()
                .padding(bottom = GovUkTheme.spacing.medium)
                .testTag(EARLIER_QUESTIONS_END_TAG)
        )

        else -> { /* Nothing to show */ }
    }
}

/**
 * Politely announces the [announcement] to TalkBack, then calls [onAnnounced] so it isn't announced again.
 *
 * Kept outside the chat list, as the status it announces is usually scrolled out of view (and so not
 * composed) by the time earlier questions are added above what the user is reading. Has no content once
 * announced, so TalkBack can't move to it afterwards.
 */
@Composable
internal fun EarlierQuestionsAnnouncer(
    announcement: EarlierQuestionsAnnouncement?,
    onAnnounced: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnAnnounced by rememberUpdatedState(onAnnounced)
    LaunchedEffect(announcement) {
        if (announcement != null) {
            delay(ANNOUNCEMENT_DURATION_MILLIS)
            currentOnAnnounced()
        }
    }

    val loadingText = stringResource(R.string.earlier_questions_loading)
    val loadedText = stringResource(R.string.earlier_questions_loaded)
    val endText = stringResource(R.string.earlier_questions_end)
    val text = when (announcement) {
        EarlierQuestionsAnnouncement.Loading -> loadingText
        EarlierQuestionsAnnouncement.Loaded -> loadedText
        EarlierQuestionsAnnouncement.End -> endText
        EarlierQuestionsAnnouncement.LoadedAndEnd -> "$loadedText. $endText"
        null -> null
    }

    Box(
        modifier = modifier
            .size(1.dp)
            .then(
                if (text != null) {
                    Modifier
                        .testTag(EARLIER_QUESTIONS_ANNOUNCEMENT_TAG)
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = text
                        }
                } else {
                    Modifier
                }
            )
    )
}

/**
 * Light and dark previews at the largest font size.
 */
@Preview(name = "LightLargeFont", fontScale = 2f, uiMode = UI_MODE_NIGHT_NO or UI_MODE_TYPE_NORMAL)
@Preview(name = "DarkLargeFont", fontScale = 2f, uiMode = UI_MODE_NIGHT_YES or UI_MODE_TYPE_NORMAL)
internal annotation class LargeFontPreviews

@Composable
private fun EarlierQuestionsStatusPreview(
    earlierQuestions: EarlierQuestions
) {
    GovUkTheme {
        EarlierQuestionsStatus(
            earlierQuestions = earlierQuestions,
            modifier = Modifier
                .background(GovUkTheme.colourScheme.surfaces.chatBackground)
                .padding(top = GovUkTheme.spacing.medium)
        )
    }
}

@PreviewLightDark
@LargeFontPreviews
@Composable
internal fun EarlierQuestionsLoadingPreview() {
    EarlierQuestionsStatusPreview(
        EarlierQuestions.Loading(conversationId = "", url = "", pagesLoaded = 1)
    )
}

@PreviewLightDark
@LargeFontPreviews
@Composable
internal fun EarlierQuestionsEndPreview() {
    EarlierQuestionsStatusPreview(EarlierQuestions.End(pagesLoaded = 1))
}
