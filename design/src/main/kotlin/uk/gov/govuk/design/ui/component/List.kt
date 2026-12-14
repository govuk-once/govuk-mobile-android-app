package uk.gov.govuk.design.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults.textButtonColors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.R
import uk.gov.govuk.design.ui.extension.talkBackText
import uk.gov.govuk.design.ui.extension.withAltText
import uk.gov.govuk.design.ui.model.AccessibleString
import uk.gov.govuk.design.ui.model.ExternalLinkListItemStyle
import uk.gov.govuk.design.ui.model.IconListItemStyle
import uk.gov.govuk.design.ui.model.InternalLinkListItemStyle
import uk.gov.govuk.design.ui.model.ListItemColours
import uk.gov.govuk.design.ui.model.StatusListItemIconStyle
import uk.gov.govuk.design.ui.theme.GovUkTheme

@Composable
private fun LinkListItemTrailingButton(
    @DrawableRes icon: Int,
    altText: String,
    onClick: () -> Unit,
    defaultIconTint: Color,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val (containerColor, iconColor) = if (isFocused) {
        GovUkTheme.colourScheme.surfaces.focused to GovUkTheme.colourScheme.textAndIcons.focused
    } else {
        Color.Transparent to defaultIconTint
    }

    TextButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier.semantics { contentDescription = altText },
        colors = textButtonColors(containerColor = containerColor),
        contentPadding = PaddingValues(start = GovUkTheme.spacing.extraLarge)
    ) {
        Icon(painter = painterResource(icon), contentDescription = null, tint = iconColor)
    }
}

@Composable
fun InternalLinkListItem(
    title: AccessibleString,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    description: String? = null,
    isFirst: Boolean = true,
    isLast: Boolean = true,
    background: Color = GovUkTheme.colourScheme.surfaces.list,
    style: InternalLinkListItemStyle = InternalLinkListItemStyle.Default
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colours = resolveListItemColours(isFocused = isFocused, isClickable = onClick != null)

    CardListItem(
        modifier = modifier.semantics(mergeDescendants = true) { },
        onClick = onClick,
        interactionSource = interactionSource,
        isFirst = isFirst,
        isLast = isLast,
        background = if (isFocused && onClick != null) colours.background else background
    ) {
        Row(
            modifier = Modifier.padding(all = GovUkTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                BodyRegularLabel(
                    text = title.displayText,
                    color = colours.content,
                    modifier = Modifier.withAltText(title.altText)
                )
                description?.let { description ->
                    ExtraSmallVerticalSpacer()
                    SubheadlineRegularLabel(
                        text = description,
                        color = colours.contentSecondary
                    )
                }
            }

            MediumHorizontalSpacer()

            when (style) {
                is InternalLinkListItemStyle.Status -> {
                    BodyRegularLabel(
                        text = style.status,
                        color = colours.contentTertiary
                    )
                }

                is InternalLinkListItemStyle.Info -> {
                    BodyRegularLabel(
                        text = style.info.displayText,
                        modifier = Modifier
                            .clearAndSetSemantics {
                                /* Override semantics so we can set alt text to
                                an empty string without the text then being read */
                                style.info.altText?.let { altText ->
                                    contentDescription = altText
                                } ?: run {
                                    contentDescription = style.info.displayText
                                }
                            }
                    )
                }

                is InternalLinkListItemStyle.Button -> {
                    LinkListItemTrailingButton(
                        icon = style.icon,
                        altText = style.altText,
                        onClick = style.onClick,
                        defaultIconTint = colours.contentSecondary,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                is InternalLinkListItemStyle.ShortButton -> {
                    IconButton(
                        onClick = style.onClick,
                        modifier = Modifier
                            .size(24.dp)
                            .semantics { contentDescription = style.altText }
                    ) {
                        Icon(
                            painter = painterResource(style.icon),
                            contentDescription = null,
                            tint = colours.contentSecondary
                        )
                    }
                }
                is InternalLinkListItemStyle.TrailingIcon -> {
                    Icon(
                        painter = painterResource(style.icon),
                        contentDescription = null,
                        tint = colours.contentTertiary
                    )
                }
                InternalLinkListItemStyle.Simple -> { /* No icon, else branch kept for compatibility */ }
                else -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow),
                        contentDescription = null,
                        tint = colours.contentTertiary
                    )
                }
            }
        }
    }
}

