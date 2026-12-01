#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;

in vec2 texCoord0;
out vec4 fragColor;

void main() {
    vec2 distanceFromCenter = abs(texCoord0 - vec2(0.5));
    if (max(distanceFromCenter.x, distanceFromCenter.y) < 1.0 / 3.0
            && abs(distanceFromCenter.x - distanceFromCenter.y) < 1.0 / 16.0) {
        fragColor = vec4(1.0, 0.24, 0.22, 1.0) * ColorModulator;
        return;
    }

    // The face and hat are 8x8 regions at (8, 8) and (40, 8) in the 64x64 skin.
    vec2 faceUV = (texCoord0 + vec2(1.0)) / 8.0;
    vec4 face = texture(Sampler0, faceUV);
    vec4 hat = texture(Sampler0, faceUV + vec2(0.5, 0.0));
    float faceAlpha = face.a * (1.0 - hat.a);
    float alpha = faceAlpha + hat.a;
    if (alpha == 0.0) discard;
    vec3 skin = (face.rgb * faceAlpha + hat.rgb * hat.a) / alpha;
    float gray = dot(skin, vec3(0.2126, 0.7152, 0.0722));
    fragColor = vec4(vec3(gray), alpha) * ColorModulator;
}
