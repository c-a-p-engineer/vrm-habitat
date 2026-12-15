package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class ModelLayoutTest{
    @Test fun scaleLimits(){assertEquals(.5f,ModelLayout(scale=.1f).scaleFactor(),.0001f);assertEquals(1.8f,ModelLayout(scale=2f).scaleFactor(),.0001f);assertEquals(1f,ModelLayout(scale=Float.NaN).scaleFactor(),.0001f)}
    @Test fun floorAndOffset(){assertEquals(.91f,ModelLayout(floor=.91f).footY(),.0001f);assertEquals(.97f,ModelLayout(floor=.94f,y=.15f).footY(),.0001f);assertEquals(.68f,ModelLayout(floor=.83f,y=-.15f).footY(),.0001f)}
    @Test fun boundedWander(){for(s in listOf(.5f,1f,1.8f)){val l=ModelLayout(scale=s,x=.2f);assertTrue(l.centerX(.25f) in 0f.. .42f);assertTrue(l.centerX(-.25f) in -.42f.. .42f)}}
    @Test fun defaultCenter(){assertEquals(0f,ModelLayout().centerX(0f),.0001f)}
}
