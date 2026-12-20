package com.atelier.wardrobe.taxonomy

/**
 * Profile-driven wardrobe taxonomy. Scroll lanes and their sub-categories adapt to the
 * profile type: FEMALE, MALE, or UNISEX (the fully customizable superset).
 */
object WardrobeTaxonomy {

    enum class ProfileType { FEMALE, MALE, UNISEX }

    data class Lane(
        val id: String,
        val title: String,
        val subCategories: List<String>,
        val optional: Boolean = false   // optional lanes get a None / Skip tile at index 0
    )

    val femaleLanes: List<Lane> = listOf(
        Lane("full_dress", "Dresses & One-Piece", listOf("Dresses", "Sarees", "Kurtis", "Lehengas", "Jumpsuits")),
        Lane("top", "Tops", listOf("Blouses", "Shirts", "T-Shirts", "Kurtis")),
        Lane("bottom", "Bottoms", listOf("Trousers", "Jeans", "Skirts", "Palazzos", "Shorts")),
        Lane("outerwear", "Outerwear", listOf("Jackets", "Coats", "Shawls", "Blazers")),
        Lane("footwear", "Footwear", listOf("Heels", "Juttis", "Flats", "Sneakers", "Sandals", "Boots")),
        Lane("earrings", "Earrings", listOf("Studs", "Hoops", "Jhumkas", "Drops"), optional = true),
        Lane("wristwear", "Wristwear", listOf("Bangles", "Kadas", "Cuffs", "Watches"), optional = true),
        Lane("necklace", "Necklaces", listOf("Chokers", "Pendants", "Chains", "Layers"), optional = true),
        Lane("bag", "Bags", listOf("Totes", "Clutches", "Sling", "Handbags"), optional = true)
    )

    val maleLanes: List<Lane> = listOf(
        Lane("top", "Tops", listOf("Shirts", "Polos", "T-Shirts", "Kurtas")),
        Lane("bottom", "Bottoms", listOf("Trousers", "Jeans", "Chinos", "Shorts")),
        Lane("outerwear", "Outerwear", listOf("Jackets", "Coats", "Blazers", "Hoodies")),
        Lane("footwear", "Footwear", listOf("Sneakers", "Loafers", "Boots", "Sandals", "Formal Shoes")),
        Lane("wristwear", "Wristwear", listOf("Watches", "Bracelets"), optional = true),
        Lane("eyewear", "Eyewear", listOf("Sunglasses", "Opticals"), optional = true),
        Lane("belt", "Belts", listOf("Leather", "Casual", "Reversible"), optional = true)
    )

    private val unisexExtras = listOf(
        Lane("earrings", "Earrings", listOf("Studs", "Hoops", "Jhumkas", "Drops"), optional = true),
        Lane("necklace", "Necklaces", listOf("Chokers", "Pendants", "Chains", "Layers"), optional = true),
        Lane("bag", "Bags", listOf("Totes", "Clutches", "Sling", "Handbags"), optional = true),
        Lane("eyewear", "Eyewear", listOf("Sunglasses", "Opticals"), optional = true),
        Lane("belt", "Belts", listOf("Leather", "Casual", "Reversible"), optional = true)
    )

    val unisexLanes: List<Lane> = (femaleLanes + maleLanes + unisexExtras)
        .distinctBy { it.id }
        .map { lane ->
            // merge sub-categories of lanes that appear in more than one profile list
            val merged = (femaleLanes + maleLanes + unisexExtras).filter { it.id == lane.id }
                .flatMap { it.subCategories }.distinct()
            lane.copy(subCategories = merged, optional = lane.optional)
        }

    fun lanesFor(type: ProfileType): List<Lane> = when (type) {
        ProfileType.FEMALE -> femaleLanes
        ProfileType.MALE -> maleLanes
        ProfileType.UNISEX -> unisexLanes
    }

    fun reorder(lanes: List<Lane>, laneOrder: List<String>): List<Lane> {
        val byId = lanes.associateBy { it.id }
        return laneOrder.mapNotNull { byId[it] } + lanes.filter { it.id !in laneOrder }
    }

    fun laneFor(slotGroup: String, type: ProfileType): Lane? = lanesFor(type).firstOrNull { it.id == slotGroup }
}
