package com.simform.composeblurredeffectdemo.shader

/**
 * AGSL sources used across the demo. All of them run through [android.graphics.RuntimeShader]
 * (API 33+), in these roles:
 *
 *  - [AURORA] is a plain *paint* shader drawn through a `ShaderBrush`.
 *  - [GLOW_BORDER] is a paint shader used as a `Modifier.border` brush (new in Compose 1.13).
 *  - [FOG_MASK] is a *blur-intensity mask* fed to Compose 1.13's `BlurRadiusSpec.shader`: its alpha
 *    channel (0..1) scales the max blur radius per pixel. It also doubles as a frost tint overlay.
 *  - [LIQUID_LENS] is a *RenderEffect* shader (`uniform shader content`) that is chained with a
 *    progressive blur built from `BlurRadiusSpec.createRenderEffect`.
 */
object AgslShaders {

    /** Animated aurora + twinkling stars. Uniforms: resolution, time. */
    const val AURORA = """
        uniform float2 resolution;
        uniform float time;

        float hash(float2 p) { return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453); }

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / resolution;
            float t = time * 0.15;
            float3 col = mix(float3(0.015, 0.02, 0.06), float3(0.05, 0.02, 0.10), uv.y);
            for (int i = 0; i < 3; i++) {
                float fi = float(i);
                float y = 0.28 + 0.14 * fi
                    + 0.08 * sin(uv.x * 3.0 + t * (1.0 + fi * 0.4) + fi * 2.1)
                    + 0.04 * sin(uv.x * 7.0 - t * 1.7 + fi);
                float d = (uv.y - y) * (9.0 - fi * 2.0);
                float band = exp(-d * d);
                float3 tint = mix(float3(0.10, 0.95, 0.65), float3(0.65, 0.30, 1.00), fi * 0.5);
                col += tint * band * 0.45;
            }
            float2 cell = floor(fragCoord / 5.0);
            float h = hash(cell);
            col += step(0.9975, h) * (0.55 + 0.45 * sin(time * 2.0 + h * 60.0));
            return half4(half3(col), 1.0);
        }
    """

    /**
     * Rotating rainbow glow for `Modifier.border`. Compose 1.13 supports a `ShaderBrush` backed by a
     * `RuntimeShader` on borders of every shape. Uniforms: resolution, time.
     */
    const val GLOW_BORDER = """
        uniform float2 resolution;
        uniform float time;

        half4 main(float2 coord) {
            float2 c = coord - resolution * 0.5;
            float a = atan(c.y, c.x) / 6.2831853 + 0.5;
            float t = fract(a - time * 0.12);
            float3 col = 0.5 + 0.5 * cos(6.2831853 * (t + float3(0.0, 0.33, 0.67)));
            float glow = 0.6 + 0.4 * sin(6.2831853 * t * 2.0);
            return half4(half3(col * glow), 1.0);
        }
    """

    /**
     * Blur-intensity mask for the fogged-glass demo.
     *
     *  - `fog` is a low-res bitmap the user wipes with a finger (alpha = fog density).
     *  - Value noise gives the condensation an uneven, breathing texture.
     *  - Some lanes get water drips that cut clear streaks through the fog.
     *
     * The output is `tint * intensity`. With tint = (0,0,0,1) it is a pure alpha mask for
     * `BlurRadiusSpec.shader`; with a pale premultiplied tint it paints the frost highlight.
     */
    const val FOG_MASK = """
        uniform shader fog;
        uniform float2 maskScale;
        uniform float2 resolution;
        uniform float time;
        uniform float4 tint;

        float hash(float2 p) { return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453); }

        float noise(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            float2 u = f * f * (3.0 - 2.0 * f);
            float a = hash(i);
            float b = hash(i + float2(1.0, 0.0));
            float c = hash(i + float2(0.0, 1.0));
            float d = hash(i + float2(1.0, 1.0));
            return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
        }

        half4 main(float2 coord) {
            float density = float(fog.eval(coord * maskScale).a);
            float n = noise(coord * 0.011 + float2(0.0, time * 0.06)) * 0.6
                    + noise(coord * 0.037 - float2(time * 0.04, 0.0)) * 0.4;
            float intensity = density * mix(0.6, 1.0, n);

            // Condensation drips running down random lanes.
            float lane = 22.0;
            float laneId = floor(coord.x / lane);
            float active = step(0.78, hash(float2(laneId, 11.0)));
            float speed = 0.04 + hash(float2(laneId, 3.0)) * 0.08;
            float head = fract(hash(float2(laneId, 7.0)) + time * speed) * resolution.y * 1.4;
            float across = abs(fract(coord.x / lane) * lane - lane * 0.5);
            float streak = 1.0 - smoothstep(1.0, 3.0, across);
            float trail = step(coord.y, head) * smoothstep(head - resolution.y * 0.45, head, coord.y);
            intensity *= 1.0 - active * streak * trail * density * 0.9;

            return half4(tint * clamp(intensity, 0.0, 1.0));
        }
    """

    /**
     * Liquid-glass lens applied as a RenderEffect. Dome-shaped refraction magnifies the middle and
     * bends the rim, RGB channels are sampled at slightly different scales for chromatic
     * dispersion, and a specular highlight + rim light sell the glass.
     */
    const val LIQUID_LENS = """
        uniform shader content;
        uniform float2 center;
        uniform float radius;
        uniform float magnify;
        uniform float dispersion;
        uniform float time;

        half4 main(float2 coord) {
            float2 d = coord - center;
            float dist = length(d);
            if (dist >= radius) {
                return content.eval(coord);
            }
            float r = dist / radius;
            float h = sqrt(max(1.0 - r * r, 0.0));
            float wobble = 1.0 + 0.015 * sin(time * 2.4 + r * 10.0);
            float edge = pow(1.0 - h, 3.0);
            float s = (1.0 - magnify * h) * wobble - 0.35 * edge;
            float k = dispersion * (1.0 - h);

            half4 cR = content.eval(center + d * (s - k));
            half4 cG = content.eval(center + d * s);
            half4 cB = content.eval(center + d * (s + k));
            half3 col = half3(cR.r, cG.g, cB.b);

            float3 n = normalize(float3(d / radius, h));
            float3 l = normalize(float3(-0.45, -0.6, 0.65));
            float spec = pow(max(dot(n, l), 0.0), 36.0) * 0.55;
            float rim = smoothstep(0.82, 1.0, r) * 0.18;
            col = col * half(0.96) + half3(0.02, 0.04, 0.06) + half(spec + rim);

            half4 inside = half4(col, cG.a);
            float aa = smoothstep(radius - 1.5, radius, dist);
            return mix(inside, content.eval(coord), half(aa));
        }
    """
}
