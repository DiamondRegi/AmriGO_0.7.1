package dev.aums.blink.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.aums.blink.R
import dev.aums.blink.data.profile.ProgramBranchFormatter
import dev.aums.blink.data.profile.StudentProfile
import dev.aums.blink.ui.components.StudentAvatar
import dev.aums.blink.ui.theme.AmriGo
import dev.aums.blink.ui.theme.AmriGoType
import kotlinx.coroutines.flow.collect
import kotlin.math.roundToInt

/** Center of the fixed top-bar avatar in root coordinates, for Home's collapsing avatar. */
internal val LocalBlinkTopBarAvatarCenter = compositionLocalOf<Offset?> { null }

/**
 * Shared geometry for Home's hero avatar, which flies from the hero slot into
 * the fixed top-bar avatar slot while the Home list scrolls. Hoisted to the app
 * shell so the overlay can draw above the fixed bar.
 */
internal class HomeAvatarFlightState {
    var active by mutableStateOf(false)
    var startCenter by mutableStateOf<Offset?>(null)
    var progress by mutableStateOf(0f)
}

internal val LocalHomeAvatarFlight = compositionLocalOf<HomeAvatarFlightState?> { null }

/**
 * True only while the pager is parked on Home (not mid-swipe and not while a
 * tab change is still animating). Home's avatar measurement and flight state
 * are gated on this so off-screen pager coordinates never leak into the top bar.
 */
