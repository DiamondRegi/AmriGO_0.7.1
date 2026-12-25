package dev.aums.blink.ui.marks

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aums.blink.data.grades.CourseCredit
import dev.aums.blink.data.grades.CurriculumCredits
import dev.aums.blink.data.grades.WeightedSgpa
import dev.aums.blink.data.grades.GradeCalculator
import dev.aums.blink.data.grades.GradeEntry
import dev.aums.blink.data.grades.GradesReport
import dev.aums.blink.ui.DetailBackEdge
import dev.aums.blink.ui.DetailBackMotion
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val CreditsCardShape = RoundedCornerShape(24.dp)
private val CreditsControlShape = RoundedCornerShape(16.dp)
private val CreditsTileShape = RoundedCornerShape(16.dp)

/**
 * Full-screen course-credits editor over the retained Grades scaffold. A
 * predictive-back gesture follows the system progress with the same motion as
 * the Sites detail page; back arrows and Done reuse that geometry with a short
 * exit tween. The shell hides its top/tab bars and locks pager swipes while
 * this layer is open.
 */
@Composable
internal fun CourseCreditsLayer(
    report: GradesReport,
    overrides: Map<String, Int>,
    programBranch: String,
    onOverrideChange: (code: String, credits: Int?) -> Unit,
    onResetOverrides: () -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val backProgress = remember { Animatable(0f) }
    var backEdge by remember { mutableStateOf(DetailBackEdge.None) }
    var closing by remember { mutableStateOf(false) }
    var cancelJob by remember { mutableStateOf<Job?>(null) }
    var exitJob by remember { mutableStateOf<Job?>(null) }
    val backGeneration = remember { intArrayOf(0) }

    val startBackExit: () -> Unit = {
        if (!closing) {
            closing = true
            ++backGeneration[0]
            cancelJob?.cancel()
            exitJob?.cancel()
            backEdge = DetailBackEdge.None
            exitJob = scope.launch {
                val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                backProgress.snapTo(0f)
                if (scale == 0f) {
                    backProgress.snapTo(1f)
                } else {
                    backProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = DetailBackMotion.EXIT_DURATION_MS,
                            easing = FastOutSlowInEasing,
                        ),
                    )
                }
                backEdge = DetailBackEdge.None
                backProgress.snapTo(0f)
                onClose()
            }
        }
    }

    PredictiveBackHandler(enabled = !closing) { progressFlow ->
        val generation = ++backGeneration[0]
        cancelJob?.cancel()
        exitJob?.cancel()
        backEdge = DetailBackEdge.None
        backProgress.snapTo(0f)
        try {
            progressFlow.collect { event ->
                val edge = when (event.swipeEdge) {
                    BackEventCompat.EDGE_LEFT -> DetailBackEdge.Left
                    BackEventCompat.EDGE_RIGHT -> DetailBackEdge.Right
                    else -> DetailBackEdge.None
                }
                if (edge != DetailBackEdge.None) backEdge = edge
                backProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            closing = true
            val current = backProgress.value
            val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            if (current < 0.999f) {
                if (scale == 0f) {
                    backProgress.snapTo(1f)
                } else {
                    backProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = DetailBackMotion.commitDurationMs(current),
                            easing = FastOutSlowInEasing,
                        ),
                    )
                }
            }
            backEdge = DetailBackEdge.None
            backProgress.snapTo(0f)
            onClose()
        } catch (e: CancellationException) {
            if (generation == backGeneration[0]) {
                cancelJob = scope.launch {
                    if (generation != backGeneration[0]) return@launch
                    val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
                    if (scale == 0f) {
                        backProgress.snapTo(0f)
                    } else {
                        backProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = DetailBackMotion.cancelSpring(),
                        )
                    }
                    if (generation == backGeneration[0] && backProgress.value <= 0.001f) {
                        backEdge = DetailBackEdge.None
                    }
                }
            }
            throw e
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Scrim darkens the retained Grades scaffold underneath while the
        // credits page is being swiped away.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = DetailBackMotion.scrimAlpha(backProgress.value) }
                .background(Color.Black),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = backProgress.value
                    val scale = DetailBackMotion.scale(progress)
                    scaleX = scale
                    scaleY = scale
                    translationX =
                        DetailBackMotion.translationFraction(progress, backEdge) * size.width
                    alpha = DetailBackMotion.alpha(progress)
                }
                .background(AmriGo.Surface),
        ) {
            CourseCreditsPage(
                report = report,
                overrides = overrides,
                programBranch = programBranch,
                onOverrideChange = onOverrideChange,
                onResetOverrides = onResetOverrides,
                onBack = startBackExit,
                onDone = startBackExit,
            )
        }
    }
}

