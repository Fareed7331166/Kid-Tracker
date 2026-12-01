package com.aura.kidtrack.platform

/** Device wall clock in epoch ms (avoids pinning a kotlinx-datetime/kotlin.time Clock version). */
expect fun currentTimeMillis(): Long
