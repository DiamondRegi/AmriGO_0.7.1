package dev.aums.blink.ui.marks

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.aums.blink.data.grades.GradeEntry
import dev.aums.blink.data.grades.GradesError
import dev.aums.blink.data.grades.GradesReport
import dev.aums.blink.data.marks.MarkCell
import dev.aums.blink.data.marks.MarkCellStatus
import dev.aums.blink.data.marks.MarksComponent
import dev.aums.blink.data.marks.MarksCourse
import dev.aums.blink.data.marks.MarksError
import dev.aums.blink.data.marks.MarksReport
import dev.aums.blink.data.marks.MarksSection
import dev.aums.blink.data.marks.MarksSemesterOption
import dev.aums.blink.data.marks.MarksUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/*
 * Marks: one section with two independent views over the same semester.
 *
 *  - Marks         exam scores: All courses, course detail, and Compare.
 *  - Grades        the portal's View Grades report for the selected semester.
 *
 *  - All courses   a card per course, reported marks as tiles you can tap to
 *                  compare, and a compact note of what is still missing.
 *                  Detail rows are read-only; only the score tiles open Compare.
 *  - Course detail every exam of one course in portal order: reported first,
 *                  then a separate waiting-for-marks block.
 *  - Compare       one exam across every course; the exam chooser is one
 *                  horizontally scrollable row of chips.
 *
 * AUMS publishes a matrix, not a score. There are no averages, totals or
 * percentages on this screen, and no invented exam categories (Tests, Lab and
 * so on are not in the data). Values are the portal's own text, verbatim.
 *
 * [MarksUiState] is the single source of truth. The only local state is which
 * view is open, which is saveable and scoped to the semester so a restore or a
 * semester switch can never land on a stale course.
 */

private val PanelShape = RoundedCornerShape(20.dp)
private val TileShape = RoundedCornerShape(14.dp)
private val SegmentShape = RoundedCornerShape(12.dp)
private val PillShape = RoundedCornerShape(50)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarksScreen(
    state: MarksUiState,
    onSelectSemester: (String) -> Unit,
    onSelectSection: (MarksSection) -> Unit,
    onRefresh: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // The picker stays pinned so switching is always one tap away, including
        // while an uncached semester is loading in the content area below.
        if (state.semesters.isNotEmpty()) {
            SemesterSelector(
                semesters = state.semesters,
                selectedSemesterId = state.selectedSemesterId,
                onSelectSemester = onSelectSemester,
            )
        }
        MarksSectionSwitcher(
            selected = state.section,
            onSelect = onSelectSection,
            modifier = Modifier.padding(
                top = if (state.semesters.isEmpty()) 14.dp else 0.dp,
                bottom = 10.dp,
            ),
        )

        PullToRefreshBox(
            isRefreshing = when (state.section) {
                MarksSection.MARKS -> state.isSyncing && state.report != null
                MarksSection.GRADES -> state.grades.isLoading && state.grades.report != null
            },
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (state.section) {
                MarksSection.MARKS -> MarksContent(
                    state = state,
                    hasSemesterBar = state.semesters.isNotEmpty(),
                    onRefresh = onRefresh,
                )

                MarksSection.GRADES -> GradesContent(
                    state = state,
                    hasSemesterBar = state.semesters.isNotEmpty(),
                    onRefresh = onRefresh,
                )
            }
        }
    }
}

@Composable
private fun MarksSectionSwitcher(
    selected: MarksSection,
    onSelect: (MarksSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MarksSection.entries.forEach { section ->
            val isSelected = section == selected
            val label = when (section) {
                MarksSection.MARKS -> "Marks"
                MarksSection.GRADES -> "Grades"
            }
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(PillShape)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onSelect(section) },
                    ),
                shape = PillShape,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .background(MaterialTheme.colorScheme.tertiary, CircleShape),
                        )
                        Spacer(Modifier.width(7.dp))
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Semester selector
// ---------------------------------------------------------------------------

/**
 * Two semesters get a segmented control (the common case, and the calmest
 * shape for a binary choice). Anything else — one semester, or a portal that
 * lists three or more — falls back to the scrolling chip row, so the count is
 * never assumed.
 */
