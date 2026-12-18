package dev.aums.blink.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore

/**
 * Owns the view models created inside one signed-in session.
 *
 * The activity-scoped [androidx.lifecycle.viewmodel.compose.viewModel] keeps
 * instances alive across composition changes, so signing out would otherwise
 * leave attendance, marks, and profile state in memory and reuse it on the next
 * sign-in. This holder keeps the signed-in view models in a child store that
 * can be cleared as soon as auth leaves [dev.aums.blink.data.auth.AuthState.SignedIn],
 * while rotation still preserves them because the holder itself is
 * activity-scoped.
 */
class SessionViewModelStore : ViewModel() {

    var generation: Int = 0
        private set

    var store: ViewModelStore = ViewModelStore()
        private set

    /** Clears every signed-in view model and prepares a fresh session store. */
    fun reset() {
        val old = store
        store = ViewModelStore()
        generation += 1
        old.clear()
    }

    override fun onCleared() {
        store.clear()
    }
}
