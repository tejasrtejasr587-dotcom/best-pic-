package com.atelier.wardrobe

import com.atelier.wardrobe.auth.PasswordHasher
import com.atelier.wardrobe.taxonomy.WardrobeTaxonomy
import org.junit.Assert.*
import org.junit.Test

/** Phase 1 gate: PBKDF2 hashing and profile-driven taxonomy. */
class TaxonomyAndAuthTest {

    @Test
    fun pbkdf2_hash_and_verify() {
        val hasher = PasswordHasher()
        val salt = hasher.newSalt()
        val hash = hasher.hash("saree-secret".toCharArray(), salt)
        val (sB64, hB64) = hasher.encodeForStore(salt, hash)
        assertTrue(hasher.verify("saree-secret".toCharArray(), sB64, hB64))
        assertFalse(hasher.verify("wrong-pass".toCharArray(), sB64, hB64))
    }

    @Test
    fun pbkdf2_salt_changes_hash() {
        val hasher = PasswordHasher()
        val h1 = hasher.hash("pw".toCharArray(), hasher.newSalt())
        val h2 = hasher.hash("pw".toCharArray(), hasher.newSalt())
        assertFalse(h1.contentEquals(h2))
    }

    @Test
    fun female_lanes_have_required_subcategories() {
        val lanes = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.FEMALE)
        val fullDress = lanes.first { it.id == "full_dress" }
        assertEquals(listOf("Dresses", "Sarees", "Kurtis", "Lehengas", "Jumpsuits"), fullDress.subCategories)
        val footwear = lanes.first { it.id == "footwear" }
        assertEquals(listOf("Heels", "Juttis", "Flats", "Sneakers", "Sandals", "Boots"), footwear.subCategories)
        val earrings = lanes.first { it.id == "earrings" }
        assertEquals(listOf("Studs", "Hoops", "Jhumkas", "Drops"), earrings.subCategories)
        val wrist = lanes.first { it.id == "wristwear" }
        assertEquals(listOf("Bangles", "Kadas", "Cuffs", "Watches"), wrist.subCategories)
        assertTrue(lanes.any { it.id == "necklace" })
        assertTrue(lanes.any { it.id == "bag" })
    }

    @Test
    fun male_lanes_have_required_subcategories() {
        val lanes = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.MALE)
        assertEquals(listOf("Shirts", "Polos", "T-Shirts", "Kurtas"), lanes.first { it.id == "top" }.subCategories)
        assertEquals(listOf("Watches", "Bracelets"), lanes.first { it.id == "wristwear" }.subCategories)
        assertTrue(lanes.any { it.id == "eyewear" })
        assertTrue(lanes.any { it.id == "belt" })
        assertFalse(lanes.any { it.id == "earrings" })
    }

    @Test
    fun unisex_is_superset() {
        val unisex = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.UNISEX).map { it.id }.toSet()
        val female = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.FEMALE).map { it.id }.toSet()
        val male = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.MALE).map { it.id }.toSet()
        assertTrue(unisex.containsAll(female))
        assertTrue(unisex.containsAll(male))
    }

    @Test
    fun reorder_moves_priorities_first() {
        val lanes = WardrobeTaxonomy.lanesFor(WardrobeTaxonomy.ProfileType.FEMALE)
        val reordered = WardrobeTaxonomy.reorder(lanes, listOf("footwear", "top"))
        assertEquals("footwear", reordered.first().id)
        assertEquals("top", reordered[1].id)
        assertEquals(lanes.size, reordered.size)
    }
}