@Composable
private fun SemesterSelector(
    semesters: List<MarksSemesterOption>,
    selectedSemesterId: String?,
    onSelectSemester: (String) -> Unit,
) {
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
        if (semesters.size == 2) {
            SegmentedSemesterControl(
                semesters = semesters,
                selectedSemesterId = selectedSemesterId,
                onSelectSemester = onSelectSemester,
            )
        } else {
            SemesterChipRow(
                semesters = semesters,
                selectedSemesterId = selectedSemesterId,
                onSelectSemester = onSelectSemester,
            )
        }
    }
}

@Composable
private fun SegmentedSemesterControl(
    semesters: List<MarksSemesterOption>,
    selectedSemesterId: String?,
    onSelectSemester: (String) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .selectableGroup(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            semesters.forEach { option ->
                val selected = option.id == selectedSemesterId
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(SegmentShape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                Color.Transparent
                            },
                        )
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            onClick = { onSelectSemester(option.id) },
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun SemesterChipRow(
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
                shape = PillShape,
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
                    horizontalArrangement = Arrangement.Center,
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
                    )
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
        report != null -> ReportScaffold(
            report = report,
            error = error,
            hasSemesterBar = hasSemesterBar,
            onRefresh = onRefresh,
        )

        error != null -> ScrollableStateContainer {
            FullErrorState(
                title = "Couldn't load marks",
                message = error.message(),
                onRefresh = onRefresh,
            )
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

// ---------------------------------------------------------------------------
// Grades: the portal's View Grades report for the selected semester
// ---------------------------------------------------------------------------

@Composable
private fun GradesContent(
    state: MarksUiState,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val grades = state.grades
    val report = grades.report
    val error = grades.error

    when {
        report != null -> GradesScaffold(
            report = report,
            error = error,
            hasSemesterBar = hasSemesterBar,
            onRefresh = onRefresh,
        )

        error != null -> ScrollableStateContainer {
            FullErrorState(
                title = "Couldn't load grades",
                message = error.message(),
                onRefresh = onRefresh,
            )
        }

        state.semesters.isEmpty() -> ScrollableStateContainer {
            NoSemestersState(
                title = "No grades published yet",
                body = "No published grades were found for your account. Pull down or retry to check again.",
                onRefresh = onRefresh,
            )
        }

        else -> LoadingState(text = "Loading grades…")
    }
}

@Composable
private fun GradesScaffold(
    report: GradesReport,
    error: GradesError?,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val entries = report.entries
    val isEmpty = entries.isEmpty()
    val updated = formatUpdated(report.fetchedAt)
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
        item(key = "grades-header") {
            ViewHeader(
                eyebrow = "GRADE REPORT",
                title = report.semesterLabel.ifBlank { "Grades" },
                actionLabel = null,
                actionIcon = Icons.AutoMirrored.Filled.List,
                onAction = null,
            )
        }

        if (error != null) {
            item(key = "grades-saved") {
                SavedDataBanner(
                    errorMessage = error.message(),
                    onRefresh = onRefresh,
                )
            }
        }

        if (isEmpty) {
            item(key = "grades-empty") {
                EmptyGradesMessage(
                    status = report.status,
                    fetchedAt = report.fetchedAt,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else {
            item(key = "grades-summary") {
                SummaryStrip(
                    primary = gradesCountsLine(entries.size),
                    secondary = updated,
                    onRefresh = onRefresh,
                    refreshLabel = "Refresh grades",
                )
            }
            item(key = "grades-label") {
                SectionLabel(title = "Course grades", hint = null)
            }
            itemsIndexed(
                items = entries,
                key = { index, entry -> "grade:$index:${entry.courseCode}" },
            ) { _, entry ->
                GradeCard(entry = entry)
            }
        }
    }
}

@Composable
private fun GradeCard(entry: GradeEntry) {
    val code = entry.courseCode.ifBlank { "Course" }
    val name = entry.courseName.trim()
    val grade = entry.grade.trim()
    val meta = listOf(entry.type, entry.academicTermPeriod)
        .map { value -> value.trim() }
        .filter { value -> value.isNotEmpty() }
        .joinToString(" · ")
    val spoken = buildString {
        append(code)
        if (name.isNotEmpty()) append(", $name")
        append(": ")
        append(if (grade.isEmpty()) "no grade" else "grade $grade")
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken },
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = code,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (name.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Surface(
                    shape = TileShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = 56.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = grade.ifEmpty { "—" },
                            style = if (grade.length <= 3) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyGradesMessage(
    status: String,
    fetchedAt: Long?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusLower = status.lowercase()
    val notPublished = statusLower.contains("not published") ||
        statusLower.contains("no record") ||
        statusLower.contains("no data") ||
        statusLower.contains("not found")
    val title = if (notPublished) {
        "Result not published"
    } else {
        "No grades published for this semester"
    }
    val body = if (notPublished) {
        "The portal says grades for this semester aren't published yet. Pull down or retry to check again."
    } else {
        "Nothing has been posted yet. Pull down to check again."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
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
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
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
            modifier = Modifier.height(48.dp),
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

@Composable
private fun LoadingState(text: String = "Loading marks…") {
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
                text = text,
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

// ---------------------------------------------------------------------------
// The report: header, summary, and the three views
// ---------------------------------------------------------------------------

@Composable
private fun ReportScaffold(
    report: MarksReport,
    error: MarksError?,
    hasSemesterBar: Boolean,
    onRefresh: () -> Unit,
) {
    val courses = report.courses
    val components = report.components
    val isEmpty = courses.isEmpty() || components.isEmpty()
    val updated = formatUpdated(report.fetchedAt)

    // Indices rather than objects, so a restored or re-fetched report can never
    // resurrect a course that no longer exists. Scoped to the semester: picking
    // another semester starts on the course list again.
    var detailIndex by rememberSaveable(report.semesterId) { mutableIntStateOf(-1) }
    var compareIndex by rememberSaveable(report.semesterId) { mutableIntStateOf(-1) }

    val openCourse = detailIndex.takeIf { index -> index in courses.indices }
    val openExam = compareIndex.takeIf { index -> index in components.indices }

    // System back leaves a drill-down instead of leaving the app.
    BackHandler(enabled = openCourse != null || openExam != null) {
        detailIndex = -1
        compareIndex = -1
    }

    val modeKey = when {
        openCourse != null -> "detail:$openCourse"
        openExam != null -> "compare:$openExam"
        else -> "courses"
    }
    val listState = rememberLazyListState()
    LaunchedEffect(modeKey) { listState.scrollToItem(0) }

    val openCompare: () -> Unit = { compareIndex = defaultCompareIndex(components) }
    val openCompareAt: (Int) -> Unit = { componentIndex ->
        detailIndex = -1
        compareIndex = componentIndex
    }
    val topPadding = if (hasSemesterBar) 12.dp else 28.dp

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = topPadding,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            when {
                openCourse != null -> DetailHeader(
                    courseCode = courseCode(courses[openCourse], openCourse),
                    onBack = { detailIndex = -1 },
                )

                openExam != null -> ViewHeader(
                    eyebrow = "EXAM RESULTS",
                    title = "Compare",
                    actionLabel = "All courses",
                    actionIcon = Icons.AutoMirrored.Filled.ArrowBack,
                    onAction = { compareIndex = -1 },
                )

                else -> ViewHeader(
                    eyebrow = "EXAM RESULTS",
                    title = report.semesterLabel.ifBlank { "Marks" },
                    actionLabel = if (isEmpty) null else "Compare",
                    actionIcon = Icons.AutoMirrored.Filled.List,
                    onAction = if (isEmpty) null else openCompare,
                )
            }
        }

        if (error != null) {
            item(key = "saved") {
                SavedDataBanner(
                    errorMessage = error.message(),
                    onRefresh = onRefresh,
                )
            }
        }

        if (!isEmpty) {
            item(key = "summary") {
                val primary = if (openCourse != null) {
                    val entries = entriesFor(components, openCourse)
                    detailCountsLine(
                        reported = entries.count { entry -> entry.isReported },
                        waiting = entries.count { entry -> !entry.isReported },
                    )
                } else {
                    countsLine(courses.size, components.size)
                }
                SummaryStrip(
                    primary = primary,
                    secondary = updated,
                    onRefresh = onRefresh,
                )
            }
        }

        if (isEmpty) {
            item(key = "empty") {
                EmptyReportMessage(
                    fetchedAt = report.fetchedAt,
                    onRefresh = onRefresh,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else if (openCourse != null) {
            val code = courseCode(courses[openCourse], openCourse)
            val entries = entriesFor(components, openCourse)
            val reported = entries.filter { entry -> entry.isReported }
            val waiting = entries.filter { entry -> !entry.isReported }

            if (reported.isNotEmpty()) {
                item(key = "reported-label") {
                    GroupLabel(
                        title = "REPORTED MARKS",
                        trailing = "${reported.size} of ${entries.size}",
                    )
                }
                item(key = "reported-panel") {
                    ExamPanel(entries = reported, courseCode = code)
                }
            }

            if (waiting.isNotEmpty()) {
                item(key = "waiting-label") {
                    GroupLabel(
                        title = "WAITING FOR MARKS",
                        trailing = "${waiting.size} of ${entries.size}",
                    )
                }
                item(key = "waiting-panel") {
                    ExamPanel(entries = waiting, courseCode = code)
                }
            }

            if (entries.isEmpty()) {
                item(key = "detail-none") {
                    NotePanel(text = "No marks yet")
                }
            }
        } else if (openExam != null) {
            val component = components[openExam]
            item(key = "compare-label") {
                SectionLabel(title = "Choose an exam", hint = null)
            }
            item(key = "compare-chips") {
                ExamChipRow(
                    components = components,
                    selectedIndex = openExam,
                    onSelect = { index -> compareIndex = index },
                )
            }
            item(key = "compare-exam") {
                Column(modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = component.examName.ifBlank { "Exam ${openExam + 1}" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    val meta = componentMeta(component)
                    if (meta.isNotEmpty()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item(key = "compare-panel") {
                ComparePanel(component = component, courses = courses)
            }
        } else {
            item(key = "courses-label") {
                SectionLabel(
                    title = "All courses",
                    hint = "Tap a score to compare",
                )
            }
            itemsIndexed(
                items = courses,
                key = { index, course -> "course:$index:${course.code}" },
            ) { index, course ->
                CourseCard(
                    course = course,
                    courseIndex = index,
                    components = components,
                    onOpen = {
                        detailIndex = index
                        compareIndex = -1
                    },
                    onCompare = openCompareAt,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Headers and summary
// ---------------------------------------------------------------------------

@Composable
private fun ViewHeader(
    eyebrow: String,
    title: String,
    actionLabel: String?,
    actionIcon: ImageVector,
    onAction: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(12.dp))
            HeaderAction(
                label = actionLabel,
                icon = actionIcon,
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun DetailHeader(
    courseCode: String,
    onBack: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Back to all courses",
                    onClick = onBack,
                )
                .heightIn(min = 48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "All courses",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "EXAM DETAILS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = courseCode,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun HeaderAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(PillShape)
            .clickable(role = Role.Button, onClick = onClick),
        shape = PillShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.tertiary,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/**
 * The record's metadata: what the numbers below cover, when they were fetched,
 * and the refresh action. Shared by all three views so the refresh control is
 * never more than one tap away.
 */
@Composable
private fun SummaryStrip(
    primary: String,
    secondary: String?,
    onRefresh: () -> Unit,
    refreshLabel: String = "Refresh marks",
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp),
            ) {
                Text(
                    text = primary,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (secondary != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = secondary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = refreshLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun SectionLabel(
    title: String,
    hint: String?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (hint != null) {
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun GroupLabel(
    title: String,
    trailing: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(
            text = trailing,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------------------
// All courses
// ---------------------------------------------------------------------------

/**
 * One course. Reported marks become tiles; anything not yet published or still
 * blank is summarised in a line or two, because a real semester carries far more
 * blanks than marks and twelve waiting rows per card would bury the scores.
 * Details is always present, including for a course with nothing on it yet.
 */
@Composable
private fun CourseCard(
    course: MarksCourse,
    courseIndex: Int,
    components: List<MarksComponent>,
    onOpen: () -> Unit,
    onCompare: (Int) -> Unit,
) {
    val code = courseCode(course, courseIndex)
    val entries = entriesFor(components, courseIndex)
    val reported = entries.filter { entry -> entry.isReported }
    val notPublished = entries.filter { entry -> entry.cell.status == MarkCellStatus.NOT_PUBLISHED }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                DetailsAction(courseCode = code, onClick = onOpen)
            }

            if (reported.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ScoreTiles(
                    entries = reported,
                    courseCode = code,
                    onCompare = onCompare,
                )
            }

            CourseNotes(
                reportedCount = reported.size,
                notPublished = notPublished,
            )
        }
    }
}

/**
 * Reported marks as tiles. Two columns on a phone, three when there is room;
 * a lone tile stretches and lays itself out horizontally so it never looks like
 * a half-empty grid.
 */
@Composable
private fun ScoreTiles(
    entries: List<CourseEntry>,
    courseCode: String,
    onCompare: (Int) -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 420.dp) 3 else 2
        val rows = entries.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                val wide = row.size == 1
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { entry ->
                        ScoreTile(
                            entry = entry,
                            courseCode = courseCode,
                            wide = wide,
                            onCompare = onCompare,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreTile(
    entry: CourseEntry,
    courseCode: String,
    wide: Boolean,
    onCompare: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val examName = entry.examName()
    val description = scoreDescription(
        cell = entry.cell,
        examName = examName,
        courseCode = courseCode,
    )

    Surface(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(TileShape)
            .clickable(
                role = Role.Button,
                onClickLabel = "Compare across courses",
                onClick = { onCompare(entry.componentIndex) },
            )
            .semantics { contentDescription = description },
        shape = TileShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        if (wide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = examName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = entry.cell.display,
                    style = scoreStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .clearAndSetSemantics {},
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = examName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = entry.cell.display,
                    style = scoreStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/**
 * What is not a score yet, kept to one short line: "not published" stays
 * visible in words instead of listing or counting every blank exam here.
 */
@Composable
private fun CourseNotes(
    reportedCount: Int,
    notPublished: List<CourseEntry>,
) {
    if (reportedCount == 0 && notPublished.isEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "No marks yet",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    if (notPublished.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            NotPublishedBadge()
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (notPublished.size == 1) {
                    notPublished.first().examName()
                } else {
                    "${notPublished.size} exams"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DetailsAction(
    courseCode: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Show every exam for $courseCode",
                onClick = onClick,
            )
            .heightIn(min = 48.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Details",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(18.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Course detail
// ---------------------------------------------------------------------------

@Composable
private fun ExamPanel(
    entries: List<CourseEntry>,
    courseCode: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
                ExamRow(entry = entry, courseCode = courseCode)
            }
        }
    }
}

@Composable
private fun ExamRow(
    entry: CourseEntry,
    courseCode: String,
) {
    val examName = entry.examName()
    val description = markDescription(
        cell = entry.cell,
        examName = examName,
        courseCode = courseCode,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = examName,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        MarkValue(cell = entry.cell)
    }
}

@Composable
private fun NotePanel(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// Compare
// ---------------------------------------------------------------------------

@Composable
private fun ExamChipRow(
    components: List<MarksComponent>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        if (selectedIndex in components.indices) {
            listState.scrollToItem(selectedIndex)
        }
    }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 4.dp),
    ) {
        itemsIndexed(
            items = components,
            key = { index, _ -> "exam-chip:$index" },
        ) { index, component ->
            ExamChip(
                label = component.examName.ifBlank { "Exam ${index + 1}" },
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
            )
        }
    }
}

@Composable
private fun ExamChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = SegmentShape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
            } else {
                Color.Transparent
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                text = label,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ComparePanel(
    component: MarksComponent,
    courses: List<MarksCourse>,
) {
    val examName = component.examName.ifBlank { "Exam" }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            courses.forEachIndexed { index, course ->
                if (index > 0) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
                val cell = component.cells.getOrNull(index)
                    ?: MarkCell(display = "", value = null, status = MarkCellStatus.EMPTY)
                CompareRow(
                    courseCode = courseCode(course, index),
                    cell = cell,
                    examName = examName,
                )
            }
        }
    }
}

@Composable
private fun CompareRow(
    courseCode: String,
    cell: MarkCell,
    examName: String,
) {
    val description = markDescription(
        cell = cell,
        examName = examName,
        courseCode = courseCode,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(vertical = 10.dp)
            .clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = courseCode,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        MarkValue(cell = cell)
    }
}

// ---------------------------------------------------------------------------
// Shared value pieces
// ---------------------------------------------------------------------------

/**
 * One mark, right aligned. A score is the only thing that gets display weight;
 * "not published" is a word, never a colour or a bare "NP".
 */
@Composable
private fun MarkValue(
    cell: MarkCell,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.widthIn(min = 72.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        when (cell.status) {
            MarkCellStatus.SCORE -> Text(
                text = cell.display,
                style = scoreStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
            )

            MarkCellStatus.OTHER -> Text(
                text = cell.display.ifBlank { "No mark" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )

            MarkCellStatus.NOT_PUBLISHED -> NotPublishedBadge()

            MarkCellStatus.EMPTY -> Text(
                text = "No mark",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun NotPublishedBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = "Not published",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun scoreStyle(): TextStyle =
    MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")

// ---------------------------------------------------------------------------
// Errors and empty states
// ---------------------------------------------------------------------------

@Composable
private fun SavedDataBanner(
    errorMessage: String,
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
                        text = errorMessage,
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
    title: String,
    message: String,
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
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRefresh,
            modifier = Modifier.height(48.dp),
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
private fun NoSemestersState(
    onRefresh: () -> Unit,
    title: String = "No marks published yet",
    body: String = "No published marks were found for your account. Pull down or retry to check again.",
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
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRefresh,
            modifier = Modifier.height(48.dp),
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
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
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
            modifier = Modifier.height(48.dp),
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
// Data helpers
// ---------------------------------------------------------------------------

/** One component's value for one course, keeping the component's portal index. */
private data class CourseEntry(
    val componentIndex: Int,
    val component: MarksComponent,
    val cell: MarkCell,
)

/**
 * A course's entries in portal component order. Components whose row is short
 * of this course's column are skipped rather than invented as blank marks.
 */
private fun entriesFor(
    components: List<MarksComponent>,
    courseIndex: Int,
): List<CourseEntry> = components.mapIndexedNotNull { index, component ->
    val cell = component.cells.getOrNull(courseIndex) ?: return@mapIndexedNotNull null
    CourseEntry(componentIndex = index, component = component, cell = cell)
}

/** A score or a reported non-numeric mark (for example "AB") is a real result. */
private val CourseEntry.isReported: Boolean
    get() = cell.status == MarkCellStatus.SCORE || cell.status == MarkCellStatus.OTHER

private fun CourseEntry.examName(): String =
    component.examName.ifBlank { "Exam ${componentIndex + 1}" }

private fun courseCode(course: MarksCourse, index: Int): String =
    course.code.ifBlank { "Course ${index + 1}" }

/**
 * Where Compare lands when opened from the header: the first exam that has at
 * least one score somewhere, so the comparison opens on something real.
 */
private fun defaultCompareIndex(components: List<MarksComponent>): Int {
    val withScore = components.indexOfFirst { component ->
        component.cells.any { cell -> cell.status == MarkCellStatus.SCORE }
    }
    return if (withScore >= 0) withScore else 0
}

// ---------------------------------------------------------------------------
// Copy and formatting
// ---------------------------------------------------------------------------

private fun countsLine(courseCount: Int, examCount: Int): String {
    val courses = if (courseCount == 1) "1 course" else "$courseCount courses"
    val exams = if (examCount == 1) "1 exam" else "$examCount exams"
    return "$courses · $exams"
}

private fun detailCountsLine(reported: Int, waiting: Int): String = when {
    reported == 0 && waiting == 0 -> "No marks yet"
    waiting == 0 -> "$reported reported"
    reported == 0 -> "$waiting waiting for marks"
    else -> "$reported reported · $waiting waiting"
}

private fun gradesCountsLine(courseCount: Int): String =
    if (courseCount == 1) "1 course" else "$courseCount courses"

private fun componentMeta(component: MarksComponent): String =
    listOf(component.academicPeriod, component.examType)
        .map { value -> value.trim() }
        .filter { value -> value.isNotEmpty() }
        .joinToString(" · ")

/** Spoken value of a mark, so no cell is ever read as a bare "NP" or dash. */
private fun spokenValue(cell: MarkCell): String = when (cell.status) {
    MarkCellStatus.SCORE -> cell.display.ifBlank { "no mark" }
    MarkCellStatus.OTHER -> cell.display.ifBlank { "no mark" }
    MarkCellStatus.NOT_PUBLISHED -> "not published"
    MarkCellStatus.EMPTY -> "no mark"
}

private fun markDescription(
    cell: MarkCell,
    examName: String,
    courseCode: String,
): String = "$examName, $courseCode: ${spokenValue(cell)}"

private fun scoreDescription(
    cell: MarkCell,
    examName: String,
    courseCode: String,
): String = "$examName, $courseCode: ${spokenValue(cell)}. Compare across courses"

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

private fun GradesError.message(): String = when (this) {
    GradesError.NETWORK ->
        "Couldn't reach AUMS. Check your connection and try again."

    GradesError.PORTAL_CHANGED ->
        "AUMS returned an unexpected grades page. The portal may have changed — try again in a bit."

    GradesError.SESSION_EXPIRED ->
        "Your AUMS session expired. Pull to refresh to sign in again."

    GradesError.SESSION_CONFLICT ->
        "Your AUMS account is active on another device. Sign out there, then try again."

    GradesError.UNKNOWN ->
        "Something went wrong while loading grades. Please try again."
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
