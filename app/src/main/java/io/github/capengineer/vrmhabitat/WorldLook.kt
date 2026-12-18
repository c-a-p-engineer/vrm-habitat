package io.github.capengineer.vrmhabitat

enum class WorldLook(val shaderId: Float, val title: String, val detail: String) {
    ORIGINAL(0f, "オリジナル", "元の色と質感"),
    FIGURE(1f, "フィギュア", "やわらかな光沢の卓上ジオラマ"),
    CLAY(2f, "手ごね粘土", "色むらのあるマットな手ざわり"),
    PAPER(3f, "絵本の切り絵", "紙を重ねた色と繊維"),
    CEL(4f, "セルアニメ", "くっきりした色と二段の影");

    companion object {
        const val preferenceKey = "world_look"
        fun from(value: String?): WorldLook = values().firstOrNull { it.name == value } ?: ORIGINAL
    }
}

internal object LineBoil {
    const val RATE=8f
    const val CYCLE=16
    fun frame(seconds:Float):Int=if(seconds.isFinite()&&seconds>0f)
        ((seconds%(CYCLE/RATE))*RATE).toInt().coerceIn(0,CYCLE-1) else 0
}

internal object WorldLookShader {
    private val finish = """
        vec3 habitatFinish(vec3 color) {
            float y=dot(color,vec3(0.2126,0.7152,0.0722));
            if(uWorldLook<0.5)return color;
            float saturation=uWorldLook<1.5?1.04:(uWorldLook<2.5?.92:(uWorldLook<3.5?.88:1.08));
            vec3 tone=uWorldLook<2.5?vec3(1.025,1.008,0.987):vec3(1.026,1.011,0.975);
            return clamp(mix(vec3(y),color,saturation)*tone,0.0,1.0);
        }
    """.trimIndent()

    val surface = """
        uniform float uWorldLook;
        ${finish}

        // Keep working in the renderer's color space and never change alpha.
        vec3 habitatLook(vec3 base, vec3 lit, vec3 n, vec3 v, vec3 p, float key) {
            if (uWorldLook < 0.5) return lit;
            float face = clamp(abs(dot(n, v)), 0.0, 1.0);
            if (uWorldLook < 1.5) {
                vec3 h = normalize(v + vec3(0.34, 0.62, 0.70));
                float spec = pow(max(dot(n, h), 0.0), 23.0) * 0.28;
                float rim = pow(1.0 - face, 3.0) * 0.09;
                return clamp(lit * vec3(1.04, 1.015, 1.04) + vec3(1.0, 0.93, 0.85) * (spec + rim), 0.0, 1.0);
            }
            if (uWorldLook < 2.5) {
                float mottled = 0.63 * sin(p.x * 4.6 + p.z * 5.3 + sin(p.y * 3.8 + p.z * 1.8) * 2.0) + 0.37 * sin(p.z * 8.1 - p.x * 2.4 + sin(p.x * 6.1 + p.y * 2.1) * 1.4);
                vec3 matte = min(lit, base * 0.99 + 0.07);
                return clamp(mix(matte, base * 0.77 + vec3(0.13, 0.09, 0.075), 0.29) * (0.98 + mottled * 0.037), 0.0, 1.0);
            }
            if (uWorldLook < 3.5) {
                vec3 paper = mix(base * 0.81 + vec3(0.17, 0.135, 0.105), lit, 0.28);
                vec3 flake = floor(p * vec3(88.0,190.0,89.0));
                float grain = fract(sin(mod(dot(flake,vec3(17.13,27.07,9.17)),6.283)) * 49.53) - 0.5;
                float fiber = grain + sin(p.y * 113.0 + sin(p.x * 13.0) * 3.0 + p.z * 6.0) * 0.22;
                float tone = mix(0.76, 1.02, smoothstep(0.28, 0.36, key));
                float edge = 0.74 + 0.26 * smoothstep(0.03, 0.28, face);
                return clamp(paper * tone * edge + fiber * 0.024, 0.0, 1.0);
            }
            float lightBand = smoothstep(0.36, 0.40, key);
            vec3 toon = base * mix(vec3(0.57, 0.61, 0.76), vec3(1.06, 1.04, 0.98), lightBand);
            return clamp(mix(toon, lit, 0.19) * (0.73 + 0.27 * smoothstep(0.02, 0.17, face)), 0.0, 1.0);
        }
    """.trimIndent()

    val sky = """
        uniform float uWorldLook;
        ${finish}

        vec3 habitatSkyLook(vec3 c, vec2 uv) {
            if (uWorldLook < 0.5) return c;
            float luminance = dot(c, vec3(0.2126, 0.7152, 0.0722));
            vec3 result = c;
            if (uWorldLook < 1.5) {
                result = mix(vec3(luminance), c, 1.13) * vec3(1.01, 1.02, 1.07);
            } else if (uWorldLook < 2.5) {
                float speckle = sin(uv.x * 47.0 + uv.y * 39.0) * sin(uv.y * 59.0 + sin(uv.x * 38.0)) * 0.58;
                result = mix(vec3(luminance), c, 0.79) * vec3(1.04, 1.005, 0.94) + speckle * 0.014;
            } else if (uWorldLook < 3.5) {
                vec2 flake = floor(uv * vec2(182.0,326.0));
                float paper = fract(sin(mod(dot(flake,vec2(13.17,7.91)),6.283)) * 53.72) - 0.5;
                result = mix(vec3(luminance), c, 0.76) * vec3(1.075, 1.025, 0.95) + paper * 0.018;
            } else {
                result = mix(vec3(luminance), c, 1.25) * 1.035;
            }
            return clamp(result, 0.0, 1.0);
        }
    """.trimIndent()
}
