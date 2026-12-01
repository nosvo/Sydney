/*
 *  ██████╗ ██╗     ██╗   ██╗██████╗
 *  ██╔══██╗██║     ██║   ██║██╔══██╗
 *  ██████╔╝██║     ██║   ██║██████╔╝
 *  ██╔══██╗██║     ██║   ██║██╔══██╗
 *  ██████╔╝███████╗╚██████╔╝██║  ██║
 *  ╚═════╝ ╚══════╝ ╚═════╝ ╚═╝  ╚═╝
 *
 *  ✦ horizontal blur pass  →  flows right
 *  ✦ bloom conceived in Ambrosia's ShadersModule
 *  ✦ original author  ·  nosvo
 *  ✦ ported to Sydney's 1.21.4 post-effect pipeline
 */

#version 330

uniform sampler2D DiffuseSampler;

uniform float Radius;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

void main() {
    float radius = floor(Radius + 0.5);
    vec2 texelStep = vec2(1.0 / vec2(textureSize(DiffuseSampler, 0)).x, 0.0);

    vec4 blurred = vec4(0.0);
    for (float offset = -radius + 0.5; offset <= radius; offset += 2.0) {
        blurred += texture(DiffuseSampler, texCoord + texelStep * offset);
    }
    blurred += texture(DiffuseSampler, texCoord + texelStep * radius) * 0.5;

    fragColor = blurred / (radius + 0.5);
}
