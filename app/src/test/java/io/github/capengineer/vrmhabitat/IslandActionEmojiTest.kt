package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandActionEmojiTest {
    @Test fun workingCueExpiresAndOnlyRestartsOnMeaningfulChange() {
        val s=IslandActionEmoji()
        val chop=IslandSandbox.Task.CHOP
        assertEquals("👣",s.sample(0,chop,IslandActionEmoji.Mode.TRAVEL)?.text)
        assertEquals("🌳🪓",s.sample(1_000,chop,IslandActionEmoji.Mode.WORK)?.text)
        val faded=s.sample(2_550,chop,IslandActionEmoji.Mode.WORK)!!
        assertTrue(faded.alpha in 0f..0.4f)
        assertNull(s.sample(2_650,chop,IslandActionEmoji.Mode.WORK))
        assertEquals("🎣",s.sample(2_651,IslandSandbox.Task.FISH,IslandActionEmoji.Mode.WORK)?.text)
    }

    @Test fun offClearsAndDedicatedModesAreEmojiOnly() {
        val s=IslandActionEmoji()
        assertEquals("☔",s.sample(700,null,IslandActionEmoji.Mode.SHELTER)?.text)
        assertNull(s.sample(701,null,IslandActionEmoji.Mode.OFF))
        assertEquals("☔",s.sample(702,null,IslandActionEmoji.Mode.SHELTER)?.text)
        assertEquals("💤",s.sample(703,null,IslandActionEmoji.Mode.SLEEP)?.text)
        assertEquals("✨",s.sample(704,null,IslandActionEmoji.Mode.SUCCESS)?.text)
        assertEquals("🐄🌿",IslandActionEmoji.icon(IslandActionEmoji.Mode.WORK,IslandSandbox.Task.FEED_COW))
    }
}
