package com.fundcircle.app.domain.repository

/** Removes what this phone keeps of the person's circles once their account is gone. */
interface LocalDataEraser {
    /** Clears exported files and the offline cache. After it the data layer must not be used again in this process. */
    suspend fun eraseCachedData()
}
