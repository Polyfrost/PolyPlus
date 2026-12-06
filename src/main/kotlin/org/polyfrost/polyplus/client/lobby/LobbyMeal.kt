package org.polyfrost.polyplus.client.lobby

//? if > 1.8.9 {
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
//?} else {
/*import net.minecraft.item.ItemStack
import net.minecraft.item.Items
*///?}

internal enum class LobbyMeal(private val item: () -> ItemStack, private val nutrition: Int, private val saturation: Float) {
    STEAK({ ItemStack(Items.COOKED_BEEF) }, 8, 12.8f),
    PORKCHOP({ ItemStack(Items.COOKED_PORKCHOP) }, 8, 12.8f),
    CHICKEN({ ItemStack(Items.COOKED_CHICKEN) }, 6, 7.2f),
    BREAD({ ItemStack(Items.BREAD) }, 5, 6f),
    GOLDEN_CARROT({ ItemStack(Items.GOLDEN_CARROT) }, 6, 14.4f);

    fun stack(): ItemStack = item()

    fun consume() = LobbyHealth.eat(nutrition, saturation)

    private fun fills(): Int = minOf(LobbyHealth.FULL_FOOD, LobbyHealth.food + nutrition)

    private fun leaves(): Float = minOf(fills().toFloat(), LobbyHealth.saturation + saturation)

    companion object {
        fun choose(): LobbyMeal {
            val needed = LobbyHealth.saturationNeeded
            val covers = entries.filter { it.fills() >= LobbyHealth.FULL_FOOD && it.leaves() >= needed }
            if (covers.isNotEmpty()) {
                val smallest = covers.minOf { it.nutrition }
                return covers.filter { it.nutrition == smallest }.random()
            }
            val most = entries.maxOf { it.fills() * LobbyHealth.FULL_FOOD + it.leaves() }
            return entries.filter { it.fills() * LobbyHealth.FULL_FOOD + it.leaves() == most }.random()
        }
    }
}
