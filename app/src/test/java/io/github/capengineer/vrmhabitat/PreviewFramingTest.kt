package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class PreviewFramingTest {
    @Test fun automaticFollowsScreenAndManualWorksWithoutOSRotation(){
        assertTrue(PreviewFraming.size(PreviewOrientation.AUTO,1080,2400,960,540,false).width<540)
        assertTrue(PreviewFraming.size(PreviewOrientation.AUTO,2400,1080,2040,540,true).width>540)
        assertTrue(PreviewFraming.size(PreviewOrientation.LANDSCAPE,1080,2400,960,540,false).width>540)
        assertTrue(PreviewFraming.size(PreviewOrientation.PORTRAIT,2400,1080,2040,540,true).width<540)
    }
    @Test fun previewDoesNotOverflowNarrowOrInvalidWindow(){
        val narrow=PreviewFraming.size(PreviewOrientation.LANDSCAPE,1080,2400,240,540,false)
        assertEquals(240,narrow.width)
        assertTrue(narrow.height<narrow.width)
        assertEquals(PreviewFraming.Size(1,1),PreviewFraming.size(PreviewOrientation.AUTO,0,0,0,0,false))
    }
}

