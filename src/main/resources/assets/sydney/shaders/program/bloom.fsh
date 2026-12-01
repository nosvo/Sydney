/*
 *  ██████╗ ██╗      ██████╗  ██████╗ ███╗   ███╗
 *  ██╔══██╗██║     ██╔═══██╗██╔═══██╗████╗ ████║
 *  ██████╔╝██║     ██║   ██║██║   ██║██╔████╔██║
 *  ██╔══██╗██║     ██║   ██║██║   ██║██║╚██╔╝██║
 *  ██████╔╝███████╗╚██████╔╝╚██████╔╝██║ ╚═╝ ██║
 *  ╚═════╝ ╚══════╝ ╚═════╝  ╚═════╝ ╚═╝     ╚═╝
 *
 *  ✦ composite pass
 *  ✦ bloom conceived in Ambrosia's ShadersModule
 *  ✦ original author  ·  nosvo
 *  ✦ ported to Sydney's 1.21.4 post-effect pipeline
 */

#version 330

uniform sampler2D DiffuseSampler;
uniform sampler2D GlowSampler;

uniform vec4 FillColor;
uniform float GlowIntensity;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

ivec2 maskTexel(vec2 pixel) {
    return clamp(ivec2(pixel), ivec2(0), textureSize(DiffuseSampler, 0) - 1);
}

ivec2 glowTexel(vec2 pixel) {
    return clamp(ivec2(pixel), ivec2(0), textureSize(GlowSampler, 0) - 1);
}

vec3 glowColor(vec4 blurred) {
    return blurred.rgb / max(blurred.a, 0.004);
}

vec4 outerOutline() {
    ivec2 here = ivec2(gl_FragCoord.xy);
    ivec2 size = textureSize(DiffuseSampler, 0);
    vec4 color = vec4(0.0);

    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            ivec2 at = here + ivec2(x, y);
            if (at.x < 0 || at.y < 0 || at.x >= size.x || at.y >= size.y) continue;

            vec4 texel = texelFetch(DiffuseSampler, at, 0);
            if (texel.a > 0.0) {
                color = texel;
            }
        }
    }

    return color;
}

void main() {
    ivec2 here = ivec2(gl_FragCoord.xy);
    vec4 center = texelFetch(DiffuseSampler, maskTexel(vec2(here)), 0);
    vec4 blurred = texelFetch(GlowSampler, glowTexel(vec2(here)), 0);
    float glow = GlowIntensity * blurred.a;

    vec4 color;
    if (center.a != 0.0) {
        float glowBlendFactor = GlowIntensity - glow;
        color = mix(vec4(center.rgb, FillColor.a), vec4(glowColor(blurred), center.a), glowBlendFactor);
    } else if (glow > 0.0) {
        vec4 outline = outerOutline();
        color = outline.a > 0.0 ? vec4(outline.rgb, outline.a) : vec4(glowColor(blurred), glow);
    } else {
        color = vec4(0.0);
    }

    fragColor = color;
}
