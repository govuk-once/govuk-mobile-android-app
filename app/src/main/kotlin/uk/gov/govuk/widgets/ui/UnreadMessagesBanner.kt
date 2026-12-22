package uk.gov.govuk.widgets.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.R
import uk.gov.govuk.design.ui.component.BodyBoldLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme

@Composable
internal fun UnreadMessagesBanner(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        // Card(onClick) gives TalkBack no role, so say it's a button (as iOS does)
        modifier = modifier.semantics { role = Role.Button },
        onClick = onClick,
        shape = RoundedCornerShape(GovUkTheme.numbers.cornerAndroidList),
        colors = CardDefaults.cardColors(
            containerColor = GovUkTheme.colourScheme.surfaces.cardDefault
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(GovUkTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.padding(end = GovUkTheme.spacing.medium)) {
                UnreadMessagesIcon(GovUkTheme.colourScheme.surfaces.cardDefault)
            }
            BodyBoldLabel(
                text = pluralStringResource(R.plurals.unread_messages_banner_title, count, count),
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(uk.gov.govuk.design.R.drawable.ic_arrow),
                contentDescription = null,
                tint = GovUkTheme.colourScheme.textAndIcons.iconTertiary,
                modifier = Modifier.padding(start = GovUkTheme.spacing.small)
            )
        }
    }
}

@Composable
private fun UnreadMessagesIcon(
    ringColour: Color,
    modifier: Modifier = Modifier
) {
    val dotColour = GovUkTheme.colourScheme.surfaces.msgUnread
    Icon(
        imageVector = Icons.Outlined.Inbox,
        contentDescription = null, // the banner text says it
        tint = GovUkTheme.colourScheme.textAndIcons.primary,
        modifier = modifier
            .size(24.dp)
            .drawWithContent {
                drawContent()
                val centre = Offset(18.dp.toPx(), 4.dp.toPx())
                drawCircle(ringColour, radius = 5.dp.toPx(), center = centre)
                drawCircle(dotColour, radius = 3.dp.toPx(), center = centre)
            }
    )
}

@PreviewLightDark
@Composable
internal fun UnreadMessagesBannerSinglePreview() {
    GovUkTheme {
        UnreadMessagesBanner(count = 1, onClick = {})
    }
}

@PreviewLightDark
@Composable
internal fun UnreadMessagesBannerPluralPreview() {
    GovUkTheme {
        UnreadMessagesBanner(count = 5, onClick = {})
    }
}
