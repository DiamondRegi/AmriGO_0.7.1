package dev.aums.blink.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.aums.blink.R
import dev.aums.blink.data.profile.ProgramBranchFormatter
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.ui.components.StudentAvatar
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType

/** Small custom book icon for Sites; material-icons-core has no book glyph. */
private val SitesBookIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "SitesBook",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(fill = SolidColor(Color.Black)) {
            moveTo(18f, 2f)
            horizontalLineTo(6f)
            curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
            verticalLineToRelative(16f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(4f)
            curveTo(20f, 2.9f, 19.1f, 2f, 18f, 2f)
            close()
            moveTo(6f, 4f)
            horizontalLineTo(11f)
            verticalLineTo(12f)
            lineTo(8.5f, 10.5f)
            lineTo(6f, 12f)
            verticalLineTo(4f)
            close()
        }
    }.build()
}

/**
 * The four destinations of the app, in bottom-bar order.
 * Home is the new landing tab; Settings moved behind the profile avatar.
 */
enum class BlinkTab(
    val label: String,
    val icon: ImageVector,
) {
    Home(label = "Home", icon = Icons.Filled.Home),
    Attendance(label = "Attendance", icon = Icons.Filled.CheckCircle),
    Marks(label = "Marks", icon = Icons.AutoMirrored.Filled.List),
    Sites(label = "Sites", icon = SitesBookIcon),
}

/**
 * Signed-in shell: floating name-pill bottom navigation, profile menu sheet,
 * and the destination screens. Settings opens as a full-screen detail route
 * from the profile menu with its own back arrow.
 */
@Composable
fun BlinkApp(
    profile: StudentProfile?,
    photo: ByteArray?,
    username: String,
    semesterLabel: String?,
    onLogout: () -> Unit,
    homeContent: @Composable (
        onOpenProfile: () -> Unit,
        onOpenSettings: () -> Unit,
        onSelectTab: (BlinkTab) -> Unit,
    ) -> Unit,
    attendanceContent: @Composable () -> Unit,
    marksContent: @Composable () -> Unit,
    sitesContent: @Composable () -> Unit,
    settingsContent: @Composable (
        onBack: () -> Unit,
        onOpenProfile: () -> Unit,
    ) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(BlinkTab.Home) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }

    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: username

    if (showSettings) {
        BackHandler { showSettings = false }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AmriGo.Surface),
        ) {
            settingsContent(
                { showSettings = false },
                { showProfileSheet = true },
            )
        }
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = AmriGo.Surface,
            contentColor = AmriGo.OnSurface,
            topBar = {
                if (selectedTab != BlinkTab.Home) {
                    AmriGoTopBar(
                        name = displayName,
                        photo = photo,
                        onOpenProfile = { showProfileSheet = true },
                    )
                }
            },
            bottomBar = {
                NamePillBar(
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
                    BlinkTab.Home -> homeContent(
                        { showProfileSheet = true },
                        { showSettings = true },
                        { tab -> selectedTab = tab },
                    )

                    BlinkTab.Attendance -> attendanceContent()
                    BlinkTab.Marks -> marksContent()
                    BlinkTab.Sites -> sitesContent()
                }
            }
        }
    }

    if (showProfileSheet) {
        ProfileMenuSheet(
            profile = profile,
            photo = photo,
            username = username,
            semesterLabel = semesterLabel,
            onDismiss = { showProfileSheet = false },
            onOpenSettings = {
                showProfileSheet = false
                showSettings = true
            },
            onLogout = {
                showProfileSheet = false
                onLogout()
            },
        )
    }
}

@Composable
private fun AmriGoTopBar(
    name: String,
    photo: ByteArray?,
    onOpenProfile: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AmriGo.Surface)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.amrigo_emblem),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = name,
                style = AmriGoType.Wordmark,
                color = AmriGo.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onOpenProfile)
                .semantics { contentDescription = "Open profile menu" },
        ) {
            StudentAvatar(photo = photo, name = name, size = 36.dp)
        }
    }
}

@Composable
private fun NamePillBar(
    selected: BlinkTab,
    onSelect: (BlinkTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(50),
            color = AmriGo.SurfaceContainer,
            contentColor = AmriGo.OnSurface,
            border = BorderStroke(1.dp, AmriGo.Outline),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BlinkTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    Surface(
                        onClick = { onSelect(tab) },
                        modifier = Modifier.animateContentSize(),
                        shape = RoundedCornerShape(50),
                        color = if (isSelected) {
                            AmriGo.Primary.copy(alpha = 0.15f)
                        } else {
                            Color.Transparent
                        },
                        contentColor = if (isSelected) AmriGo.Primary else AmriGo.OnSurfaceVariant,
                        border = if (isSelected) {
                            BorderStroke(1.dp, AmriGo.Primary.copy(alpha = 0.30f))
                        } else {
                            null
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = if (isSelected) null else tab.label,
                                modifier = Modifier.size(18.dp),
                            )
                            if (isSelected) {
                                Text(
                                    text = tab.label,
                                    style = AmriGoType.Chip,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileMenuSheet(
    profile: StudentProfile?,
    photo: ByteArray?,
    username: String,
    semesterLabel: String?,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onLogout: () -> Unit,
) {
    val displayName = profile?.name?.takeIf { it.isNotBlank() } ?: username
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AmriGo.SurfaceContainer,
        contentColor = AmriGo.OnSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .background(AmriGo.Outline, RoundedCornerShape(50)),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StudentAvatar(photo = photo, name = displayName, size = 56.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = displayName,
                        style = AmriGoType.Wordmark,
                        color = AmriGo.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!profile?.rollNumber.isNullOrBlank()) {
                        Text(
                            text = profile?.rollNumber.orEmpty(),
                            style = AmriGoType.Mono,
                            color = AmriGo.OnSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (!profile?.programBranch.isNullOrBlank()) {
                            Text(
                                text = ProgramBranchFormatter.format(
                                    profile?.programBranch.orEmpty(),
                                ),
                                style = AmriGoType.Caption,
                                color = AmriGo.OnSurfaceVariant,
                            )
                        }
                        if (!semesterLabel.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = AmriGo.Primary.copy(alpha = 0.15f),
                                contentColor = AmriGo.Primary,
                                border = BorderStroke(
                                    1.dp,
                                    AmriGo.Primary.copy(alpha = 0.30f),
                                ),
                            ) {
                                Text(
                                    text = semesterLabel,
                                    style = AmriGoType.Chip,
                                    modifier = Modifier.padding(
                                        horizontal = 8.dp,
                                        vertical = 2.dp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetAction(
                    label = "Settings",
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings,
                )
                SheetAction(
                    label = "Log out",
                    icon = Icons.AutoMirrored.Filled.ExitToApp,
                    danger = true,
                    onClick = onLogout,
                )
            }
        }
    }
}

@Composable
private fun SheetAction(
    label: String,
    icon: ImageVector,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = if (danger) AmriGo.Danger else AmriGo.OnSurface
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = if (danger) AmriGo.Danger.copy(alpha = 0.10f) else AmriGo.Surface,
        contentColor = accent,
        border = BorderStroke(
            1.dp,
            if (danger) AmriGo.Danger.copy(alpha = 0.30f) else AmriGo.Outline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (danger) AmriGo.Danger else AmriGo.OnSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = label,
                    style = AmriGoType.Label,
                    color = accent,
                )
            }
            if (!danger) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = AmriGo.OnSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
