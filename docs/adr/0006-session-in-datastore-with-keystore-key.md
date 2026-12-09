# 0006. Keep the session in DataStore, encrypted with an Android Keystore key

- Status: Accepted
- Date: 2026-12-09

## Context

The signed-in session (uid, email, display name, photo URL, ID token and the circle opened last) was kept in `EncryptedSharedPreferences` from `androidx.security:security-crypto`. That library never left alpha and is deprecated. On some phones its master key breaks, and the app then crashed at start (audit T11).

The session is small, and only this app reads it. The Android Keystore can hold an AES key the app can use but never read, and Jetpack DataStore writes a file atomically and reports damaged data through one handler.

## Decision

- **Cipher.** `KeystoreSessionCipher` (`core/security/`) uses an AES-256 key in `AndroidKeyStore` under the alias `fc_session_key`, made on the first write. Each write is AES-GCM with a fresh IV picked by the cipher; the file holds a format byte, the IV length, the IV, then the ciphertext and its 128-bit tag (`AesGcm`). Code depends on the `SessionCipher` interface, so JVM tests use a software key.
- **Store.** A DataStore file, `files/datastore/fc_session.json.enc`, holds `StoredSession` as JSON (kotlinx-serialization), encrypted by `SessionSerializer`. Bytes that can't be decrypted or decoded throw `CorruptionException`, and a `ReplaceFileCorruptionHandler` swaps in an empty session: the person is signed out, and the app never crashes. If the Keystore key fails while writing, the cipher replaces it and tries once more (the write replaces the whole file anyway). The file is excluded from backup and device transfer, because its key stays on the phone.
- **Reads and writes.** `SessionLocalDataSourceImpl` keeps the session in a `MutableStateFlow` that readers use. It reads the file once, blocking, when Hilt creates it, as the old store also did. Saves update memory at once and write in the background on the `@ApplicationScope` coroutine scope. `clearSession()` is `suspend` and returns only after the empty session is on disk, because account deletion ends the process straight after.
- **Migration.** On the first launch after the update, `LegacySessionMigration` (a DataStore `DataMigration`) reads the old `fc_encrypted_session_prefs` file, DataStore writes it to the new file, and only then is the old file deleted along with its master key (`_androidx_security_master_key_`). If the old file can't be opened, nothing is copied and it is still deleted. `security-crypto` stays on the classpath for this read only.

## Consequences

- No alpha security library at run time except the one-time migration read. **Remove `security-crypto`, `LegacySessionMigration`, `LegacySessionFile` and the legacy `SessionKeys` entries in a later release**, once installs have had an update that migrates. Anyone who updates straight past that release from an older version is signed out once and loses the remembered circle; nothing else is stored in the old file.
- A lost or broken key costs a sign-in, never a crash.
- The first read blocks the thread that first injects the session, as before. Moving it off the main thread needs the callers of `getUserSession()` to become suspend or flow-based.
- A save that fails to reach disk stays in memory, and the next save writes it again; it is lost only if the process ends first.
- Tests: `SessionSerializerTest`, `SessionLocalDataSourceTest` and `LegacySessionMigrationTest` run the real DataStore on a temp folder with `FakeSessionCipher`. The Keystore itself is checked on a device only.
