package com.fundcircle.app.domain.repository

/** Removes what this phone keeps of the person's circles once they sign out or their account is gone. */
interface LocalDataEraser {
    /**
     * True if changes made on this phone have not reached the server yet. Erasing would lose them, so
     * sign-out asks first. Waits briefly for them to sync before answering.
     */
    suspend fun hasUnsyncedChanges(): Boolean

    /** Clears exported files and the offline cache. After it the data layer must not be used again in this process. */
    suspend fun eraseCachedData()
}
