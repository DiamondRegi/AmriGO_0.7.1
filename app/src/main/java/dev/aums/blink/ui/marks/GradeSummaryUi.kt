package dev.aums.blink.ui.marks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            ),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

@Composable
internal fun GradeLetterBadge(
    letter: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .widthIn(min = if (compact) 48.dp else 96.dp)
            .height(if (compact) 36.dp else 58.dp),
        shape = RoundedCornerShape(50),
        color = AmriGo.Primary.copy(alpha = 0.16f),
        contentColor = AmriGo.Primary,
        border = BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.30f)),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = letter,
                style = AmriGoType.SgpaLetter.copy(
                    fontSize = if (compact) 20.sp else 34.sp,
                    lineHeight = if (compact) 24.sp else 38.sp,
                ),
                color = AmriGo.Primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun SgpaMetaRow(
    meta: SgpaMeta,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    if (compact) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SgpaMetaItem(
                icon = AppIcons.OpenBook,
                count = meta.courses,
                label = courseCountLabel(meta.courses),
                compact = true,
            )
            SgpaMetaItem(
                icon = AppIcons.Layers,
                count = meta.credits,
                label = creditCountLabel(meta.credits),
                compact = true,
            )
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SgpaMetaItem(
                icon = AppIcons.OpenBook,
                count = meta.courses,
                label = courseCountLabel(meta.courses),
                compact = false,
                modifier = Modifier.weight(1f),
            )
            SgpaMetaItem(
                icon = AppIcons.Layers,
                count = meta.credits,
                label = creditCountLabel(meta.credits),
                compact = false,
                modifier = Modifier.weight(1f),
            )
        }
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
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AmriGo.OnSurfaceVariant,
            modifier = Modifier.size(if (compact) 16.dp else 20.dp),
        )
        Text(
            text = count.toString(),
            style = AmriGoType.Title.copy(
                fontSize = if (compact) 16.sp else 20.sp,
                lineHeight = if (compact) 20.sp else 24.sp,
            ),
            color = AmriGo.OnSurface,
            maxLines = 1,
        )
        Text(
            text = label,
            style = AmriGoType.BodySmall.copy(
                fontSize = if (compact) 11.sp else 13.sp,
                lineHeight = if (compact) 15.sp else 18.sp,
            ),
            color = AmriGo.OnSurfaceVariant,
            maxLines = 1,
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

internal fun assumedCreditPromptForTile(codes: List<String>): String =
    assumedCreditPrompt(codes)
