package uk.gov.govuk.design.ui.model

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.LayoutBoundsHolder

class SectionHeadingVisibility(
    val viewport: LayoutBoundsHolder,
    val onVisible: (title: String) -> Unit
)

val LocalSectionHeadingVisibility = staticCompositionLocalOf<SectionHeadingVisibility?> { null }
