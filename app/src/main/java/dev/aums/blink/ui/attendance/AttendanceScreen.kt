package dev.aums.blink.ui.attendance

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.aums.blink.data.attendance.AttendanceCourse
import dev.aums.blink.data.attendance.AttendanceError
import dev.aums.blink.data.attendance.AttendanceReport
import dev.aums.blink.data.attendance.AttendanceSemesterOption
import dev.aums.blink.data.attendance.AttendanceUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/*
 * Attendance: the semester picker, the weighted overall, and the course list.
 *
 * Same visual language as the rest of Blink — ink on paper, one vermilion spark,
 * flat hairline surfaces, no elevation. Attendance thresholds get their own
 * calm local tones: the theme's error for below 75%, the spark (tertiary) for
 * 75–80%, and a muted green for above 80%. Every percentage is paired with a
 * text label so the threshold never relies on color alone.
 *
 * The screen is stateless: [AttendanceUiState] is the single source of truth and
 * the only local state is the transient scroll position of the semester chips.
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    state: AttendanceUiState,
    onSelectSemester: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // The picker stays pinned so switching is always one tap away, including
        // while an uncached semester is loading in the content area below.
        if (state.semesters.isNotEmpty()) {
            SemesterSelectorBar(
                semesters = state.semesters,
                selectedSemesterId = state.selectedSemesterId,
                onSelectSemester = onSelectSemester,
            )
        }

        PullToRefreshBox(
            isRefreshing = state.isSyncing && state.report != null,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            AttendanceContent(
                state = state,
                hasSemesterBar = state.semesters.isNotEmpty(),
                onRefresh = onRefresh,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Semester selector
// ---------------------------------------------------------------------------

@Composable
private fun SemesterSelectorBar(
    semesters: List<AttendanceSemesterOption>,
    selectedSemesterId: String?,
    onSelectSemester: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val selectedIndex = semesters.indexOfFirst { it.id == selectedSemesterId }

    // Bring a restored selection into view without yanking the row away from a
    // chip the student just tapped while it was already visible.
    LaunchedEffect(selectedIndex, semesters.size) {
        if (selectedIndex >= 0) {
            val selectedVisible = listState.layoutInfo.visibleItemsInfo
                .any { info -> info.index == selectedIndex }
            if (!selectedVisible) {
                listState.animateScrollToItem(selectedIndex)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 10.dp),
    ) {
        Text(
            text = "SEMESTER",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = semesters, key = { option -> option.id }) { option ->
                val selected = option.id == selectedSemesterId
                Surface(
                    selected = selected,
                    onClick = { onSelectSemester(option.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(50),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) {
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .background(MaterialTheme.colorScheme.tertiary, CircleShape),
                            )
                            Spacer(Modifier.width(7.dp))
                        }
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Content states
// ---------------------------------------------------------------------------

@Composable
private fun AttendanceContent(
    state: AttendanceUiState,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val report = state.report
    val error = state.error

    when {
        report != null -> ReportContent(
            report = report,
            error = error,
            hasSemesterBar = hasSemesterBar,
            onRefresh = onRefresh,
        )

        error != null -> ScrollableStateContainer {
            FullErrorState(error = error, onRefresh = onRefresh)
        }

        state.isSyncing -> LoadingState()

        state.semesters.isEmpty() -> ScrollableStateContainer {
            NoSemestersState(onRefresh = onRefresh)
        }

        else -> ScrollableStateContainer {
            EmptyReportMessage(
                fetchedAt = null,
                onRefresh = onRefresh,
            )
        }
    }
}

@Composable
private fun LoadingState() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Loading attendance…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Vertically centred state that still scrolls, so pull-to-refresh works on empty
 * and error screens as well as on loaded data. Mirrors the sign-in scroll pattern.
 */
