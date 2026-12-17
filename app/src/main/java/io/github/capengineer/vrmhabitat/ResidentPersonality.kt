package io.github.capengineer.vrmhabitat

/** Habit preferences are independent from avatar and décor. */
enum class ResidentPersonality(val label: String) {
    BALANCED("おまかせ"),
    OUTDOOR("外遊び好き"),
    CHILL("のんびり屋"),
    CURIOUS("好奇心旺盛");

    companion object {
        fun fromStored(value: String?): ResidentPersonality =
            entries.firstOrNull { it.name == value } ?: BALANCED
    }
}

internal enum class GardenPastime { BALL, BUTTERFLY, SUN }

internal object PersonalityChoices {
    // Stable within a routine slot; never reroll on individual frames.
    fun visitsGarden(personality: ResidentPersonality, roll: Int): Boolean {
        val cutoff = when (personality) {
            ResidentPersonality.BALANCED -> 40
            ResidentPersonality.OUTDOOR -> 80
            ResidentPersonality.CHILL -> 20
            ResidentPersonality.CURIOUS -> 58
        }
        return Math.floorMod(roll, 100) < cutoff
    }

    fun gardenPastime(personality: ResidentPersonality, roll: Int): GardenPastime {
        val weight = when (personality) {
            ResidentPersonality.BALANCED -> 30 to 45
            ResidentPersonality.OUTDOOR -> 52 to 43
            ResidentPersonality.CHILL -> 8 to 12
            ResidentPersonality.CURIOUS -> 24 to 61
        }
        val draw = Math.floorMod(roll, 100)
        return when {
            draw < weight.first -> GardenPastime.BALL
            draw < weight.first + weight.second -> GardenPastime.BUTTERFLY
            else -> GardenPastime.SUN
        }
    }

    fun roll(key: Int, salt: Int): Int {
        var x = key xor salt
        x = (x xor (x ushr 16)) * 0x45d9f3b
        x = (x xor (x ushr 16)) * 0x45d9f3b
        return Math.floorMod(x xor (x ushr 16), 100)
    }
}
