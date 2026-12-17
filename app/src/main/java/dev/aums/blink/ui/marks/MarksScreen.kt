package dev.aums.blink.ui.marks

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.aums.blink.data.marks.MarkCell
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksComponent
import dev.aums.blink.data.marks.MarksCourse
import dev.aums.blink.data.marks.MarksError
import dev.aums.blink.data.marks.MarksReport
import dev.aums.blink.data.marks.MarksSemesterOption
import dev.aums.blink.data.marks.MarksUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/*
 * Marks: the semester picker, the counts, and the exam-by-course matrix.
 *
 * Same visual language as the rest of Blink — ink on paper, one vermilion spark,
 * flat hairline surfaces, no elevation. The matrix is treated like a printed
 * exam sheet rather than a dashboard: exam components are rows, registered
 * course codes are columns, and the portal's exact text is shown verbatim.
 *
 * There are deliberately no averages, totals or percentages. AUMS publishes a
 * matrix, not a score, so inventing a summary number would be dishonest.
 *
 * The screen is stateless: [MarksUiState] is the single source of truth. Local
 * state is limited to the transient scroll positions of the semester chips and
 * the matrix columns.
 */

// Frozen exam-name column, then one fixed-width column per course. Eight course
// columns are wider than a phone, so the course columns scroll sideways while
// the exam names stay put.
private val ExamColumnWidth = 116.dp
private val CourseColumnWidth = 76.dp
private val PanelShape = RoundedCornerShape(18.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarksScreen(
    state: MarksUiState,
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
            MarksContent(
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
    semesters: List<MarksSemesterOption>,
    selectedSemesterId: String?,
    onSelectSemester: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val selectedIndex = semesters.indexOfFirst { option -> option.id == selectedSemesterId }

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
private fun MarksContent(
    state: MarksUiState,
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
                text = "Loading marks…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Vertically centred state that still scrolls, so pull-to-refresh works on empty
 * and error screens as well as on loaded data. Mirrors the attendance screen.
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
    report: MarksReport,
    error: MarksError?,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val topPadding = if (hasSemesterBar) 12.dp else 28.dp
    // A report with no columns or no rows cannot render as a matrix, so it reads
    // as "nothing published yet" rather than as an empty table.
    val isEmpty = report.courses.isEmpty() || report.components.isEmpty()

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
            MarksHeader(semesterLabel = report.semesterLabel)
        }

        if (error != null) {
            item {
                SavedDataBanner(error = error, onRefresh = onRefresh)
            }
        }

        if (isEmpty) {
            item {
                EmptyReportMessage(
                    fetchedAt = report.fetchedAt,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        } else {
            item {
                MarksSummary(
                    courseCount = report.courses.size,
                    componentCount = report.components.size,
                    fetchedAt = report.fetchedAt,
                )
            }
            item {
                MatrixSectionHeader(
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            item {
                MarksMatrix(report = report)
            }
        }
    }
}

@Composable
private fun MarksHeader(semesterLabel: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "MARKS",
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
private fun MarksSummary(
    courseCount: Int,
    componentCount: Int,
    fetchedAt: Long,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CountStat(
                value = courseCount,
                label = if (courseCount == 1) "COURSE" else "COURSES",
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .width(1.dp)
                    .height(30.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            CountStat(
                value = componentCount,
                label = if (componentCount == 1) "EXAM" else "EXAMS",
            )
        }
        val updated = formatUpdated(fetchedAt)
        if (updated != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = updated,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CountStat(
    value: Int,
    label: String,
) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MatrixSectionHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "EXAMS × COURSES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// Matrix
// ---------------------------------------------------------------------------

/**
 * Exam components down, registered courses across.
 *
 * The exam-name column is fixed and each row's course cells live in their own
 * horizontally scrolling strip, all sharing one [ScrollState] so the header and
 * every row stay in step. Rows are self-contained (name + cells in a single
 * [Row]) so heights grow with the text instead of being pinned to a fixed dp
 * height, which keeps large font scales readable and columns aligned.
 */
@Composable
private fun MarksMatrix(
    report: MarksReport,
    modifier: Modifier = Modifier,
) {
    val courseScroll = rememberScrollState()
    val courses = report.courses
    // Recomposes when the scroll position or content width changes, so the edge
    // fade appears exactly while there is more matrix off-screen.
    val moreOffscreen = courseScroll.canScrollForward

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PanelShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box {
                Column(modifier = Modifier.fillMaxWidth()) {
                    MatrixHeaderRow(courses = courses, scrollState = courseScroll)
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    report.components.forEachIndexed { index, component ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                        }
                        MatrixComponentRow(
                            component = component,
                            courses = courses,
                            scrollState = courseScroll,
                        )
                    }
                }
                if (moreOffscreen) {
                    // A soft edge that says "there is more to the right" without
                    // a scrollbar. Decorative only: the swipe hint below carries
                    // the same information in words.
                    Box(
                        modifier = Modifier.matchParentSize(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                        ),
                                    ),
                                ),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (moreOffscreen) {
            Text(
                text = "Swipe sideways for all ${courses.size} courses.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(3.dp))
        }
        Text(
            text = "NP = not published   ·   — = no mark",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MatrixHeaderRow(
    courses: List<MarksCourse>,
    scrollState: ScrollState,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "EXAM",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            modifier = Modifier
                .width(ExamColumnWidth)
                .padding(end = 10.dp, top = 12.dp, bottom = 12.dp),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState),
        ) {
            courses.forEachIndexed { index, course ->
                Text(
                    text = course.code.ifBlank { "Course ${index + 1}" },
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .width(CourseColumnWidth)
                        .padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun MatrixComponentRow(
    component: MarksComponent,
    courses: List<MarksCourse>,
    scrollState: ScrollState,
) {
    val examName = component.examName.ifBlank { "Exam" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .width(ExamColumnWidth)
                .padding(end = 10.dp),
        ) {
            Text(
                text = examName,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = componentMeta(component)
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(scrollState),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            courses.forEachIndexed { index, course ->
                val courseCode = course.code.ifBlank { "Course ${index + 1}" }
                val cell = component.cells.getOrNull(index)
                    ?: MarkCell(display = "", value = null, status = MarkCellStatus.EMPTY)
                MarkCellView(
                    cell = cell,
                    examName = examName,
                    courseCode = courseCode,
                    modifier = Modifier.width(CourseColumnWidth),
                )
            }
        }
    }
}

/**
 * One value in the matrix. The cell announces the course, the exam and the value
 * as a single phrase, so a screen reader never reads a bare "NP" or "—" without
 * its context.
 */
@Composable
private fun MarkCellView(
    cell: MarkCell,
    examName: String,
    courseCode: String,
    modifier: Modifier = Modifier,
) {
    val description = cellDescription(cell = cell, examName = examName, courseCode = courseCode)

    Box(
        modifier = modifier
            .heightIn(min = 24.dp)
            .padding(horizontal = 2.dp)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when (cell.status) {
            MarkCellStatus.SCORE -> Text(
                text = cell.display,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            MarkCellStatus.NOT_PUBLISHED -> NotPublishedBadge()

            MarkCellStatus.EMPTY -> Text(
                text = "—",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )

            MarkCellStatus.OTHER -> Text(
                text = cell.display.ifBlank { "—" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Two letters rather than a coloured dot, so "not published" never depends on hue. */
@Composable
private fun NotPublishedBadge() {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = "NP",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Errors and empty states
// ---------------------------------------------------------------------------

@Composable
private fun SavedDataBanner(
    error: MarksError,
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
    error: MarksError,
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
            text = "Couldn't load marks",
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
            text = "No semesters found",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "AUMS didn't list any semesters. Pull down or retry to check again.",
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
            text = "No marks published for this semester",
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
// Formatting and copy
// ---------------------------------------------------------------------------

private fun MarksError.message(): String = when (this) {
    MarksError.NETWORK ->
        "Couldn't reach AUMS. Check your connection and try again."

    MarksError.PORTAL_CHANGED ->
        "AUMS returned an unexpected marks page. The portal may have changed — try again in a bit."

    MarksError.SESSION_EXPIRED ->
        "Your AUMS session expired. Pull to refresh to sign in again."

    MarksError.SESSION_CONFLICT ->
        "Your AUMS account is active on another device. Sign out there, then try again."

    MarksError.UNKNOWN ->
        "Something went wrong while loading marks. Please try again."
}

private fun componentMeta(component: MarksComponent): String =
    listOf(component.academicPeriod, component.examType)
        .map { value -> value.trim() }
        .filter { value -> value.isNotEmpty() }
        .joinToString(" · ")

/** Spoken form of a cell: course, exam, then the value in words. */
private fun cellDescription(
    cell: MarkCell,
    examName: String,
    courseCode: String,
): String {
    val value = when (cell.status) {
        MarkCellStatus.SCORE -> cell.display.ifBlank { "no mark" }
        MarkCellStatus.NOT_PUBLISHED -> "not published"
        MarkCellStatus.EMPTY -> "no mark"
        MarkCellStatus.OTHER -> cell.display.ifBlank { "no mark" }
    }
    return "$courseCode, $examName: $value"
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