@Composable
fun ExternalLinkListItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    isFirst: Boolean = true,
    isLast: Boolean = true,
    background: Color = GovUkTheme.colourScheme.surfaces.list,
    style: ExternalLinkListItemStyle = ExternalLinkListItemStyle.Default
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colours = resolveListItemColours(isFocused = isFocused, isClickable = true)

    CardListItem(
        modifier = modifier,
        onClick = onClick,
        interactionSource = interactionSource,
        background = if (isFocused) colours.background else background,
        isFirst = isFirst,
        isLast = isLast
    ) {
        val opensInWebBrowser = stringResource(R.string.opens_in_web_browser)
        Row(
            modifier = Modifier
                .padding(all = GovUkTheme.spacing.medium)
                .fillMaxWidth()
                .talkBackText(title, description, opensInWebBrowser)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                BodyRegularLabel(
                    text = title,
                    color = colours.link
                )

                description?.let { description ->
                    ExtraSmallVerticalSpacer()

                    SubheadlineRegularLabel(
                        text = description,
                        color = colours.contentSecondary
                    )
                }
            }

            when (style) {
                is ExternalLinkListItemStyle.Icon -> {
                    Icon(
                        painter = painterResource(R.drawable.ic_external_link),
                        contentDescription = null,
                        tint = colours.link
                    )
                }

                is ExternalLinkListItemStyle.Button -> {
                    LinkListItemTrailingButton(
                        icon = style.icon,
                        altText = style.altText,
                        onClick = style.onClick,
                        defaultIconTint = colours.contentSecondary,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
                else -> { /* Do nothing */ }
            }
        }
    }
}

@Composable
fun ToggleListItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isFirst: Boolean = true,
    isLast: Boolean = true,
    backgroundOverride: Color? = null,
    enabled: Boolean = true
) {
    val status = stringResource(if (checked) R.string.on_button else R.string.off_button)
    val altText = "$title, $status"

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val colours = resolveListItemColours(isFocused = isFocused, isClickable = true)

    CardListItem(
        modifier = modifier,
        background = backgroundOverride ?: colours.background,
        isFirst = isFirst,
        isLast = isLast
    ) {
        Row(
            modifier = Modifier
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    onClick = { onCheckedChange(!checked) },
                    onClickLabel = stringResource(R.string.action_toggle)
                )
                .padding(horizontal = GovUkTheme.spacing.medium)
                .padding(vertical = GovUkTheme.spacing.small)
                .semantics(mergeDescendants = true) {
                    contentDescription = altText
                    role = Role.Switch
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            BodyRegularLabel(
                text = title,
                color = colours.content,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { }
            )

            MediumHorizontalSpacer()

            ToggleSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                testDescription = title,
                enabled = enabled,
                modifier = Modifier
                    .clearAndSetSemantics { }
                    .focusProperties { canFocus = false }
            )
        }
    }
}

@Composable
fun IconListItem(
    title: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: IconListItemStyle = IconListItemStyle.Regular,
    isFirst: Boolean = true,
    isLast: Boolean = true,
    altText: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val colours = resolveListItemColours(isFocused = isFocused, isClickable = true)

    CardListItem(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        interactionSource = interactionSource,
        background = colours.background,
        isFirst = isFirst,
        isLast = isLast,
        drawDivider = false
    ) {
        Box(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(all = GovUkTheme.spacing.medium)
                    .semantics {
                        altText?.let {
                            contentDescription = it
                        }
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                val iconConfig = when (style) {
                    IconListItemStyle.Regular ->
                        Pair(
                            GovUkTheme.colourScheme.textAndIcons.iconSurroundSecondary,
                            GovUkTheme.colourScheme.textAndIcons.iconSecondary
                        )
                    IconListItemStyle.Bold ->
                        Pair(
                            GovUkTheme.colourScheme.textAndIcons.iconSurroundPrimary,
                            GovUkTheme.colourScheme.textAndIcons.iconPrimary
                        )
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            color = iconConfig.first,
                            shape = CircleShape
                        )
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = iconConfig.second
                    )
                }

                MediumHorizontalSpacer()

                when (style) {
                    IconListItemStyle.Regular -> {
                        BodyRegularLabel(
                            text = title,
                            modifier = Modifier.weight(1f),
                            color = colours.linkPrimary
                        )
                    }
                    IconListItemStyle.Bold -> {
                        BodyBoldLabel(
                            text = title,
                            modifier = Modifier.weight(1f),
                            color = colours.content
                        )

                        MediumHorizontalSpacer()

                        Icon(
                            painter = painterResource(R.drawable.ic_arrow),
                            contentDescription = null,
                            tint = colours.contentTertiary
                        )
                    }
                }
            }
        }

        if (!isLast) {
            ListDivider(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 72.dp)
                    .padding(end = GovUkTheme.spacing.medium)
            )
        }
    }
}