@Composable
private fun CourseCreditsPage(
    report: GradesReport,
    overrides: Map<String, Int>,
    programBranch: String,
    onOverrideChange: (code: String, credits: Int?) -> Unit,
    onResetOverrides: () -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    val entries = GradeCalculator.sortForDisplay(report.entries)
    val sgpa = GradeCalculator.weightedSgpa(entries, overrides)
    val hints = CurriculumCredits.electiveHints(programBranch, report.semesterLabel)
    val branchLabel = CurriculumCredits.branchKeyFor(programBranch)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmriGo.Surface)
            .statusBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 12.dp,
                bottom = 32.dp + navBarBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "credits-header") {
                CreditsHeader(
                    semesterLabel = report.semesterLabel,
                    onBack = onBack,
                )
            }

            item(key = "credits-preview") {
                SgpaPreviewCard(sgpa = sgpa)
            }

            if (hints.isNotEmpty()) {
                item(key = "credits-hints") {
                    ElectiveHintsCard(
                        branchLabel = branchLabel,
                        semesterLabel = report.semesterLabel,
                        hints = hints,
                    )
                }
            }

            item(key = "credits-list-label") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "COURSES",
                        style = AmriGoType.Eyebrow,
                        color = AmriGo.OnSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (entries.size == 1) "1 course" else "${entries.size} courses",
                        style = AmriGoType.Caption,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
            }

            itemsIndexed(
                items = entries,
                key = { index, entry -> "credit:$index:${entry.courseCode}:${entry.grade}" },
            ) { _, entry ->
                CourseCreditCard(
                    entry = entry,
                    resolution = GradeCalculator.creditFor(entry, overrides),
                    onOverrideChange = onOverrideChange,
                )
            }

            item(key = "credits-reset") {
                OutlinedButton(
                    onClick = onResetOverrides,
                    enabled = overrides.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = CreditsControlShape,
                    border = BorderStroke(1.dp, AmriGo.Outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AmriGo.OnSurface,
                        disabledContentColor = AmriGo.Muted.copy(alpha = 0.5f),
                    ),
                ) {
                    Text(
                        text = "Reset to curriculum credits",
                        style = AmriGoType.Label,
                    )
                }
            }

            item(key = "credits-done") {
                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = CreditsControlShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmriGo.Primary,
                        contentColor = AmriGo.OnPrimary,
                    ),
                ) {
                    Text(
                        text = "Done",
                        style = AmriGoType.Label,
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditsHeader(
    semesterLabel: String,
    onBack: () -> Unit,
) {
    val headingGap = with(LocalDensity.current) { AmriGoType.Eyebrow.lineHeight.toDp() * 2 }
    Column(modifier = Modifier.fillMaxWidth()) {
        CreditsBackButton(onClick = onBack, description = "Back to grades")
        Spacer(Modifier.height(headingGap))
        Text(
            text = "COURSE CREDITS",
            style = AmriGoType.Eyebrow,
            color = AmriGo.Primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Course credits",
            style = AmriGoType.Display,
            color = AmriGo.OnSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = semesterLabel.ifBlank { "Weighted SGPA estimate" },
            style = AmriGoType.Caption,
            color = AmriGo.OnSurfaceVariant,
        )
    }
}

@Composable
private fun CreditsBackButton(
    onClick: () -> Unit,
    description: String,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.CenterStart,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = null,
            tint = AmriGo.OnSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SgpaPreviewCard(sgpa: WeightedSgpa?) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CreditsCardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "SGPA",
                        style = AmriGoType.Eyebrow,
                        color = AmriGo.OnSurfaceVariant,
                    )
                    Text(
                        text = sgpa?.formatted ?: "—",
                        style = AmriGoType.Display,
                        color = AmriGo.OnSurface,
                    )
                }
                if (sgpa != null) {
                    SgpaLetterBadge(letter = sgpa.letter)
                }
            }
            val subtitle = if (sgpa == null) {
                "No recognized grades to weight"
            } else {
                weightedSubtitle(sgpa)
            }
            Text(
                text = subtitle,
                style = AmriGoType.Caption,
                color = AmriGo.OnSurfaceVariant,
            )
            if (sgpa != null && sgpa.hasAssumedCredits) {
                Text(
                    text = assumedCreditPrompt(sgpa.assumedCodes),
                    style = AmriGoType.Caption,
                    color = AmriGo.Warning,
                )
            }
        }
    }
}

