package dev.aums.blink.ui.sites

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import dev.aums.blink.data.sites.AssignmentDetail
import dev.aums.blink.data.sites.AssignmentSummary
import dev.aums.blink.data.sites.CourseSite
import dev.aums.blink.data.sites.PendingSiteFile
import dev.aums.blink.data.sites.ResourceEntry
import dev.aums.blink.data.sites.SiteAttachment
import dev.aums.blink.data.sites.SiteSection
import dev.aums.blink.data.sites.SitesError
import dev.aums.blink.data.sites.SitesUiState
import dev.aums.blink.data.sites.sitesErrorMessage
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** User actions from the Sites UI. Kept in one holder so the screen stays state-hoisted. */
data class SitesActions(
    val ensureLoaded: () -> Unit,
    val refreshSites: () -> Unit,
    val openSite: (String) -> Unit,
    val closeSite: () -> Unit,
    val refreshSite: () -> Unit,
    val selectSection: (SiteSection) -> Unit,
    val refreshSection: () -> Unit,
    val openFolder: (ResourceEntry) -> Unit,
    val navigateResourceUp: () -> Unit,
    val openAssignment: (String) -> Unit,
    val closeAssignment: () -> Unit,
    val refreshAssignment: () -> Unit,
    val updateDraftText: (String) -> Unit,
    val addPendingFile: (String, String?, ByteArray) -> Unit,
    val removePendingFile: (String) -> Unit,
    val removeSubmittedAttachment: (SiteAttachment) -> Unit,
    val submitStep: () -> Unit,
    val openFile: (String, String) -> Unit,
    val openPendingFile: (String) -> Unit,
    val onFileOpenHandled: (Long, Boolean) -> Unit,
    val reportFileError: (String) -> Unit,
    val dismissFileError: () -> Unit,
)

private val CardShape = RoundedCornerShape(18.dp)
private val PanelShape = RoundedCornerShape(20.dp)
private val SegmentShape = RoundedCornerShape(12.dp)
private val PillShape = RoundedCornerShape(50)
private const val MAX_UPLOAD_BYTES = 25 * 1024 * 1024
private const val MAX_ATTACHMENTS = 5

private val FolderIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SiteFolder",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(10f, 4f)
            horizontalLineTo(4f)
            curveTo(2.9f, 4f, 2.01f, 4.9f, 2.01f, 6f)
            lineTo(2f, 18f)
            curveTo(2f, 19.1f, 2.9f, 20f, 4f, 20f)
            horizontalLineTo(20f)
            curveTo(21.1f, 20f, 22f, 19.1f, 22f, 18f)
            verticalLineTo(8f)
            curveTo(22f, 6.9f, 21.1f, 6f, 20f, 6f)
            horizontalLineTo(12f)
            lineTo(10f, 4f)
            close()
        }
    }.build()
}

private val FileIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SiteFile",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(6f, 2f)
            curveTo(4.9f, 2f, 4.01f, 2.9f, 4.01f, 4f)
            lineTo(4f, 20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(8f)
            lineTo(14f, 2f)
            horizontalLineTo(6f)
            close()
            moveTo(13f, 9f)
            verticalLineTo(3.5f)
            lineTo(18.5f, 9f)
            horizontalLineTo(13f)
            close()
        }
    }.build()
}