@Composable
fun StatusListItem(
    modifier: Modifier = Modifier,
    title: AccessibleString? = null,
    description: AccessibleString,
    iconStyle: StatusListItemIconStyle?,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    drawDivider: Boolean = true,
    background: Color = GovUkTheme.colourScheme.surfaces.list,
    footerContent: @Composable (() -> Unit)? = null
) {
    CardListItem(
        modifier = modifier,
        isFirst = isFirst,
        isLast = isLast,
        drawDivider = drawDivider,
        background = background
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = GovUkTheme.spacing.medium,
                    vertical = GovUkTheme.spacing.large
                )
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    title?.let {
                        Title3BoldLabel(
                            text = it.displayText,
                            modifier = Modifier
                                .semantics { heading() }
                                .withAltText(it.altText)
                        )

                        SmallVerticalSpacer()
                    }

                    BodyRegularLabel(
                        text = description.displayText,
                        modifier = Modifier.withAltText(description.altText)
                    )
                }

                MediumHorizontalSpacer()

                iconStyle?.let {
                    val (icon, tint) = when (it) {
                        StatusListItemIconStyle.Success -> Pair(
                            painterResource(R.drawable.ic_check_round),
                            GovUkTheme.colourScheme.surfaces.buttonPrimary
                        )

                        StatusListItemIconStyle.Warning -> Pair(
                            rememberVectorPainter(Icons.Filled.Warning),
                            GovUkTheme.colourScheme.textAndIcons.primary
                        )
                    }

                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = icon,
                            contentDescription = null, // decorative icon
                            tint = tint
                        )
                    }
                }
            }
            footerContent?.invoke()
        }
    }
}

@Composable
fun AddressListItem(
    name: AccessibleString,
    address: AccessibleString,
    modifier: Modifier = Modifier,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    background: Color = GovUkTheme.colourScheme.surfaces.list
) {
    CardListItem(
        modifier = modifier,
        isFirst = isFirst,
        isLast = isLast,
        drawDivider = true,
        background = background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = GovUkTheme.spacing.medium,
                    vertical = GovUkTheme.spacing.large
                )
        ) {
            BodyBoldLabel(
                text = name.displayText,
                modifier = Modifier.withAltText(name.altText),
                color = GovUkTheme.colourScheme.textAndIcons.primary
            )

            SmallVerticalSpacer()

            BodyRegularLabel(
                text = address.displayText,
                modifier = Modifier.withAltText(address.altText),
                color = GovUkTheme.colourScheme.textAndIcons.primary
            )
        }
    }
}

@Composable
fun CardListItem(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    isFirst: Boolean = true,
    isLast: Boolean = true,
    drawDivider: Boolean = true,
    background: Color = GovUkTheme.colourScheme.surfaces.list,
    content: @Composable () -> Unit
) {
    val cornerRadius = 12.dp
    Column(
        modifier = modifier
            .clip(
                RoundedCornerShape(
                    topStart = if (isFirst) cornerRadius else 0.dp,
                    topEnd = if (isFirst) cornerRadius else 0.dp,
                    bottomStart = if (isLast) cornerRadius else 0.dp,
                    bottomEnd = if (isLast) cornerRadius else 0.dp
                )
            )
            .background(background)
            .then(
                onClick?.let {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = it
                    )
                } ?: Modifier
            )
    ) {
        content()

        if (!isLast && drawDivider) {
            ListDivider(Modifier.padding(horizontal = GovUkTheme.spacing.medium))
        }
    }
}

