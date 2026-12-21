package dev.aums.blink.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.aums.blink.ui.theme.AmriGo

/**
 * Pull-to-refresh container using the Material 3 expressive morphing-shape
 * loading indicator instead of the default circular arrow.
 *
 * Shared by every refreshable screen (Home, Attendance, Marks, Grades, Sites)
 * so the indicator and its colours stay consistent across the app.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AmriGoPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    content: @Composable BoxScope.() -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.LoadingIndicator(
                state = state,
                isRefreshing = isRefreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = AmriGo.SurfaceContainer,
                color = AmriGo.Primary,
                elevation = 0.dp,
            )
        },
        content = content,
    )
}

/**
 * Small inline version of the expressive loading indicator for short
 * background actions (syncing captions, button progress).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AmriGoLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = AmriGo.Primary,
) {
    LoadingIndicator(
        modifier = modifier.size(18.dp),
        color = color,
    )
}
