package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class HomeSpeechTest {
    @Test fun bottleUsesOnlyIslandNoteAndExpires() {
        var now = 100_000L
        val speech=HomeSpeech { now }
        speech.bottle { true }
        now += 300
        assertEquals("［島の便り］浜辺に小さな瓶が流れ着いたよ。", speech.sample()?.text)
        now += 4_700
        assertNull(speech.sample())
        speech.bottle { true }
        assertNull(speech.sample())
    }

    @Test fun visibilityAndSpeechToggleGateBottle() {
        val speech=HomeSpeech { 100_000L }
        speech.bottle { false }
        assertNull(speech.sample())
        speech.bottle(showIslandLine=false) { true }
        assertNull(speech.sample())
    }

    @Test fun ordinarySpeechRemainsAvailable() {
        val speech=HomeSpeech { 100_000L }
        speech.tap("いい天気。")
        assertEquals("いい天気。", speech.sample()?.text)
        speech.close()
        speech.local("表示されない")
        assertNull(speech.sample())
    }
}
