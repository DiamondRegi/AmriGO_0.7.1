package dev.aums.blink.ui.auth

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.aums.blink.data.auth.AuthError
import dev.aums.blink.data.auth.AuthState
import dev.aums.blink.data.auth.PortalEndpoints
import dev.aums.blink.ui.UnofficialBadge

/*
 * Sign-in surface for AUMS Blink.
 *
 * Layout is deliberately quiet: one editorial header block (brand row, a single
 * vermilion rule, the heading), then the form sits directly on the paper ground
 * instead of inside a card. Only the "Remember me" block gets a container,
 * because its checkbox and explanation are one control, not two.
 *
 * Security shape of this file:
 *  - the password lives in `remember`, never `rememberSaveable`, so it is never
 *    written to saved instance state;
 *  - nothing here logs, prints, or copies credentials anywhere;
 *  - the footer states the real destination host, derived from the data layer
 *    rather than typed twice.
 */

/** The only host credentials are sent to, taken from the portal endpoint definition. */
private val PortalHost: String = PortalEndpoints.BASE_URL
    .removePrefix("https://")
    .removeSuffix("/")

/**
 * Full-screen sign-in form.
 *
 * Scrolls when the keyboard or a short screen squeezes the content, and stays
 * vertically centred when there is room, so it reads the same on a small phone
 * and a tall one.
 */
@Composable
fun LoginScreen(
    state: AuthState.SignedOut,
    onLogin: (username: String, password: String, rememberMe: Boolean) -> Unit,
) {
    // The username is safe to keep across rotation and process death; it is also
    // re-seeded whenever the auth layer reports a new one (for example after a
    // failed attempt that returns the trimmed value, or a saved account).
    var username by rememberSaveable(state.username) { mutableStateOf(state.username) }

    // Deliberately NOT saveable: a password must not survive in saved instance state.
    var password by remember { mutableStateOf("") }

    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var rememberMe by rememberSaveable { mutableStateOf(true) }

    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val trimmedUsername = username.trim()
    val error = state.error
    val isSubmitting = state.isSubmitting
    val canSubmit = trimmedUsername.isNotEmpty() && password.isNotEmpty() && !isSubmitting

    fun submit() {
        if (!canSubmit) return
        keyboard?.hide()
        onLogin(trimmedUsername, password, rememberMe)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding(),
        ) {
            // Centre the form when the viewport is taller than the content; let it
            // scroll from the top when the keyboard or a small screen takes the room.
            val minContentHeight = maxHeight

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = minContentHeight),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                ) {
                    LoginHeader()

                    if (error != null) {
                        Spacer(Modifier.height(20.dp))
                        AuthErrorBanner(error = error)
                    }

                    Spacer(Modifier.height(24.dp))

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(usernameFocus),
                        label = { Text("Username") },
                        singleLine = true,
                        readOnly = isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { passwordFocus.requestFocus() },
                        ),
                    )

                    Spacer(Modifier.height(14.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(passwordFocus),
                        label = { Text("Password") },
                        singleLine = true,
                        readOnly = isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        trailingIcon = {
                            TextButton(
                                onClick = { passwordVisible = !passwordVisible },
                                enabled = !isSubmitting,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier.height(40.dp),
                            ) {
                                Text(
                                    text = if (passwordVisible) "Hide" else "Show",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        },
                    )

                    Spacer(Modifier.height(14.dp))

                    RememberMeBlock(
                        checked = rememberMe,
                        enabled = !isSubmitting,
                        onCheckedChange = { rememberMe = it },
                    )

                    Spacer(Modifier.height(22.dp))

                    Button(
                        onClick = { submit() },
                        enabled = canSubmit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            // While submitting the button is disabled, but it must still
                            // read as "working", not as washed out.
                            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = LocalContentColor.current,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Signing in…",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        } else {
                            Text(
                                text = "Sign in",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    Spacer(Modifier.height(26.dp))
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Spacer(Modifier.height(14.dp))

                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            // The sentence below carries the meaning; the glyph is decoration.
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .size(13.dp),
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = "Credentials go only to $PortalHost over HTTPS and are never logged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Brand row, a single vermilion rule, the heading and one line of context.
 * The rule is the "one warm spark": it gives the block a top edge without a card.
 */
@Composable
private fun LoginHeader() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "AUMS Blink",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(10.dp))
            UnofficialBadge()
        }
        Spacer(Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(3.dp)
                .background(
                    color = MaterialTheme.colorScheme.tertiary,
                    shape = RoundedCornerShape(2.dp),
                ),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Sign in to AUMS",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Your attendance and marks, read straight from AUMS. No portal pages to click through.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Inline failure state for the last sign-in attempt.
 *
 * Uses the theme's error container rather than the spark accent so a failure never
 * reads as part of the brand. Announced politely so a screen reader picks it up
 * when it appears.
 */
@Composable
private fun AuthErrorBanner(error: AuthError) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = error.message(),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/**
 * Plain-language copy per failure. Kept here, next to the UI, so the data layer
 * only reports what happened and never writes user-facing sentences.
 */
private fun AuthError.message(): String = when (this) {
    AuthError.INVALID_CREDENTIALS ->
        "That username or password didn't work. Check them and try again."

    AuthError.SESSION_CONFLICT ->
        "Your AUMS account is active on another device. Sign out there, then try again."

    AuthError.NETWORK ->
        "Couldn't reach AUMS. Check your internet connection and try again."

    AuthError.PORTAL_CHANGED ->
        "AUMS returned an unexpected page. The portal may have changed — try again in a bit."

    AuthError.UNKNOWN ->
        "Something went wrong while signing in. Please try again."
}

/**
 * Checkbox plus explanation as one tappable target. The checkbox itself takes no
 * click so the whole row stays the hit area; the helper line states what the
 * current choice actually does, including the "nothing is saved" case.
 */
@Composable
private fun RememberMeBlock(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = onCheckedChange,
                )
                .padding(start = 8.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Remember me",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (checked) {
                        "Credentials are stored encrypted on this device for automatic sign-in."
                    } else {
                        "Nothing is saved. You will sign in again next time."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Startup state: the app is checking the saved session with AUMS.
 *
 * A single spinner and one honest sentence. No progress numbers, because there is
 * no measurable progress to show.
 */
@Composable
fun AuthCheckingScreen() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "AUMS Blink",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(10.dp))
                    UnofficialBadge()
                }
                Spacer(Modifier.height(30.dp))
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "Checking your session…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