@Composable
private fun SgpaLetterBadge(letter: String) {
    Surface(
        shape = CreditsTileShape,
        color = AmriGo.Primary.copy(alpha = 0.15f),
        contentColor = AmriGo.Primary,
        border = BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.30f)),
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 54.dp)
                .height(44.dp)
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = letter,
                style = AmriGoType.SgpaLetter.copy(
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                ),
                color = AmriGo.Primary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ElectiveHintsCard(
    branchLabel: String?,
    semesterLabel: String,
    hints: List<CurriculumCredits.ElectiveHint>,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CreditsCardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.Outline),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "ELECTIVE HINTS",
                style = AmriGoType.Eyebrow,
                color = AmriGo.Primary,
            )
            val context = listOfNotNull(
                branchLabel,
                semesterLabel.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (context.isNotEmpty()) {
                Text(
                    text = context,
                    style = AmriGoType.Caption,
                    color = AmriGo.OnSurfaceVariant,
                )
            }
            hints.forEach { hint ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = hint.title,
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (hint.credits == 1) "1 credit" else "${hint.credits} credits",
                        style = AmriGoType.Caption,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseCreditCard(
    entry: GradeEntry,
    resolution: CourseCredit,
    onOverrideChange: (code: String, credits: Int?) -> Unit,
) {
    val code = entry.courseCode.ifBlank { "Course" }
    val name = entry.courseName.trim()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = CreditsCardShape,
        color = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(
            1.dp,
            if (resolution.assumed) {
                AmriGo.Warning.copy(alpha = 0.45f)
            } else {
                AmriGo.Outline
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = code,
                        style = AmriGoType.Wordmark,
                        color = AmriGo.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (resolution.assumed) {
                        CreditPill(
                            label = "Assumed",
                            color = AmriGo.Warning,
                        )
                    } else if (resolution.editable && resolution.overrideCredits != null) {
                        CreditPill(
                            label = "Custom",
                            color = AmriGo.Primary,
                        )
                    }
                }
                if (name.isNotEmpty()) {
                    Text(
                        text = name,
                        style = AmriGoType.BodySmall,
                        color = AmriGo.OnSurfaceVariant,
                    )
                }
                Text(
                    text = creditDetailLine(resolution),
                    style = AmriGoType.Caption,
                    color = if (resolution.assumed) AmriGo.Warning else AmriGo.Muted,
                )
            }
            if (resolution.locked) {
                Text(
                    text = "Not counted",
                    style = AmriGoType.Caption.copy(
                        fontSize = 12.sp,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    ),
                    color = AmriGo.Muted,
                    maxLines = 1,
                )
            } else {
                CreditStepper(
                    value = resolution.resolvedCredits,
                    code = code,
                    onDecrement = {
                        if (resolution.resolvedCredits > GradeCalculator.MIN_OVERRIDE_CREDITS) {
                            onOverrideChange(code, resolution.resolvedCredits - 1)
                        }
                    },
                    onIncrement = {
                        if (resolution.resolvedCredits < GradeCalculator.MAX_OVERRIDE_CREDITS) {
                            onOverrideChange(code, resolution.resolvedCredits + 1)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun CreditPill(
    label: String,
    color: Color,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        contentColor = color,
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f)),
    ) {
        Text(
            text = label,
            style = AmriGoType.Caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun CreditStepper(
    value: Int,
    code: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Surface(
        shape = CreditsControlShape,
        color = AmriGo.Surface,
        contentColor = AmriGo.OnSurface,
        border = BorderStroke(1.dp, AmriGo.OutlineSubtle),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperButton(
                label = "−",
                description = "Decrease credits for $code",
                enabled = value > GradeCalculator.MIN_OVERRIDE_CREDITS,
                onClick = onDecrement,
            )
            Column(
                modifier = Modifier.widthIn(min = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = value.toString(),
                    style = AmriGoType.Title,
                    color = if (value == 0) AmriGo.OnSurfaceVariant else AmriGo.OnSurface,
                    maxLines = 1,
                )
                Text(
                    text = "cr",
                    style = AmriGoType.Caption.copy(fontSize = 10.sp, lineHeight = 12.sp),
                    color = AmriGo.Muted,
                    maxLines = 1,
                )
            }
            StepperButton(
                label = "+",
                description = "Increase credits for $code",
                enabled = value < GradeCalculator.MAX_OVERRIDE_CREDITS,
                onClick = onIncrement,
            )
        }
    }
}

@Composable
private fun StepperButton(
    label: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AmriGoType.Title.copy(fontSize = 18.sp, lineHeight = 22.sp),
            color = if (enabled) AmriGo.OnSurface else AmriGo.Muted.copy(alpha = 0.4f),
            maxLines = 1,
        )
    }
}

internal fun weightedSubtitle(sgpa: WeightedSgpa): String {
    val credits = if (sgpa.totalCredits == 1) "1 credit" else "${sgpa.totalCredits} credits"
    val courses = if (sgpa.gradedCount == 1) "1 course" else "${sgpa.gradedCount} courses"
    return "Weighted · $credits · $courses"
}

internal fun assumedCreditPrompt(codes: List<String>): String {
    val first = codes.firstOrNull().orEmpty()
    val extra = if (codes.size > 1) " +${codes.size - 1} more" else ""
    return "Assuming 3 credits for $first$extra · Tap to change"
}

internal fun assumedCreditPromptForTile(codes: List<String>): String {
    val first = codes.firstOrNull().orEmpty()
    val extra = if (codes.size > 1) " +${codes.size - 1} more" else ""
    return "Assuming 3 credits for $first$extra · Tap to change"
}

internal fun formatOfficialValue(value: Double): String =
    String.format(Locale.US, "%.2f", value)

private fun creditDetailLine(resolution: CourseCredit): String {
    if (resolution.locked) {
        val reason = resolution.excludedReason
            ?: if (!resolution.gradeRecognized) "Grade not in scale" else "Not counted"
        return "$reason · Excluded from SGPA"
    }
    if (resolution.excludedReason != null) {
        return "${resolution.excludedReason} · Excluded from SGPA"
    }
    if (!resolution.gradeRecognized) {
        return "Grade not in scale · Excluded from SGPA"
    }
    val base = when {
        resolution.assumed -> "Not in catalog · Assumed ${resolution.resolvedCredits} credits"
        resolution.catalogCredits == null -> "Not in catalog"
        else -> resolution.category ?: "Catalog course"
    }
    return when {
        resolution.resolvedCredits == 0 -> "$base · Excluded from SGPA"
        resolution.overrideCredits != null && resolution.catalogCredits != null -> "$base · Custom"
        else -> base
    }
}
