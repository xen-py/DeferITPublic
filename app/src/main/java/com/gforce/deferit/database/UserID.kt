package com.gforce.deferit.database

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Singleton utility for generating and managing unique, persistent identifiers for usernames.
 *
 * This object maintains a mapping between a hash of the username and a generated [UUID].
 * This mapping is synchronized with the Firebase Realtime Database to ensure that
 * the same username always resolves to the same internal ID across different devices.
 *
 * It uses a [ConcurrentHashMap] for thread-safe local caching and handles asynchronous
 * initialization from the network.
 */
object UserID {
    // Use ConcurrentHashMap for thread safety
    private val usernameToIdMap = ConcurrentHashMap<String, String>()
    private val db = Database

    // Use a Deferred to represent the asynchronous initialization task
    private val initJob: Deferred<Unit> = CoroutineScope(Dispatchers.IO).async {
        db.loadUsernameIdMappingsSimple()?.let {
            usernameToIdMap.putAll(it)
        }
    }

    /**
     * Retrieves the unique identifier for a given username.
     *
     * This is a suspend function that waits for the initial mapping to be loaded from
     * Firebase before proceeding. If no mapping exists for the username hash, a new
     * [UUID] is generated, cached locally, and asynchronously saved to the database.
     *
     * @param username The raw username string.
     * @return A persistent unique ID string associated with the username hash.
     */
    suspend fun getUserId(username: String): String {
        // Wait for the initialization to complete before continuing.
        // This will not block the thread, only suspend the coroutine.
        initJob.await()

        val usernameHash = username.hashCode().toString()

        // getOrPut on ConcurrentHashMap is atomic and thread-safe.
        return usernameToIdMap.getOrPut(usernameHash) {
            val newUserId = UUID.randomUUID().toString()
            // Launch a fire-and-forget coroutine to save the new ID to Firebase.
            CoroutineScope(Dispatchers.IO).launch {
                db.saveUsernameIdMappingSimple(usernameHash, newUserId)
            }
            newUserId
        }
    }
}
