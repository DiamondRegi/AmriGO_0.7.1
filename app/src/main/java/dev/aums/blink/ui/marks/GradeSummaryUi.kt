package dev.aums.blink.ui.marks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aums.blink.data.grades.WeightedSgpa
import dev.aums.blink.ui.AppIcons
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType

internal data class SgpaMeta(
    val courses: Int,
    val credits: Int,
)

internal fun courseCountLabel(count: Int): String = if (count == 1) "Course" else "Courses"

internal fun creditCountLabel(count: Int): String = if (count == 1) "Credit" else "Credits"

@Composable
internal fun GradeTagPill(
    tag: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val official = tag.equals("official", ignoreCase = true)
    val color = if (official) AmriGo.Primary else AmriGo.OnSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        contentColor = color,
        border = BorderStroke(1.dp, color.copy(alpha = 0.24f)),
    ) {
        Text(
            text = tag.lowercase(),
            style = AmriGoType.Caption.copy(
                fontSize = if (compact) 8.sp else 10.sp,
                lineHeight = if (compact) 11.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            ),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(
                horizontal = if (compact) 4.dp else 7.dp,
                vertical = 1.dp,
            ),
        )
    }
}

/**
 * Compact summary tile shared by the Grades row and Course credits preview:
 * one row with label + state pill and right-aligned value (+ chevron when the
 * tile opens the credits editor), then a single metadata line (Courses and
 * Credits for SGPA, or the publication caption for CGPA). No divider and no
 * duplicate label.
 */
@Composable
internal fun GradeSummaryCard(
    label: String,
    tag: String?,
    value: String,
    modifier: Modifier = Modifier,
    meta: SgpaMeta? = null,
    caption: String? = null,
    prompt: String? = null,
    showChevron: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 8.dp else 18.dp,
                    vertical = if (compact) 12.dp else 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 8.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp),
                ) {
                    Text(
                        text = label,
                        style = AmriGoType.Display.copy(
                            fontSize = if (compact) 18.sp else 24.sp,
                            lineHeight = if (compact) 22.sp else 28.sp,
                        ),
                        color = AmriGo.OnSurface,
                        maxLines = 1,
                    )
                    if (tag != null) {
                        GradeTagPill(tag = tag, compact = compact)
                    }
                }
                Text(
                    text = value,
                    style = AmriGoType.Display.copy(
                        fontSize = if (compact) 22.sp else 34.sp,
                        lineHeight = if (compact) 26.sp else 38.sp,
                    ),
                    color = AmriGo.OnSurface,
                    maxLines = 1,
                )
                if (showChevron) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = AmriGo.OnSurfaceVariant,
                        modifier = Modifier.size(if (compact) 16.dp else 20.dp),
                    )
                }
            }
            when {
                meta != null -> SgpaMetaRow(meta = meta, compact = compact)
                caption != null -> Text(
                    text = caption,
                    style = AmriGoType.Caption.copy(
                        fontSize = if (compact) 10.sp else 12.sp,
                        lineHeight = if (compact) 13.sp else 16.sp,
                    ),
                    color = AmriGo.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!prompt.isNullOrBlank()) {
                Text(
                    text = prompt,
                    style = AmriGoType.Caption.copy(
                        fontSize = if (compact) 10.sp else 12.sp,
                        lineHeight = if (compact) 13.sp else 16.sp,
                    ),
                    color = AmriGo.Warning,
                )
            }
        }
    }
    val shape = RoundedCornerShape(24.dp)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
        ) {
            content()
        }
    }
}

@Composable
internal fun SgpaMetaRow(
    meta: SgpaMeta,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 18.dp),
    ) {
        SgpaMetaItem(
            icon = AppIcons.OpenBook,
            count = meta.courses,
            label = courseCountLabel(meta.courses),
            compact = compact,
        )
        SgpaMetaItem(
            icon = AppIcons.Layers,
            count = meta.credits,
            label = creditCountLabel(meta.credits),
            compact = compact,
        )
    }
}

@Composable
private fun SgpaMetaItem(
    icon: ImageVector,
    count: Int,
    label: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmriGo.OnSurfaceVariant,
            modifier = Modifier.size(if (compact) 12.dp else 18.dp),
        )
        Text(
            text = count.toString(),
            style = AmriGoType.Title.copy(
                fontSize = if (compact) 12.sp else 17.sp,
                lineHeight = if (compact) 15.sp else 21.sp,
            ),
            color = AmriGo.OnSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = AmriGoType.BodySmall.copy(
                fontSize = if (compact) 10.sp else 13.sp,
                lineHeight = if (compact) 13.sp else 18.sp,
            ),
            color = AmriGo.OnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun sgpaWarningLines(sgpa: WeightedSgpa): List<String> = buildList {
    if (sgpa.withheldCodes.isNotEmpty()) {
        add("Withheld (W) on ${sgpa.withheldCodes.joinToString(", ")} · check official result")
    }
    if (sgpa.unsupportedCodes.isNotEmpty()) {
        add("Grade not in scale for ${sgpa.unsupportedCodes.joinToString(", ")} · excluded")
    }
    if (sgpa.incompleteCodes.isNotEmpty()) {
        add("Incomplete (I) on ${sgpa.incompleteCodes.joinToString(", ")} · 0.0 grade points")
    }
    if (sgpa.hasAssumedCredits) {
        add(assumedCreditPrompt(sgpa.assumedCodes))
    }
}

internal fun assumedCreditPrompt(codes: List<String>): String {
    val first = codes.firstOrNull().orEmpty()
    val extra = if (codes.size > 1) " +${codes.size - 1} more" else ""
    return "Assuming 3 credits for $first$extra · Tap to change"
}
