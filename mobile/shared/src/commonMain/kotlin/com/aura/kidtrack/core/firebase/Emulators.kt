package com.aura.kidtrack.core.firebase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.database.database
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.functions.functions

/**
 * Point every Firebase service at the local Emulator Suite. Call once, before anything touches Firebase.
 * Android emulator host: 10.0.2.2 · iOS simulator: 127.0.0.1 · real phone: your PC's LAN IP.
 * Debug builds only.
 */
object FirebaseEmulators {
    private var connected = false
    fun connect(host: String) {
        if (connected) return
        Firebase.auth.useEmulator(host, 9099)
        Firebase.firestore.useEmulator(host, 8080)
        Firebase.database.useEmulator(host, 9000)
        Firebase.functions("asia-south1").useEmulator(host, 5001)
        connected = true
    }
}
