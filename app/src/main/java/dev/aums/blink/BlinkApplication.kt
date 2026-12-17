package dev.aums.blink

import android.app.Application
import dev.aums.blink.data.auth.AuthRepository
import dev.aums.blink.data.secure.KeystoreSecureStore

class BlinkApplication : Application() {

    val authRepository: AuthRepository by lazy {
        AuthRepository(secureStore = KeystoreSecureStore(this))
    }
}