@Composable
private fun ScrollableStateContainer(content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .heightIn(min = viewportHeight)
                .padding(horizontal = 20.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

@Composable
private fun ReportContent(
    report: AttendanceReport,
    error: AttendanceError?,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val topPadding = if (hasSemesterBar) 12.dp else 28.dp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = topPadding,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            AttendanceHeader(semesterLabel = report.semesterLabel)
        }

        if (error != null) {
            item {
                SavedDataBanner(error = error, onRefresh = onRefresh)
            }
        }

        if (report.courses.isEmpty()) {
            item {
                EmptyReportMessage(
                    fetchedAt = report.fetchedAt,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        } else {
            item {
                OverallSummaryCard(
                    overallPercentage = report.overallPercentage,
                    courses = report.courses,
                    fetchedAt = report.fetchedAt,
                )
            }
            item {
                CoursesHeader(
                    count = report.courses.size,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            items(items = report.courses) { course ->
                CourseCard(course = course)
            }
        }
    }
}

@Composable
private fun AttendanceHeader(semesterLabel: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "ATTENDANCE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = semesterLabel,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

// ---------------------------------------------------------------------------
// Summary
// ---------------------------------------------------------------------------

@Composable
private fun OverallSummaryCard(
    overallPercentage: Double?,
    courses: List<AttendanceCourse>,
    fetchedAt: Long,
) {
    val rounded = overallPercentage?.let(::roundPercentage)
    val band = rounded?.let { value -> bandStyleFor(value) }
    val totals = courseTotals(courses)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "Overall attendance",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = rounded?.let(::formatPercentage) ?: "—",
                    style = MaterialTheme.typography.displaySmall,
                    color = band?.accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (band != null) {
                    Spacer(Modifier.width(12.dp))
                    StatusPill(style = band)
                }
            }
            if (rounded != null && band != null) {
                Spacer(Modifier.height(14.dp))
                AttendanceBar(
                    fraction = (rounded / 100.0).coerceIn(0.0, 1.0).toFloat(),
                    accent = band.accent,
                )
            }
            if (totals != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "${formatCount(totals.attended)} of ${formatCount(totals.held)} classes attended",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val updated = formatUpdated(fetchedAt)
            if (updated != null) {
                Spacer(Modifier.height(if (totals != null) 6.dp else 10.dp))
                Text(
                    text = updated,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CoursesHeader(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "COURSES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (count == 1) "1 course" else "$count courses",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Course rows
// ---------------------------------------------------------------------------

@Composable
private fun CourseCard(course: AttendanceCourse) {
    val held = course.classesHeld
    val attended = course.classesAttended
    // A directory with zero classes held has no meaningful percentage; treat it
    // as unavailable rather than showing 0% in red.
    val effectivePercentage = course.percentage.takeIf { held == null || held > 0.0 }
    val rounded = effectivePercentage?.let(::roundPercentage)
    val band = rounded?.let { value -> bandStyleFor(value) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (course.code.isNotBlank()) {
                            Text(
                                text = course.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (course.type.isNotBlank()) {
                            if (course.code.isNotBlank()) Spacer(Modifier.width(8.dp))
                            TypeBadge(text = course.type)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = course.name.ifBlank { "Course" },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = courseMeta(course)
                    if (meta.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = rounded?.let(::formatPercentage) ?: "—",
                        style = MaterialTheme.typography.titleLarge,
                        color = band?.accent ?: MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (band != null) {
                        Spacer(Modifier.height(6.dp))
                        StatusPill(style = band)
                    }
                }
            }
            if (rounded != null && band != null) {
                Spacer(Modifier.height(12.dp))
                AttendanceBar(
                    fraction = (rounded / 100.0).coerceIn(0.0, 1.0).toFloat(),
                    accent = band.accent,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = classCountLine(attended = attended, held = held),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TypeBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun StatusPill(style: BandStyle) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = style.container,
        contentColor = style.onContainer,
    ) {
        Text(
            text = style.label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/**
 * Slim, flat indicator. Purely decorative: the percentage and status label above
 * already carry the value, so the bar is not separately announced.
 */
@Composable
private fun AttendanceBar(
    fraction: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(5.dp)
            .background(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(50),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(5.dp)
                .background(color = accent, shape = RoundedCornerShape(50)),
        )
    }
}

// ---------------------------------------------------------------------------
// Errors and empty states
// ---------------------------------------------------------------------------

@Composable
private fun SavedDataBanner(
    error: AttendanceError,
    onRefresh: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Showing saved data",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = error.message(),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onRefresh,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(
                        text = "Retry",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun FullErrorState(
    error: AttendanceError,
    onRefresh: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Couldn't load attendance",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = error.message(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRefresh,
            modifier = Modifier.height(46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text(
                text = "Retry",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun NoSemestersState(onRefresh: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.DateRange,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No attendance published yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "No published attendance was found for your account. Pull down or retry to check again.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRefresh,
            modifier = Modifier.height(46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Text(
                text = "Retry",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun EmptyReportMessage(
    fetchedAt: Long?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(14.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.DateRange,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No attendance published for this semester",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Nothing has been posted yet. Pull down to check again.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val updated = fetchedAt?.let(::formatUpdated)
        if (updated != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = updated,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(20.dp))
        OutlinedButton(
            onClick = onRefresh,
            modifier = Modifier.height(46.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Refresh",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Thresholds, formatting and copy
// ---------------------------------------------------------------------------

private data class BandStyle(
    val label: String,
    val accent: Color,
    val container: Color,
    val onContainer: Color,
)

// Muted sage greens tuned for the paper/ink palette; every pair clears 4.5:1
// against the surface it is drawn on.
private val GreenLight = Color(0xFF2E6B45)
private val GreenContainerLight = Color(0xFFDCEDE0)
private val OnGreenContainerLight = Color(0xFF143822)
private val GreenDark = Color(0xFF8FD3A4)
private val GreenContainerDark = Color(0xFF1E3B2B)
private val OnGreenContainerDark = Color(0xFFC7EAD2)

@Composable
private fun bandStyleFor(percentage: Double): BandStyle {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    return when {
        percentage < 75.0 -> BandStyle(
            label = "Below 75%",
            accent = scheme.error,
            container = scheme.errorContainer,
            onContainer = scheme.onErrorContainer,
        )

        percentage <= 80.0 -> BandStyle(
            label = "75–80%",
            accent = scheme.tertiary,
            container = scheme.secondaryContainer,
            onContainer = scheme.onSecondaryContainer,
        )

        isDark -> BandStyle(
            label = "Above 80%",
            accent = GreenDark,
            container = GreenContainerDark,
            onContainer = OnGreenContainerDark,
        )

        else -> BandStyle(
            label = "Above 80%",
            accent = GreenLight,
            container = GreenContainerLight,
            onContainer = OnGreenContainerLight,
        )
    }
}

private fun AttendanceError.message(): String = when (this) {
    AttendanceError.NETWORK ->
        "Couldn't reach AUMS. Check your connection and try again."

    AttendanceError.PORTAL_CHANGED ->
        "AUMS returned an unexpected attendance page. The portal may have changed — try again in a bit."

    AttendanceError.SESSION_EXPIRED ->
        "Your AUMS session expired. Pull to refresh to sign in again."

    AttendanceError.SESSION_CONFLICT ->
        "Your AUMS account is active on another device. Sign out there, then try again."

    AttendanceError.UNKNOWN ->
        "Something went wrong while loading attendance. Please try again."
}

private data class ClassTotals(
    val attended: Double,
    val held: Double,
)

/** Totals are only shown when every row has both counts, so the sum is complete. */
private fun courseTotals(courses: List<AttendanceCourse>): ClassTotals? {
    if (courses.isEmpty()) return null
    if (courses.any { course -> course.classesHeld == null || course.classesAttended == null }) {
        return null
    }
    val held = courses.sumOf { course -> course.classesHeld ?: 0.0 }
    val attended = courses.sumOf { course -> course.classesAttended ?: 0.0 }
    if (held <= 0.0) return null
    return ClassTotals(attended = attended, held = held)
}

private fun courseMeta(course: AttendanceCourse): String =
    listOf(course.academicPeriod, course.examType)
        .map { value -> value.trim() }
        .filter { value -> value.isNotEmpty() }
        .joinToString(" · ")

private fun classCountLine(attended: Double?, held: Double?): String {
    val attendedText = attended?.let(::formatCount) ?: "—"
    val heldText = held?.let(::formatCount) ?: "—"
    return "$attendedText of $heldText classes attended"
}

private fun roundPercentage(value: Double): Double = (value * 10.0).roundToInt() / 10.0

private fun formatPercentage(value: Double): String =
    if (value % 1.0 == 0.0) {
        "${value.toLong()}%"
    } else {
        String.format(Locale.getDefault(), "%.1f%%", value)
    }

private fun formatCount(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.getDefault(), "%.1f", rounded)
    }
}

private fun formatUpdated(fetchedAt: Long): String? {
    if (fetchedAt <= 0L) return null
    return try {
        val date = Date(fetchedAt)
        val locale = Locale.getDefault()
        val fetchedYear = Calendar.getInstance().apply { time = date }.get(Calendar.YEAR)
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val skeleton = if (fetchedYear == currentYear) "dMMMjm" else "dMMMyjm"
        val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
        val formatter = SimpleDateFormat(pattern, locale)
        "Updated ${formatter.format(date)}"
    } catch (_: Exception) {
        null
    }
}
