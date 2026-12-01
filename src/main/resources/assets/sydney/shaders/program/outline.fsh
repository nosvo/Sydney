#version 330

uniform sampler2D DiffuseSampler;

in vec2 texCoord;
in vec2 oneTexel;

uniform vec2 InSize;
uniform int RenderMode;
uniform float FillOpacity;
uniform float LineWidth;
uniform vec4 OutlineColor;
uniform vec4 FriendColor;

out vec4 fragColor;

float quad(float x) {
    return x * x;
}

void main() {
    float divider = 5;
    float maxSample = 3;
    vec4 current = texture(DiffuseSampler, texCoord);

    if (current.a != 0) {
        if (RenderMode == 1) discard;
        fragColor = vec4(current.rgb, current.a * FillOpacity);
    } else {
        if (RenderMode == 0) discard;
        float alpha = 0;
        float best = 0.0;
        vec3 nearest = OutlineColor.rgb;

        for (float x = -LineWidth; x <= LineWidth; x += 1.0) {
            for (float y = -LineWidth; y <= LineWidth; y += 1.0) {
                vec4 texture = texture(DiffuseSampler, texCoord + vec2(x, y) * oneTexel);

                if (texture.a != 0) {
                    float coverage = max(0.0, (maxSample - distance(vec2(x, y), vec2(0.0))) / divider);
                    alpha += coverage;

                    if (coverage > best) {
                        best = coverage;
                        nearest = texture.rgb;
                    }
                }
            }
        }

        vec3 outline = OutlineColor.rgb;
        vec3 friendDiff = nearest - FriendColor.rgb;
        if (FriendColor.a >= 0.0 && dot(friendDiff, friendDiff) < 0.0025) outline = FriendColor.rgb;

        fragColor = vec4(outline, clamp(quad(alpha), 0.0, 1.0) * OutlineColor.a);
    }
}