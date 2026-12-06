package org.polyfrost.polyplus.client.lobby

internal object LobbyHealth {
    private const val FULL = 20f
    const val FULL_FOOD = 20
    private const val SPAWN_SATURATION = 5f
    private const val REGEN_FOOD = 18
    private const val FAST_REGEN_TICKS = 10
    private const val SLOW_REGEN_TICKS = 80
    private const val FAST_REGEN_SPEND = 6f
    private const val SLOW_REGEN_SPEND = 6f
    private const val EXHAUSTION_STEP = 4f
    private const val DAMAGE_EXHAUSTION = 0.1f
    var health = FULL
        private set
    var food = FULL_FOOD
        private set
    var saturation = SPAWN_SATURATION
        private set
    private var exhaustion = 0f
    private var foodTicks = 0
    val saturationNeeded: Float get() = minOf(FULL_FOOD.toFloat(), (FULL - health) * 1.5f)

    val hungry: Boolean get() = food < FULL_FOOD

    fun tick() {
        if (exhaustion >= EXHAUSTION_STEP) {
            exhaustion -= EXHAUSTION_STEP
            if (saturation > 0f) saturation = maxOf(0f, saturation - 1f) else food = maxOf(0, food - 1)
        }
        digest()
    }

    private fun digest() {
        val hurt = health < FULL
        when {
            hurt && saturation > 0f && food >= FULL_FOOD -> if (++foodTicks >= FAST_REGEN_TICKS) {
                val spent = minOf(saturation, FAST_REGEN_SPEND)
                heal(spent / FAST_REGEN_SPEND)
                exhaustion += spent
                foodTicks = 0
            }
            hurt && food >= REGEN_FOOD -> if (++foodTicks >= SLOW_REGEN_TICKS) {
                heal(1f)
                exhaustion += SLOW_REGEN_SPEND
                foodTicks = 0
            }
            else -> foodTicks = 0
        }
    }

    fun damage(amount: Float) {
        health = maxOf(1f, health - amount)
        exhaustion += DAMAGE_EXHAUSTION
    }

    fun heal(amount: Float) {
        health = minOf(FULL, health + amount)
    }

    fun eat(nutrition: Int, gain: Float) {
        food = minOf(FULL_FOOD, food + nutrition)
        saturation = minOf(food.toFloat(), saturation + gain)
    }

    fun restore() {
        health = FULL
        food = FULL_FOOD
        saturation = SPAWN_SATURATION
        exhaustion = 0f
        foodTicks = 0
    }
}
