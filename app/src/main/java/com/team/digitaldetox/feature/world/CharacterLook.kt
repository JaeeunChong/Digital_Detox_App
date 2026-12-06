package com.team.digitaldetox.feature.world

import androidx.annotation.DrawableRes
import com.team.digitaldetox.R

/**
 * Returns the picture of the main character wearing an outfit from the shop. The face, hair,
 * hat and shirt are the same pixels in every picture; only the overalls change colour.
 *
 * @param character "girl" or "boy" (anything else is the boy), as chosen at onboarding.
 * @param outfitId Outfit in use (`ShopOwnership.outfitInUse()`), or null for the first clothes.
 * @return The outfit picture, or the plain character for null or an unknown outfit.
 */
@DrawableRes
internal fun characterImage(character: String, outfitId: String?): Int {
    val girl = character == "girl"
    return when (outfitId) {
        "outfit_green" -> if (girl) R.drawable.character_girl_green else R.drawable.character_boy_green
        "outfit_purple" -> if (girl) R.drawable.character_girl_purple else R.drawable.character_boy_purple
        "outfit_red" -> if (girl) R.drawable.character_girl_red else R.drawable.character_boy_red
        else -> if (girl) R.drawable.character_girl else R.drawable.character_boy
    }
}
