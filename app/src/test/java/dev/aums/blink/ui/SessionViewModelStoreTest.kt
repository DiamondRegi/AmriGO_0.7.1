package dev.aums.blink.ui

import androidx.lifecycle.ViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionViewModelStoreTest {

    private class MarkerViewModel : ViewModel() {
        var cleared = false
        override fun onCleared() {
            cleared = true
        }
    }

    @Test
    fun reset_clearsSignedInViewModelsAndCreatesFreshStore() {
        val holder = SessionViewModelStore()
        val first = MarkerViewModel()
        val firstStore = holder.store
        firstStore.put("attendance:student", first)

        holder.reset()

        assertTrue(first.cleared)
        assertNotSame(firstStore, holder.store)
        assertEquals(1, holder.generation)

        val second = MarkerViewModel()
        holder.store.put("attendance:student", second)
        assertFalse(second.cleared)
        assertNotSame(first, holder.store.get("attendance:student"))
    }
}
