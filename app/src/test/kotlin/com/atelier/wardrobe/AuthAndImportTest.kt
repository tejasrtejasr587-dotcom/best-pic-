package com.atelier.wardrobe

import com.atelier.wardrobe.auth.PasswordHasher
import com.atelier.wardrobe.auth.SignInVerifier
import com.atelier.wardrobe.data.UserProfileEntity
import com.atelier.wardrobe.ui.copyPickedPhoto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

class AuthAndImportTest {
    @get:Rule val tmp = TemporaryFolder()
    private val hasher = PasswordHasher()

    private fun profile(email: String, password: String): UserProfileEntity {
        val salt = hasher.newSalt()
        val hash = hasher.hash(password.toCharArray(), salt)
        val (s, h) = hasher.encodeForStore(salt, hash)
        return UserProfileEntity(
            name = "Test", email = email, passwordSaltB64 = s, passwordHashB64 = h,
            profileType = "UNISEX", undertone = "NEUTRAL"
        )
    }

    @Test fun unknown_email_is_rejected() {
        assertFalse(SignInVerifier.verify(null, "any-password", hasher))
    }

    @Test fun wrong_password_is_rejected() {
        assertFalse(SignInVerifier.verify(profile("a@b.com", "correct-horse"), "wrong-pass", hasher))
    }

    @Test fun correct_password_is_accepted() {
        assertTrue(SignInVerifier.verify(profile("a@b.com", "correct-horse"), "correct-horse", hasher))
    }

    @Test fun demo_profile_without_password_never_signs_in() {
        val demo = UserProfileEntity(
            name = "Demo", email = "demo@atelier.local", passwordSaltB64 = "", passwordHashB64 = "",
            profileType = "UNISEX", undertone = "NEUTRAL"
        )
        assertFalse(SignInVerifier.verify(demo, "", hasher))
        assertFalse(SignInVerifier.verify(demo, "password", hasher))
    }

    @Test fun null_stream_returns_null_without_writing_a_file() = runTest {
        val dir = File(tmp.root, "capture")
        assertNull(copyPickedPhoto(dir, "pick.jpg") { null })
        assertFalse(File(dir, "pick.jpg").exists())
    }

    @Test fun valid_stream_creates_missing_dir_and_copies_bytes() = runTest {
        val dir = File(tmp.root, "never/created/capture")
        val payload = byteArrayOf(1, 2, 3, 4, 5)
        val out = copyPickedPhoto(dir, "pick.jpg") { ByteArrayInputStream(payload) }
        assertNotNull(out)
        assertTrue(out!!.exists())
        assertArrayEquals(payload, out.readBytes())
    }

    @Test fun empty_stream_is_rejected_and_removed() = runTest {
        val dir = File(tmp.root, "empty")
        assertNull(copyPickedPhoto(dir, "pick.jpg") { ByteArrayInputStream(ByteArray(0)) })
        assertFalse(File(dir, "pick.jpg").exists())
    }

    @Test fun unreadable_stream_returns_null_instead_of_crashing() = runTest {
        val dir = File(tmp.root, "broken")
        assertNull(copyPickedPhoto(dir, "pick.jpg") { throw IOException("revoked uri") })
    }
}
