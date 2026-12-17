package io.github.capengineer.vrmhabitat

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperEmojiPolicyTest {
    @Test fun acceptsOnlyWholeEmojiCuesAndPresentationSelectors() {
        assertEquals(1, IslandActionEmoji.glyphCount("🎣"))
        assertEquals(1, IslandActionEmoji.glyphCount("🍽️"))
        assertEquals(2, IslandActionEmoji.glyphCount("🌳🪓"))
        assertEquals(2, IslandActionEmoji.glyphCount("🐗💨"))
        for (bad in listOf("", "作業中", "🎣魚", "🐗!", "️🐗", "🍽️️", "🌱🌱🌱🌱", " ☔")) {
            assertEquals(bad, 0, IslandActionEmoji.glyphCount(bad))
        }
    }
}
