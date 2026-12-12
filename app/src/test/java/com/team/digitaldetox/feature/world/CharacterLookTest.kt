package com.team.digitaldetox.feature.world

import com.team.digitaldetox.R
import com.team.digitaldetox.feature.shop.ShopCatalog
import com.team.digitaldetox.feature.shop.ShopTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CharacterLookTest {

    @Test
    fun noOutfitKeepsTheFirstClothes() {
        assertEquals(R.drawable.character_boy, characterImage("boy", null))
        assertEquals(R.drawable.character_girl, characterImage("girl", null))
        assertEquals(R.drawable.character_boy, characterImage("boy", "outfit_unknown"))
    }

    @Test
    fun everyOutfitInTheShopHasItsOwnPictureForBoth() {
        listOf("boy", "girl").forEach { character ->
            val pictures = ShopCatalog.itemsFor(ShopTab.Character).map { characterImage(character, it.id) }
            assertEquals(pictures.size, pictures.toSet().size)
            pictures.forEach { assertNotEquals(characterImage(character, null), it) }
        }
        assertEquals(R.drawable.character_girl_red, characterImage("girl", "outfit_red"))
    }
}