@Composable
fun SitesScreen(
    state: SitesUiState,
    actions: SitesActions,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        actions.ensureLoaded()
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                when (val picked = readPickedFile(context, uri)) {
                    is PickedFileResult.Success -> actions.addPendingFile(
                        picked.file.name,
                        picked.file.mimeType,
                        picked.file.bytes,
                    )

                    is PickedFileResult.Failure -> actions.reportFileError(picked.message)
                }
            }
        }
    }

    // Open a downloaded/previewed file with the device's document viewer. The
    // ViewModel receives the result so a missing viewer shows a clear message.
    LaunchedEffect(state.fileToOpen?.id) {
        val request = state.fileToOpen ?: return@LaunchedEffect
        val opened = runCatching {
            val raw = request.uri
            val uri = if (raw.startsWith("content://") || raw.startsWith("file://")) {
                Uri.parse(raw)
            } else {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.files",
                    File(raw),
                )
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, request.mimeType.ifBlank { "application/octet-stream" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri(request.name, uri)
            }
            context.startActivity(intent)
        }.isSuccess
        actions.onFileOpenHandled(request.id, opened)
    }

    BackHandler(enabled = state.selectedSite != null) {
        when {
            state.selectedAssignmentUrl != null -> {
                if (!state.isSubmitting) actions.closeAssignment()
            }

            state.section == SiteSection.RESOURCES && state.resourcePath.isNotEmpty() ->
                actions.navigateResourceUp()

            else -> if (!state.isSubmitting) actions.closeSite()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        state.fileError?.let { message ->
            FileErrorBanner(
                message = message,
                onDismiss = actions.dismissFileError,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                state.selectedSite == null -> SitesListPane(state, actions)
                state.selectedAssignmentUrl != null -> AssignmentDetailPane(
                    state = state,
                    actions = actions,
                    onPickFile = { filePicker.launch(arrayOf("*/*")) },
                )

                else -> SiteDetailPane(state, actions)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Sites list
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SitesListPane(
    state: SitesUiState,
    actions: SitesActions,
) {
    PullToRefreshBox(
        isRefreshing = state.isLoadingSites && state.terms.isNotEmpty(),
        onRefresh = actions.refreshSites,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                PaneHeader(
                    eyebrow = "COURSE SITES",
                    title = "Sites",
                    subtitle = "Resources and assignments from your AUMS courses.",
                    refreshing = state.isLoadingSites && state.terms.isNotEmpty(),
                    onRefresh = actions.refreshSites,
                )
            }

            when {
                state.isLoadingSites && state.terms.isEmpty() -> item(key = "loading") {
                    LoadingBlock("Loading course sites…")
                }

                state.sitesError != null && state.terms.isEmpty() -> item(key = "error") {
                    FullErrorBlock(
                        title = "Couldn't load course sites",
                        error = state.sitesError,
                        detail = state.sitesErrorMessage,
                        onRetry = actions.refreshSites,
                    )
                }

                state.terms.isEmpty() -> item(key = "empty") {
                    EmptyBlock(
                        title = "No course sites yet",
                        body = "Sites your AUMS account is enrolled in will appear here.",
                    )
                }

                else -> {
                    if (state.sitesError != null) {
                        item(key = "banner") {
                            InlineErrorBanner(
                                message = errorText(state.sitesError, state.sitesErrorMessage),
                                onRetry = actions.refreshSites,
                            )
                        }
                    }
                    state.terms.forEach { term ->
                        item(key = "term:${term.title}") {
                            TermHeader(title = term.title, count = term.sites.size)
                        }
                        items(
                            items = term.sites,
                            key = { site -> "site:${site.id}" },
                        ) { site ->
                            SiteCard(site = site, onClick = { actions.openSite(site.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    refreshing: Boolean,
    onRefresh: () -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
            }
            IconButton(onClick = onRefresh) {
                if (refreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TermHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = if (count == 1) "1 site" else "$count sites",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SiteCard(site: CourseSite, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = site.displayTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(10.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Site detail
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SiteDetailPane(
    state: SitesUiState,
    actions: SitesActions,
) {
    val site = state.selectedSite ?: return
    val tools = state.siteTools
    val listState = rememberLazyListState()
    val section = state.section

    LaunchedEffect(section, state.resourcePath) {
        listState.scrollToItem(0)
    }

    val refreshing = when (section) {
        SiteSection.RESOURCES ->
            (state.isLoadingTools || state.isLoadingResources) && state.resourceDirectory != null

        SiteSection.ASSIGNMENTS ->
            (state.isLoadingTools || state.isLoadingAssignments) && state.assignments != null
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            if (state.isLoadingTools) actions.refreshSite() else actions.refreshSection()
        },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "site-header") {
                SiteHeader(
                    site = site,
                    refreshing = state.isLoadingTools,
                    onBack = actions.closeSite,
                    onRefresh = actions.refreshSite,
                )
            }

            // Keep both sections reachable at all times, pinned while the
            // content below scrolls, without waiting for tool discovery.
            stickyHeader(key = "section-switcher") {
                SectionSwitcher(
                    selected = section,
                    onSelect = actions.selectSection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(vertical = 4.dp),
                )
            }

            if (state.toolsError != null &&
                (tools != null || section == SiteSection.RESOURCES)
            ) {
                item(key = "tools-banner") {
                    InlineErrorBanner(
                        message = errorText(state.toolsError, state.toolsErrorMessage),
                        onRetry = actions.refreshSite,
                    )
                }
            }

            when (section) {
                SiteSection.RESOURCES -> {
                    if (tools != null && tools.resourcesUrl == null && !state.isLoadingTools) {
                        item(key = "resources-unavailable") {
                            EmptyBlock(
                                title = "Resources aren't available here",
                                body = "This site doesn't include a Resources tool for your account.",
                            )
                        }
                    } else {
                        resourcesItems(state, actions)
                    }
                }

                SiteSection.ASSIGNMENTS -> {
                    when {
                        tools == null && state.isLoadingTools -> item(key = "assignments-opening") {
                            LoadingBlock("Loading assignments…")
                        }

                        tools == null && state.toolsError != null -> item(key = "assignments-tools-fail") {
                            FullErrorBlock(
                                title = "Couldn't load assignments",
                                error = state.toolsError,
                                detail = state.toolsErrorMessage,
                                onRetry = actions.refreshSite,
                            )
                        }

                        tools == null -> item(key = "assignments-wait") {
                            LoadingBlock("Loading assignments…")
                        }

                        tools.assignmentsUrl == null && state.isLoadingTools ->
                            item(key = "assignments-tools-wait") {
                                LoadingBlock("Loading assignments…")
                            }

                        tools.assignmentsUrl == null -> item(key = "assignments-unavailable") {
                            EmptyBlock(
                                title = "Assignments aren't available here",
                                body = "This site doesn't include an Assignments tool for your account.",
                            )
                        }

                        else -> assignmentsItems(state, actions)
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteHeader(
    site: CourseSite,
    refreshing: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to sites",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp),
        ) {
            Text(
                text = "COURSE SITE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = site.displayTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = site.termTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRefresh) {
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh site",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SectionSwitcher(
    selected: SiteSection,
    onSelect: (SiteSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            SiteSection.entries.forEach { section ->
                val isSelected = section == selected
                val label = when (section) {
                    SiteSection.RESOURCES -> "Resources"
                    SiteSection.ASSIGNMENTS -> "Assignments"
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .clip(SegmentShape)
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                Color.Transparent
                            },
                        )
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelect(section) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

private fun LazyListScope.resourcesItems(
    state: SitesUiState,
    actions: SitesActions,
) {
    item(key = "resource-path") {
        ResourcePathBar(
            path = state.resourcePath,
            onNavigateUp = actions.navigateResourceUp,
        )
    }

    val directory = state.resourceDirectory
    if (state.resourceError != null && directory != null) {
        item(key = "resource-error") {
            InlineErrorBanner(
                message = errorText(state.resourceError, state.resourceErrorMessage),
                onRetry = actions.refreshSection,
            )
        }
    }

    when {
        directory == null && state.resourceError != null -> item(key = "resource-fail") {
            FullErrorBlock(
                title = "Couldn't load resources",
                error = state.resourceError,
                detail = state.resourceErrorMessage,
                onRetry = actions.refreshSection,
            )
        }

        directory == null -> item(key = "resource-loading") {
            LoadingBlock("Loading resources…")
        }

        directory.entries.isEmpty() -> item(key = "resource-empty") {
            EmptyBlock(
                title = "Nothing here yet",
                body = if (state.resourcePath.isEmpty()) {
                    "No resource files have been shared on this site."
                } else {
                    "This folder is empty."
                },
            )
        }

        else -> items(
            items = directory.entries,
            key = { entry -> "resource:${entry.url}" },
        ) { entry ->
            ResourceRow(
                entry = entry,
                downloading = state.isDownloadingUrl == entry.url,
                onClick = {
                    if (entry.isFolder) {
                        actions.openFolder(entry)
                    } else {
                        actions.openFile(entry.url, entry.name)
                    }
                },
            )
        }
    }
}

@Composable
private fun ResourcePathBar(
    path: String,
    onNavigateUp: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "RESOURCES",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = if (path.isBlank()) {
                    "All files"
                } else {
                    "Resources / " + path.split('/').joinToString(" / ")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (path.isNotBlank()) {
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onNavigateUp) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("Up")
            }
        }
    }
}

@Composable
private fun ResourceRow(
    entry: ResourceEntry,
    downloading: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(enabled = !downloading, onClick = onClick),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (entry.isFolder) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (entry.isFolder) FolderIcon else FileIcon,
                        contentDescription = null,
                        tint = if (entry.isFolder) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (entry.isFolder) "Folder" else "Tap to open",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (downloading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun LazyListScope.assignmentsItems(
    state: SitesUiState,
    actions: SitesActions,
) {
    item(key = "assignments-label") {
        Text(
            text = "ASSIGNMENTS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
        )
    }

    val assignments = state.assignments
    if (state.assignmentsError != null && assignments != null) {
        item(key = "assignments-error") {
            InlineErrorBanner(
                message = errorText(state.assignmentsError, state.assignmentsErrorMessage),
                onRetry = actions.refreshSection,
            )
        }
    }

    when {
        assignments == null && state.assignmentsError != null -> item(key = "assignments-fail") {
            FullErrorBlock(
                title = "Couldn't load assignments",
                error = state.assignmentsError,
                detail = state.assignmentsErrorMessage,
                onRetry = actions.refreshSection,
            )
        }

        assignments == null -> item(key = "assignments-loading") {
            LoadingBlock("Loading assignments…")
        }

        assignments.isEmpty() -> item(key = "assignments-empty") {
            EmptyBlock(
                title = "No assignments yet",
                body = "Assignments posted on this site will appear here.",
            )
        }

        else -> itemsIndexed(
            items = assignments,
            key = { _, assignment -> "assignment:${assignment.detailUrl}" },
        ) { _, assignment ->
            AssignmentCard(
                assignment = assignment,
                onClick = { actions.openAssignment(assignment.detailUrl) },
            )
        }
    }
}

@Composable
private fun AssignmentCard(
    assignment: AssignmentSummary,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable(onClick = onClick),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = assignment.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(status = assignment.status)
                    if (assignment.dueDate.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Filled.DateRange,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = assignment.dueDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusChip(status: String) {
    val text = status.trim().ifBlank { "Status unavailable" }
    val submitted = text.startsWith("Submitted", ignoreCase = true)
    val draft = text.contains("Draft", ignoreCase = true)
    val container = when {
        submitted -> MaterialTheme.colorScheme.primaryContainer
        draft -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when {
        submitted -> MaterialTheme.colorScheme.onPrimaryContainer
        draft -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = PillShape,
        color = container,
        contentColor = content,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------------------
// Assignment detail & submission
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssignmentDetailPane(
    state: SitesUiState,
    actions: SitesActions,
    onPickFile: () -> Unit,
) {
    val detail = state.assignmentDetail
    val summary = state.assignments?.firstOrNull { assignment ->
        assignment.detailUrl == state.selectedAssignmentUrl
    }
    val listState = rememberLazyListState()
    var showSubmitDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.selectedAssignmentUrl) {
        listState.scrollToItem(0)
        showSubmitDialog = false
    }

    if (showSubmitDialog && detail != null) {
        AlertDialog(
            onDismissRequest = {
                if (!state.isSubmitting) showSubmitDialog = false
            },
            title = { Text("Confirm final submission?") },
            text = {
                Text(
                    "This is the final submission for \"${detail.title}\". " +
                        "It will be sent to AUMS and you may not be able to edit it afterwards.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSubmitDialog = false
                        actions.submitStep()
                    },
                    enabled = !state.isSubmitting,
                ) {
                    Text("Confirm Submit")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSubmitDialog = false },
                    enabled = !state.isSubmitting,
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    PullToRefreshBox(
        isRefreshing = state.isLoadingAssignment && detail != null,
        onRefresh = actions.refreshAssignment,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "assignment-header") {
                AssignmentHeader(
                    eyebrow = "${state.selectedSite?.courseCode ?: "SITE"} · ASSIGNMENT",
                    title = detail?.title ?: summary?.title ?: "Assignment",
                    status = detail?.status ?: summary?.status.orEmpty(),
                    refreshing = state.isLoadingAssignment,
                    submitting = state.isSubmitting,
                    onBack = actions.closeAssignment,
                    onRefresh = actions.refreshAssignment,
                )
            }

            if (state.assignmentError != null && detail != null) {
                item(key = "assignment-banner") {
                    InlineErrorBanner(
                        message = errorText(state.assignmentError, state.assignmentErrorMessage),
                        onRetry = actions.refreshAssignment,
                    )
                }
            }

            when {
                detail == null && state.assignmentError != null -> item(key = "assignment-fail") {
                    FullErrorBlock(
                        title = "Couldn't load this assignment",
                        error = state.assignmentError,
                        detail = state.assignmentErrorMessage,
                        onRetry = actions.refreshAssignment,
                    )
                }

                detail == null -> item(key = "assignment-loading") {
                    LoadingBlock("Loading assignment…")
                }

                else -> assignmentDetailItems(
                    state = state,
                    detail = detail,
                    actions = actions,
                    onPickFile = onPickFile,
                    onRequestSubmit = {
                        if (state.submitArmed) {
                            showSubmitDialog = true
                        } else {
                            actions.submitStep()
                        }
                    },
                )
            }
        }
    }
}

private fun LazyListScope.assignmentDetailItems(
    state: SitesUiState,
    detail: AssignmentDetail,
    actions: SitesActions,
    onPickFile: () -> Unit,
    onRequestSubmit: () -> Unit,
) {
    item(key = "assignment-summary") {
        AssignmentSummaryCard(detail)
    }

    if (detail.actionErrors.isNotEmpty()) {
        item(key = "portal-errors") {
            InlineErrorBanner(
                message = detail.actionErrors.joinToString("\n"),
                onRetry = null,
            )
        }
    }

    if (state.submissionError != null) {
        item(key = "submission-error") {
            InlineErrorBanner(
                message = state.submissionError,
                onRetry = null,
            )
        }
    }

    if (detail.instructions.isNotBlank()) {
        item(key = "instructions") {
            SectionCard(title = "INSTRUCTIONS") {
                Text(
                    text = detail.instructions,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    if (detail.additionalResources.isNotEmpty()) {
        item(key = "extra-resources") {
            AttachmentsCard(
                title = "ADDITIONAL RESOURCES",
                attachments = detail.additionalResources,
                downloadingUrl = state.isDownloadingUrl,
                enabled = !state.isSubmitting,
                onOpen = actions.openFile,
            )
        }
    }

    val visibleSubmitted = detail.submissionAttachments.filterNot { attachment ->
        attachment.removeId in state.removedAttachmentIds
    }

    if (detail.submissionAttachments.isNotEmpty()) {
        item(key = "submitted-files") {
            AttachmentsCard(
                title = "SUBMITTED FILES",
                attachments = visibleSubmitted,
                downloadingUrl = state.isDownloadingUrl,
                enabled = !state.isSubmitting,
                canRemove = detail.canSubmit && detail.submissionForm != null,
                emptyMessage = "No attachments yet. Choose a replacement file below, then tap Submit to save your draft.",
                onOpen = actions.openFile,
                onRemove = actions.removeSubmittedAttachment,
            )
        }
    }

    if (state.removedAttachmentIds.isNotEmpty()) {
        item(key = "staged-removal-notice") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Removed files are hidden for now. Attach a replacement file, then tap Submit to save your draft.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    if (detail.allowTextSubmission) {
        item(key = "submission-text") {
            SectionCard(title = "SUBMISSION TEXT") {
                OutlinedTextField(
                    value = state.draftText,
                    onValueChange = actions.updateDraftText,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isSubmitting,
                    label = { Text("Write your submission") },
                    minLines = 4,
                    maxLines = 10,
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }
    }

    if (detail.submissionForm != null && detail.canSubmit) {
        item(key = "upload-files") {
            PendingFilesCard(
                pendingFiles = state.pendingFiles,
                existingCount = visibleSubmitted.size,
                isSubmitting = state.isSubmitting,
                downloadingKey = state.isDownloadingUrl,
                onPickFile = onPickFile,
                onOpenPending = actions.openPendingFile,
                onRemovePending = actions.removePendingFile,
            )
        }
    }

    if (state.submissionNotice != null) {
        item(key = "submission-notice") {
            SuccessBanner(state.submissionNotice)
        }
    }

    item(key = "submit-panel") {
        SubmitPanel(
            detail = detail,
            isLoading = state.isLoadingAssignment,
            isSubmitting = state.isSubmitting,
            enabled = !state.isSubmitting,
            submitArmed = state.submitArmed,
            onSubmit = onRequestSubmit,
        )
    }
}

@Composable
private fun AssignmentHeader(
    eyebrow: String,
    title: String,
    status: String,
    refreshing: Boolean,
    submitting: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        IconButton(onClick = onBack, enabled = !submitting) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to assignments",
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 8.dp),
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            if (status.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                StatusChip(status = status)
            }
        }
        IconButton(onClick = onRefresh, enabled = !submitting) {
            if (refreshing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh assignment",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AssignmentSummaryCard(detail: AssignmentDetail) {
    val rows = buildList {
        detail.dueDate?.let { add("Due" to it) }
        detail.submittedDate?.let { add("Submitted" to it) }
        detail.submittedBy?.let { add("Student" to it) }
        detail.resubmissionsAllowed?.let { add("Resubmissions allowed" to it) }
        detail.acceptResubmissionUntil?.let { add("Accept resubmission until" to it) }
        detail.gradeScale?.let { add("Grade scale" to it) }
    }
    if (rows.isEmpty()) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.42f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(0.58f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = PanelShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun AttachmentsCard(
    title: String,
    attachments: List<SiteAttachment>,
    downloadingUrl: String?,
    enabled: Boolean,
    canRemove: Boolean = false,
    emptyMessage: String? = null,
    onOpen: (String, String) -> Unit,
    onRemove: ((SiteAttachment) -> Unit)? = null,
) {
    SectionCard(title = title) {
        Column {
            if (attachments.isEmpty() && !emptyMessage.isNullOrBlank()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            attachments.forEachIndexed { index, attachment ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                val downloading = downloadingUrl == attachment.url
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled && !downloading) {
                            onOpen(attachment.url, attachment.name)
                        }
                        .padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = FileIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = attachment.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        attachment.meta?.takeIf { it.isNotBlank() }?.let { meta ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (downloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    if (canRemove && attachment.removeId != null && onRemove != null) {
                        IconButton(
                            onClick = { onRemove(attachment) },
                            enabled = enabled && !downloading,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Remove ${attachment.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingFilesCard(
    pendingFiles: List<PendingSiteFile>,
    existingCount: Int,
    isSubmitting: Boolean,
    downloadingKey: String?,
    onPickFile: () -> Unit,
    onOpenPending: (String) -> Unit,
    onRemovePending: (String) -> Unit,
) {
    val total = existingCount + pendingFiles.size
    val canAddMore = total < MAX_ATTACHMENTS && !isSubmitting

    SectionCard(title = "ATTACHMENTS (${total.coerceAtMost(MAX_ATTACHMENTS)}/$MAX_ATTACHMENTS)") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (pendingFiles.isEmpty()) {
                Text(
                    text = "Choose files to upload with your draft. Tap a chosen file to preview it before submitting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            pendingFiles.forEach { file ->
                val downloading = downloadingKey == "pending:${file.id}"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(enabled = !isSubmitting && !downloading) {
                            onOpenPending(file.id)
                        }
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (downloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = FileIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Tap to preview · uploads with your draft",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { onRemovePending(file.id) },
                        enabled = !isSubmitting,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove ${file.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Button(
                onClick = onPickFile,
                enabled = canAddMore,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) {
                Text(
                    text = if (total >= MAX_ATTACHMENTS) {
                        "Up to $MAX_ATTACHMENTS files"
                    } else {
                        "Choose file"
                    },
                )
            }
        }
    }
}

@Composable
private fun SubmitPanel(
    detail: AssignmentDetail,
    isLoading: Boolean,
    isSubmitting: Boolean,
    enabled: Boolean,
    submitArmed: Boolean,
    onSubmit: () -> Unit,
) {
    val formReady = detail.submissionForm != null && detail.canSubmit
    if (!formReady) {
        val submitted = detail.status.trim().startsWith("Submitted", ignoreCase = true)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = PanelShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = when {
                        isLoading -> "Checking submission options…"
                        submitted -> "Submission recorded"
                        else -> "Submission unavailable"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        isLoading ->
                            "Refreshing this assignment with AUMS before enabling submission."

                        submitted ->
                            "This assignment shows as submitted on AUMS. No further changes are open here."

                        else -> "AUMS isn't accepting a submission for this assignment right now."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    if (submitArmed) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Draft saved. Tap Final Submit to review and confirm. Editing text or changing files starts a new draft step.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    Button(
        onClick = onSubmit,
        enabled = enabled && !isSubmitting,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = if (submitArmed) {
            ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            )
        } else {
            ButtonDefaults.buttonColors()
        },
    ) {
        if (isSubmitting) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = if (submitArmed) {
                    MaterialTheme.colorScheme.onTertiary
                } else {
                    MaterialTheme.colorScheme.onPrimary
                },
            )
            Spacer(Modifier.width(10.dp))
            Text(if (submitArmed) "Submitting…" else "Saving draft…")
        } else {
            Text(if (submitArmed) "Final Submit" else "Submit")
        }
    }
    if (!submitArmed) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "First tap saves your draft to AUMS. You'll review it and confirm before final submission.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------
// Shared states & banners
// ---------------------------------------------------------------------------

@Composable
private fun LoadingBlock(message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FullErrorBlock(
    title: String,
    error: SitesError,
    detail: String?,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = errorText(error, detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) {
            Text("Try again")
        }
    }
}

@Composable
private fun EmptyBlock(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun InlineErrorBanner(
    message: String,
    onRetry: (() -> Unit)?,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                Spacer(Modifier.width(4.dp))
                TextButton(onClick = onRetry) {
                    Text("Retry", color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}

@Composable
private fun FileErrorBanner(
    message: String,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SuccessBanner(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

private fun errorText(error: SitesError?, detail: String?): String {
    val safeError = error ?: SitesError.UNKNOWN
    return sitesErrorMessage(safeError, detail)
}

// ---------------------------------------------------------------------------
// File picker helpers
// ---------------------------------------------------------------------------

private data class PickedFile(
    val name: String,
    val mimeType: String?,
    val bytes: ByteArray,
)

private sealed interface PickedFileResult {
    data class Success(val file: PickedFile) : PickedFileResult
    data class Failure(val message: String) : PickedFileResult
}

private suspend fun readPickedFile(context: Context, uri: Uri): PickedFileResult =
    withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val name = displayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                ?: "file"
            val mimeType = resolver.getType(uri)?.takeIf { it.isNotBlank() }
            val stream = resolver.openInputStream(uri)
                ?: return@withContext PickedFileResult.Failure(
                    "Couldn't open that file. Try choosing it again.",
                )
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            stream.use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_UPLOAD_BYTES) {
                        return@withContext PickedFileResult.Failure(
                            "That file is larger than 25 MB. Choose a smaller file.",
                        )
                    }
                    out.write(buffer, 0, read)
                }
            }
            PickedFileResult.Success(
                PickedFile(name = name, mimeType = mimeType, bytes = out.toByteArray()),
            )
        } catch (_: SecurityException) {
            PickedFileResult.Failure("Couldn't read that file. Try choosing it again.")
        } catch (_: Exception) {
            PickedFileResult.Failure("Couldn't read that file. Try choosing it again.")
        }
    }

private fun displayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0) cursor.getString(index)?.takeIf { it.isNotBlank() } else null
        } else {
            null
        }
    }
}.getOrNull()
