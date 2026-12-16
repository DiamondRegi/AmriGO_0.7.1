package dev.aums.blink.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The three destinations of the app, in bottom-bar order.
 * Icons come from material-icons-core only.
 */
enum class BlinkTab(
    val label: String,
    val icon: ImageVector,
) {
    Attendance(label = "Attendance", icon = Icons.Filled.CheckCircle),
    Marks(label = "Marks", icon = Icons.AutoMirrored.Filled.List),
    Settings(label = "Settings", icon = Icons.Filled.Settings),
}

/**
 * Phase 1 shell: top bar, three-tab bottom bar, and placeholder screens.
 *
 * Tab state is local and saveable — no navigation library yet, so a rotation
 * or process restore lands the student back on the tab they were on.
 */
@Composable
fun BlinkApp() {
    var selectedTab by rememberSaveable { mutableStateOf(BlinkTab.Attendance) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BlinkTopBar() },
        bottomBar = {
            BlinkBottomBar(
                selected = selectedTab,
                onSelect = { tab -> selectedTab = tab },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                BlinkTab.Attendance -> AttendanceScreen()
                BlinkTab.Marks -> MarksScreen()
                BlinkTab.Settings -> SettingsScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlinkTopBar() {
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "AUMS Blink",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(10.dp))
                    UnofficialBadge()
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
            ),
        )
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

/**
 * Quiet disclaimer required by the project rules: this is not an official Amrita app.
 * A single accent dot keeps it legible as a label rather than a button.
 */
@Composable
private fun UnofficialBadge() {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(MaterialTheme.colorScheme.tertiary, CircleShape),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Unofficial",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun BlinkBottomBar(
    selected: BlinkTab,
    onSelect: (BlinkTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        BlinkTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = {
                    Icon(
                        imageVector = tab.icon,
                        // The label below is always visible, so the icon needs no
                        // separate description for screen readers.
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Placeholder screens — Phase 1 shell only. No data, no sample values.
// ---------------------------------------------------------------------------

@Composable
private fun AttendanceScreen() {
    PhaseOneScreen(
        eyebrow = "Attendance",
        title = "Semester attendance",
        summary = "Course-wise classes held, classes attended, and the weighted total, read straight from AUMS.",
        icon = BlinkTab.Attendance.icon,
        statusTitle = "Waiting on the data layer",
        statusBody = "The screen is wired up. Course rows and totals will render here once the portal parser and cache arrive.",
        sections = listOf("Semester", "Courses", "Weighted total"),
    )
}

@Composable
private fun MarksScreen() {
    PhaseOneScreen(
        eyebrow = "Marks",
        title = "Published marks",
        summary = "Exam-wise marks for the selected semester, shown exactly as the portal publishes them.",
        icon = BlinkTab.Marks.icon,
        statusTitle = "Waiting on the data layer",
        statusBody = "The screen is wired up. Exam tables and per-course values will render here once the portal parser and cache arrive.",
        sections = listOf("Semester", "Exams", "Course columns"),
    )
}

@Composable
private fun SettingsScreen() {
    PhaseOneScreen(
        eyebrow = "Settings",
        title = "Account and app",
        summary = "Sign-in, the cached session, and how the app looks on your device.",
        icon = BlinkTab.Settings.icon,
        statusTitle = "Not configured yet",
        statusBody = "Credential storage, cache controls, and the theme preference arrive with the auth phase.",
        sections = listOf("Account", "Cache", "Appearance", "About"),
    )
}

/**
 * Shared layout for the three placeholder destinations: an eyebrow, a title,
 * one line of explanation, and a bordered status card. Deliberately flat —
 * hairline border, no elevation.
 */
@Composable
private fun PhaseOneScreen(
    eyebrow: String,
    title: String,
    summary: String,
    icon: ImageVector,
    statusTitle: String,
    statusBody: String,
    sections: List<String>,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        Text(
            text = eyebrow.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        ShellStatusCard(
            icon = icon,
            title = statusTitle,
            body = statusBody,
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = sections.joinToString(separator = "  ·  "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ShellStatusCard(
    icon: ImageVector,
    title: String,
    body: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
