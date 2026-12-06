package org.polyfrost.polyplus.client.lobby

internal class LobbyAppetite(val avatar: LobbyAvatar) {
    private var meal: LobbyMeal? = null
    private var since = 0

    fun step(): Boolean {
        val current = meal ?: run {
            if (!LobbyHealth.hungry) return false
            since = 0
            LobbyMeal.choose().also { meal = it }
        }
        chew(current)
        return true
    }

    fun drop() {
        if (meal != null) {
            avatar.mealPose(false)
            avatar.hand(null)
        }
        meal = null
    }

    private fun chew(food: LobbyMeal) {
        if (since == 0) {
            avatar.hand(food.stack())
            avatar.mealPose(true)
        }
        if (since < EAT_TICKS && since % BITE_EVERY == 0) {
            avatar.crumbs(food.stack())
            LobbyKit.play(LobbyKit.Cue.EAT)
        }
        if (since++ < EAT_TICKS) return
        food.consume()
        LobbyKit.play(LobbyKit.Cue.BURP)
        drop()
    }

    private companion object {
        const val EAT_TICKS = 32
        const val BITE_EVERY = 4
    }
}
