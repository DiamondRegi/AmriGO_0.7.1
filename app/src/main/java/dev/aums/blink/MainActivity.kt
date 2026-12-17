package dev.aums.blink

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.aums.blink.data.attendance.AttendanceViewModel
import dev.aums.blink.data.auth.AuthViewModel
import dev.aums.blink.data.marks.MarksViewModel
import dev.aums.blink.ui.BlinkApp
import dev.aums.blink.ui.BlinkRoot
import dev.aums.blink.ui.attendance.AttendanceScreen
import dev.aums.blink.ui.marks.MarksScreen
import dev.aums.blink.ui.theme.BlinkTheme

/**
 * Single-activity host for AUMS Blink.
 *
 * Auth state decides whether the student sees the login screen, the startup
 * session check, or the signed-in app shell. Attendance and marks ViewModels
 * are both created as soon as sign-in completes, so their cache-first loads
 * and background refreshes run in parallel. Inset handling lives in Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as BlinkApplication
        val repository = app.authRepository

        setContent {
            BlinkTheme {
                val factory = remember(repository) { AuthViewModel.Factory(repository) }
                val authViewModel: AuthViewModel = viewModel(factory = factory)
                val state by authViewModel.state.collectAsStateWithLifecycle()

                BlinkRoot(
                    state = state,
                    onLogin = authViewModel::login,
                    onLogout = authViewModel::logout,
                    signedInContent = { username ->
                        val attendanceFactory = remember(username) {
                            AttendanceViewModel.Factory(app.attendanceRepository(username))
                        }
                        val attendanceViewModel: AttendanceViewModel = viewModel(
                            key = "attendance:$username",
                            factory = attendanceFactory,
                        )
                        val attendanceState by attendanceViewModel.state.collectAsStateWithLifecycle()

                        val marksFactory = remember(username) {
                            MarksViewModel.Factory(app.marksRepository(username))
                        }
                        val marksViewModel: MarksViewModel = viewModel(
                            key = "marks:$username",
                            factory = marksFactory,
                        )
                        val marksState by marksViewModel.state.collectAsStateWithLifecycle()

                        BlinkApp(
                            username = username,
                            onLogout = authViewModel::logout,
                            attendanceContent = {
                                AttendanceScreen(
                                    state = attendanceState,
                                    onSelectSemester = attendanceViewModel::selectSemester,
                                    onRefresh = attendanceViewModel::refresh,
                                )
                            },
                            marksContent = {
                                MarksScreen(
                                    state = marksState,
                                    onSelectSemester = marksViewModel::selectSemester,
                                    onRefresh = marksViewModel::refresh,
                                )
                            },
                        )
                    },
                )
            }
        }
    }
}