@Composable
fun CountdownBarListItem(
    topText: AccessibleString,
    percentage: Float,
    bottomText: AccessibleString,
    modifier: Modifier = Modifier,
    title: AccessibleString? = null,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    background: Color = GovUkTheme.colourScheme.surfaces.list,
    footerContent: @Composable (() -> Unit)? = null
) {
    CardListItem(
        modifier = modifier,
        isFirst = isFirst,
        isLast = isLast,
        drawDivider = true,
        background = background
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = GovUkTheme.spacing.medium)
        ) {
            MediumVerticalSpacer()

            title?.let { title ->
                Title3BoldLabel(
                    text = title.displayText,
                    modifier = Modifier
                        .semantics { heading() }
                        .withAltText(title.altText)
                )

                SmallVerticalSpacer()
            }

            BodyRegularLabel(
                text = topText.displayText,
                modifier = Modifier.withAltText(topText.altText)
            )

            SmallVerticalSpacer()

            CountdownBar(percentage = percentage)

            SmallVerticalSpacer()

            CalloutRegularLabel(
                text = bottomText.displayText,
                modifier = Modifier.withAltText(bottomText.altText)
            )
            footerContent?.invoke()

            MediumVerticalSpacer()
        }
    }
}

sealed class CountListState {
    enum class IndicatorState {
        DIM,
        FULL
    }
    data object Loading : CountListState()
    data class Idle(
        val count: Int,
        val indicatorState: IndicatorState
    ) : CountListState()
}

