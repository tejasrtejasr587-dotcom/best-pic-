package com.atelier.wardrobe.auth

import com.atelier.wardrobe.data.UserProfileEntity

/**
 * Pure credential check: a session is granted only for an existing profile whose stored
 * password hash verifies. Profiles without a password (e.g. the demo profile) never match
 * an email/password sign-in.
 */
object SignInVerifier {
    fun verify(profile: UserProfileEntity?, password: String, hasher: PasswordHasher): Boolean {
        if (profile == null) return false
        if (profile.passwordHashB64.isBlank() || profile.passwordSaltB64.isBlank()) return false
        return hasher.verify(password.toCharArray(), profile.passwordSaltB64, profile.passwordHashB64)
    }
}
