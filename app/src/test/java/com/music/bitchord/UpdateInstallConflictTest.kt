package com.music.bitchord

import com.music.bitchord.data.AppUpdateChecker.ConflictReason
import com.music.bitchord.data.AppUpdateChecker.installConflictReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The preflight that runs before the system installer sees a downloaded APK.
 * These are the cases Android used to answer with its own generic "app not
 * installed as package conflicts with an existing package" after the whole
 * file had already been downloaded.
 */
class UpdateInstallConflictTest {

    private val keyA = "a".repeat(64)
    private val keyB = "b".repeat(64)

    private fun conflict(
        archivePackage: String? = "com.music.bitchord",
        installedPackage: String = "com.music.bitchord",
        archiveVersionCode: Long? = 47,
        installedVersionCode: Long? = 46,
        archiveSignatures: List<String> = listOf(keyA),
        installedSignatures: List<String> = listOf(keyA),
    ) = installConflictReason(
        archivePackage = archivePackage,
        installedPackage = installedPackage,
        archiveVersionCode = archiveVersionCode,
        installedVersionCode = installedVersionCode,
        archiveSignatures = archiveSignatures,
        installedSignatures = installedSignatures,
    )

    @Test
    fun `a newer build with the same signer is installable`() {
        assertNull(conflict())
    }

    @Test
    fun `the same versionCode is allowed so a beta can become its release`() {
        assertNull(conflict(archiveVersionCode = 46, installedVersionCode = 46))
    }

    @Test
    fun `a different signing key is reported as the package conflict`() {
        assertEquals(
            ConflictReason.DIFFERENT_SIGNING_KEY,
            conflict(archiveSignatures = listOf(keyA), installedSignatures = listOf(keyB)),
        )
    }

    @Test
    fun `certificate order does not make two matching signers look different`() {
        assertNull(conflict(archiveSignatures = listOf(keyA, keyB), installedSignatures = listOf(keyB, keyA)))
    }

    @Test
    fun `an older build is refused as a downgrade`() {
        assertEquals(ConflictReason.OLDER_VERSION, conflict(archiveVersionCode = 45, installedVersionCode = 46))
    }

    @Test
    fun `an apk for another package is refused`() {
        assertEquals(
            ConflictReason.DIFFERENT_PACKAGE,
            conflict(archivePackage = "com.music.bitchord", installedPackage = "com.dev.bitchord"),
        )
    }

    @Test
    fun `an unreadable archive is refused before anything else`() {
        assertEquals(ConflictReason.UNREADABLE_ARCHIVE, conflict(archivePackage = null))
        assertEquals(
            ConflictReason.UNREADABLE_ARCHIVE,
            conflict(archivePackage = null, installedPackage = "com.dev.bitchord"),
        )
    }

    @Test
    fun `missing certificate information does not block an otherwise valid update`() {
        assertNull(conflict(archiveSignatures = emptyList(), installedSignatures = listOf(keyA)))
        assertNull(conflict(archiveSignatures = listOf(keyA), installedSignatures = emptyList()))
    }
}