@Composable
fun CountListItem(
    modifier: Modifier = Modifier,
    title: String,
    state: CountListState,
    onClick: (() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isClickable = onClick != null && state != CountListState.Loading

    val colours = resolveListItemColours(isFocused = isFocused, isClickable = isClickable)

    CardListItem(
        modifier = modifier,
        onClick = if (isClickable) onClick else null,
        interactionSource = interactionSource,
        background = colours.background
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            BodyRegularLabel(
                text = title,
                color = colours.content,
                modifier = Modifier
                    .padding(0.dp, 16.dp, 8.dp, 16.dp)
                    .weight(1f)
            )

            when (state) {
                is CountListState.Idle -> {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when (state.indicatorState) {
                                    CountListState.IndicatorState.DIM -> GovUkTheme.colourScheme.surfaces.msgRead
                                    CountListState.IndicatorState.FULL -> GovUkTheme.colourScheme.surfaces.msgUnread
                                }
                            )
                    )

                    BodyRegularLabel(
                        text = "${state.count}",
                        color = colours.contentTertiary,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }

                is CountListState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(16.dp),
                        color = GovUkTheme.colourScheme.surfaces.primary,
                        strokeWidth = 2.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun resolveListItemColours(
    isFocused: Boolean,
    isClickable: Boolean
): ListItemColours = if (isFocused && isClickable) {
    val focusedTextColour = GovUkTheme.colourScheme.textAndIcons.focused

    ListItemColours(
        background = GovUkTheme.colourScheme.surfaces.focused,
        content = focusedTextColour,
        contentSecondary = focusedTextColour,
        contentTertiary = focusedTextColour,
        link = focusedTextColour,
        linkPrimary = focusedTextColour
    )
} else {
    ListItemColours(
        background = GovUkTheme.colourScheme.surfaces.list,
        content = GovUkTheme.colourScheme.textAndIcons.primary,
        contentSecondary = GovUkTheme.colourScheme.textAndIcons.secondary,
        contentTertiary = GovUkTheme.colourScheme.textAndIcons.iconTertiary,
        link = GovUkTheme.colourScheme.textAndIcons.link,
        linkPrimary = GovUkTheme.colourScheme.textAndIcons.linkPrimary
    )
}

@Preview
@Composable
private fun InternalLinkListItemPreview() {
    GovUkTheme {
        InternalLinkListItem(AccessibleString("Title"))
    }
}

@Preview
@Composable
private fun InternalLinkListItemDescriptionPreview() {
    GovUkTheme {
        InternalLinkListItem(AccessibleString("Title"), description = "Description")
    }
}

@Preview
@Composable
private fun InternalLinkListItemStatusPreview() {
    GovUkTheme {
        InternalLinkListItem(AccessibleString("Title"), style = InternalLinkListItemStyle.Status("Status"))
    }
}

@Preview
@Composable
private fun InternalLinkListItemInfoPreview() {
    val info = AccessibleString("Info")
    GovUkTheme {
        InternalLinkListItem(
            title = AccessibleString("Title"),
            style = InternalLinkListItemStyle.Info(
                info
            )
        )
    }
}

@Preview
@Composable
private fun InternalLinkListItemButtonPreview() {
    GovUkTheme {
        InternalLinkListItem(
            AccessibleString("Title"),
            style = InternalLinkListItemStyle.Button(R.drawable.ic_cancel_round, "Alt text") {}
        )
    }
}

@Preview
@Composable
private fun InternalLinkListItemShortButtonPreview() {
    GovUkTheme {
        InternalLinkListItem(
            AccessibleString("Title"),
            style = InternalLinkListItemStyle.ShortButton(R.drawable.ic_more, "Alt text") {}
        )
    }
}

@Preview
@Composable
private fun InternalLinkListItemTrailingIconPreview() {
    GovUkTheme {
        InternalLinkListItem(
            AccessibleString("Title"),
            style = InternalLinkListItemStyle.TrailingIcon(R.drawable.ic_more)
        )
    }
}

@Preview
@Composable
private fun InternalLinkListItemSimplePreview() {
    GovUkTheme {
        InternalLinkListItem(
            AccessibleString("Title"),
            style = InternalLinkListItemStyle.Simple
        )
    }
}

@Preview
@Composable
private fun ExternalLinkListItemDefaultPreview() {
    GovUkTheme {
        ExternalLinkListItem("Title", {})
    }
}

@Preview
@Composable
private fun ExternalLinkListItemIconPreview() {
    GovUkTheme {
        ExternalLinkListItem(
            "Title",
            {},
            description = "Description",
            style = ExternalLinkListItemStyle.Icon
        )
    }
}

@Preview
@Composable
private fun ExternalLinkListItemButtonPreview() {
    GovUkTheme {
        ExternalLinkListItem(
            "Title",
            {},
            description = "Description",
            style = ExternalLinkListItemStyle.Button(R.drawable.ic_cancel_round, "Alt text") {}
        )
    }
}

@PreviewLightDark
@Composable
private fun StatusListItemPreview() {
    GovUkTheme {
        StatusListItem(
            title = AccessibleString("Tax"),
            description = AccessibleString("Valid until 1 February 2027"),
            iconStyle = StatusListItemIconStyle.Success,
            isFirst = false,
            isLast = false
        )
    }
}

@PreviewLightDark
@Composable
private fun StatusListItemWarningPreview() {
    GovUkTheme {
        StatusListItem(
            title = AccessibleString("Tax"),
            description = AccessibleString("Expired 1 February 2027"),
            iconStyle = StatusListItemIconStyle.Warning,
            isFirst = false,
            isLast = false
        )
    }
}

@PreviewLightDark
@Composable
private fun StatusListItemNoTitlePreview() {
    GovUkTheme {
        StatusListItem(
            description = AccessibleString("Valid until 1 February 2027"),
            iconStyle = StatusListItemIconStyle.Success,
            isFirst = false,
            isLast = false
        )
    }
}

@PreviewLightDark
@Composable
private fun AddressListItemPreview() {
    GovUkTheme {
        AddressListItem(
            name = AccessibleString("Ms Anna Ornella Arenö"),
            address = AccessibleString(
                "29 Orchard Drive \nMilton Keynes \nPA98 J83"
            ),
            isFirst = false,
            isLast = false
        )
    }
}

@Suppress("MagicNumber")
@PreviewLightDark
@Composable
private fun CountListItemPreview() {
    GovUkTheme {
        Column {
            CountListItem(
                title = "Test Idle Indicator Full Indicator",
                state = CountListState.Idle(
                    42,
                    CountListState.IndicatorState.FULL
                ),
                onClick = {
                }
            )
            CountListItem(
                title = "Test Idle Indicator Dim Indicator",
                state = CountListState.Idle(
                    0,
                    CountListState.IndicatorState.DIM
                ),
                onClick = {
                }
            )
            CountListItem(title = "Test Loading", state = CountListState.Loading, onClick = {})
        }
    }
}

@Suppress("MagicNumber")
@PreviewLightDark
@Composable
private fun CountdownBarItemListItemPreview() {
    GovUkTheme {
        CountdownBarListItem(
            AccessibleString("Top text"),
            50f,
            AccessibleString("Bottom text")
        )
    }
}

@PreviewLightDark
@Composable
private fun ToggleListItemPreview() {
    GovUkTheme {
        Column {
            ToggleListItem(
                title = "Default background",
                checked = true,
                onCheckedChange = {}
            )
            ToggleListItem(
                title = "With listAlt background",
                checked = false,
                onCheckedChange = {},
                backgroundOverride = GovUkTheme.colourScheme.surfaces.listAlt
            )
        }
    }
}
