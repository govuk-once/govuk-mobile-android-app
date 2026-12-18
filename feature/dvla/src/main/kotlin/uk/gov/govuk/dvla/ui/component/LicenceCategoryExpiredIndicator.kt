package uk.gov.govuk.dvla.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.ui.component.BodyBoldLabel
import uk.gov.govuk.design.ui.component.CalloutRegularLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme

@Composable
internal fun LicenceCategoryExpiredIndicator(
    text: String,
    style: ExpiredIndicatorStyle,
    modifier: Modifier = Modifier,
    contentColour: Color = GovUkTheme.colourScheme.textAndIcons.primary,
    dotColour: Color = GovUkTheme.colourScheme.surfaces.statusIndicatorExpired
) {
    Row(modifier = modifier) {
        Box(
            modifier = Modifier
                .alignBy { it.measuredHeight }
                .size(12.dp)
                .background(dotColour, CircleShape)
        )
        Spacer(Modifier.width(6.dp))

        val labelModifier = Modifier.alignByBaseline()
        when (style) {
            ExpiredIndicatorStyle.DETAIL -> BodyBoldLabel(text = text, color = contentColour, modifier = labelModifier)
            ExpiredIndicatorStyle.CATEGORIES_LIST ->
                CalloutRegularLabel(text = text, color = contentColour, modifier = labelModifier)
        }
    }
}

internal enum class ExpiredIndicatorStyle {
    DETAIL, // BodyBoldLabel (detail screen)
    CATEGORIES_LIST // CalloutRegularLabel (categories screen)
}