internal val LocalBlinkHomeSettled = compositionLocalOf { false }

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
 * Signed-in shell: swipeable tab pager behind a floating pill tab bar that
 * shrinks while content scrolls, plus the profile menu sheet. Settings opens
 * as a full-screen detail route from the profile menu with its own back arrow.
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

    // Hoisted above the settings branch so Home's scroll collapse state survives
    // a trip into Settings and back without a stale top-bar frame.
    val avatarFlight = remember { HomeAvatarFlightState() }
    var homeTitleCollapsed by remember { mutableStateOf(false) }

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
        val pagerState = rememberPagerState(
            initialPage = selectedTab.ordinal,
            pageCount = { BlinkTab.entries.size },
        )
        var pendingProgrammaticPage by remember { mutableStateOf<Int?>(null) }

        val density = LocalDensity.current
        val shrinkThresholdPx = remember(density) { with(density) { 24.dp.toPx() } }
        val shrinkState = remember(shrinkThresholdPx) {
            TabBarShrinkState(shrinkThresholdPx)
        }
        val compactState = remember { mutableStateOf(false) }
        val nestedScrollConnection = remember(shrinkThresholdPx) {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (consumed.y != 0f) {
                        compactState.value = shrinkState.onVerticalScroll(consumed.y)
                    }
                    return Offset.Zero
                }
            }
        }
        val navBarBottom = WindowInsets.navigationBars
            .asPaddingValues()
            .calculateBottomPadding()
        val tabBarBottomInset = blinkTabBarBottomInset(navBarBottom)
        val compact = compactState.value
        var topBarAvatarCenter by remember { mutableStateOf<Offset?>(null) }
        val pagerSettledOnHome by remember(pagerState) {
            derivedStateOf {
                pagerState.settledPage == BlinkTab.Home.ordinal &&
                    pagerState.currentPage == BlinkTab.Home.ordinal &&
                    pagerState.currentPageOffsetFraction == 0f
            }
        }
        val homeSettled = selectedTab == BlinkTab.Home && pagerSettledOnHome
        val onHome = selectedTab == BlinkTab.Home
        val homeAvatarProgress = if (onHome) {
            avatarFlight.progress.coerceIn(0f, 1f)
        } else {
            0f
        }
        val overlayAvailable = homeSettled &&
            avatarFlight.active &&
            avatarFlight.startCenter != null
        val showHomeOverlay = overlayAvailable &&
            homeAvatarProgress > 0.01f &&
            homeAvatarProgress < 0.99f
        val showTopBarAvatar = !onHome ||
            homeAvatarProgress >= 0.99f ||
            (homeAvatarProgress > 0.01f && !overlayAvailable)
        // Hysteresis keeps the title from jittering when slow scrolling wavers
        // around the collapse boundary; the visual change itself is a short
        // time-based tween so it never lingers half-faded during a slow scroll.
        LaunchedEffect(onHome, homeAvatarProgress) {
            if (!onHome) return@LaunchedEffect
            if (homeAvatarProgress >= 0.5f) {
                homeTitleCollapsed = true
            } else if (homeAvatarProgress <= 0.3f) {
                homeTitleCollapsed = false
            }
        }
        val titleTarget = if (!onHome || homeTitleCollapsed) 1f else 0f
        val topBarTitleProgress by animateFloatAsState(
            targetValue = titleTarget,
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
            label = "homeTopBarTitle",
        )
        val gearAlpha = (1f - topBarTitleProgress / 0.5f).coerceIn(0f, 1f)
        // Leaving Home hides the flight overlay, but keeps the last Home scroll
        // progress so returning to Home shows the correct top-bar state at once
        // instead of waiting for the pager animation to finish.
        SideEffect {
            if (!homeSettled) {
                avatarFlight.active = false
                avatarFlight.startCenter = null
            }
        }

        // Tab clicks/deep links drive the pager; stopped swipes reconcile back.
        LaunchedEffect(selectedTab) {
            shrinkState.reset()
            compactState.value = false
            val target = selectedTab.ordinal
            if (pagerState.isScrollInProgress) return@LaunchedEffect
            if (pagerState.currentPage == target &&
                pagerState.currentPageOffsetFraction == 0f
            ) {
                return@LaunchedEffect
            }
            pendingProgrammaticPage = target
            try {
                pagerState.animateScrollToPage(target)
            } finally {
                pendingProgrammaticPage = null
            }
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.currentPage }.collect { page ->
                if (pendingProgrammaticPage == null) {
                    val tab = BlinkTab.entries.getOrNull(page) ?: return@collect
                    if (selectedTab != tab) selectedTab = tab
                }
            }
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.isScrollInProgress }.collect { scrolling ->
                if (!scrolling && pendingProgrammaticPage == null) {
                    val tab = BlinkTab.entries.getOrNull(pagerState.currentPage)
                        ?: return@collect
                    if (selectedTab != tab) selectedTab = tab
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AmriGo.Surface),
            ) {
                // Shared top bar stays fixed while the pages below swipe.
                AmriGoTopBar(
                    name = displayName,
                    photo = photo,
                    showAvatar = showTopBarAvatar,
                    titleProgress = topBarTitleProgress,
                    gearAlpha = gearAlpha,
                    gearInsetDp = (1f - topBarTitleProgress) * 48f,
                    onOpenProfile = { showProfileSheet = true },
                    onOpenSettings = { showSettings = true },
                    onAvatarPositioned = { center ->
                        if (topBarAvatarCenter != center) topBarAvatarCenter = center
                    },
                )
                CompositionLocalProvider(
                    LocalBlinkTabBarBottomInset provides tabBarBottomInset,
                    LocalBlinkTopBarAvatarCenter provides topBarAvatarCenter,
                    LocalHomeAvatarFlight provides avatarFlight,
                    LocalBlinkHomeSettled provides homeSettled,
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .nestedScroll(nestedScrollConnection),
                    ) { page ->
                        val tab = BlinkTab.entries[page]
                        CompositionLocalProvider(
                            LocalBlinkTabActive provides (selectedTab == tab),
                        ) {
                            when (tab) {
                                BlinkTab.Home -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    homeContent(
                                        { showProfileSheet = true },
                                        { selected -> selectedTab = selected },
                                    )
                                }

                                BlinkTab.Attendance -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    attendanceContent()
                                }

                                BlinkTab.Marks -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    marksContent()
                                }

                                BlinkTab.Sites -> Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(AmriGo.Surface),
                                ) {
                                    sitesContent()
                                }
                            }
                        }
                    }
                }
            }

            if (showHomeOverlay) {
                HomeFlyingAvatar(
                    flight = avatarFlight,
                    endCenter = topBarAvatarCenter,
                    photo = photo,
                    name = displayName,
                    onOpenProfile = { showProfileSheet = true },
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }

            BlinkTabBar(
                selected = selectedTab,
                position = {
                    pagerState.currentPage + pagerState.currentPageOffsetFraction
                },
                isScrollInProgress = { pagerState.isScrollInProgress },
                compact = compact,
                onSelect = { tab -> selectedTab = tab },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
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
private fun HomeFlyingAvatar(
    flight: HomeAvatarFlightState,
    endCenter: Offset?,
    photo: ByteArray?,
    name: String,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val start = flight.startCenter
    if (!flight.active || start == null || endCenter == null) return
    val progress = flight.progress
    if (progress <= 0.01f) return
    val density = LocalDensity.current
    val avatarSizePx = with(density) { 96.dp.toPx() }
    Box(
        modifier = modifier
            .offset {
                val p = flight.progress
                val startX = start.x
                val startY = start.y
                val centerX = startX + (endCenter.x - startX) * p
                val centerY = startY + (endCenter.y - startY) * p
                IntOffset(
                    (centerX - avatarSizePx / 2f).roundToInt(),
                    (centerY - avatarSizePx / 2f).roundToInt(),
                )
            }
            .size(96.dp)
            .graphicsLayer {
                val progress = flight.progress
                val scale = 1f + (36f / 96f - 1f) * progress
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onOpenProfile)
            .semantics { contentDescription = "Open profile menu" },
    ) {
        StudentAvatar(photo = photo, name = name, size = 96.dp)
    }
}

@Composable
private fun AmriGoTopBar(
    name: String,
    photo: ByteArray?,
    showAvatar: Boolean,
    titleProgress: Float,
    gearAlpha: Float,
    gearInsetDp: Float,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onAvatarPositioned: (Offset) -> Unit,
) {
    val brandAlpha = (1f - titleProgress / 0.45f).coerceIn(0f, 1f)
    val nameAlpha = ((titleProgress - 0.45f) / 0.55f).coerceIn(0f, 1f)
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
            Box(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AmriGO",
                    style = AmriGoType.Wordmark,
                    color = AmriGo.OnSurface,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = brandAlpha
                        translationY = -titleProgress * 10.dp.toPx()
                    },
                )
                Text(
                    text = name,
                    style = AmriGoType.Wordmark,
                    color = AmriGo.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = nameAlpha
                        translationY = (1f - titleProgress) * 10.dp.toPx()
                    },
                )
            }
        }
        Box(
            modifier = Modifier
                .width(88.dp)
                .height(40.dp),
        ) {
            if (gearAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = gearInsetDp.dp)
                        .size(40.dp)
                        .graphicsLayer {
                            alpha = gearAlpha
                            val scale = 0.7f + 0.3f * gearAlpha
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenSettings)
                        .semantics { contentDescription = "Open settings" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = AmriGo.OnSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(36.dp)
                    .onGloballyPositioned { coords ->
                        onAvatarPositioned(coords.boundsInRoot().center)
                    }
                    .then(
                        if (showAvatar) {
                            Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button, onClick = onOpenProfile)
                                .semantics { contentDescription = "Open profile menu" }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                if (showAvatar) {
                    StudentAvatar(photo = photo, name = name, size = 36.dp)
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
