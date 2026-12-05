#version 150

// Edge mask and chromatic separation adapted from TaCZ Fixes, see LICENSE-MIT.
uniform sampler2D DiffuseSampler;
uniform vec2 InSize;
uniform float Darken;
uniform float BlurRadius;
uniform float ColorShift;

in vec2 texCoord;
out vec4 fragColor;

vec3 sampleScreen(vec2 uv) {
    vec2 halfPixel = 0.5 / InSize;
    return texture(DiffuseSampler, clamp(uv, halfPixel, 1.0 - halfPixel)).rgb;
}

void main() {
    vec2 direction = (texCoord - 0.5) * 2.0;
    vec2 absolute = abs(direction);
    float edge = pow(pow(absolute.x, 6.0) + pow(absolute.y, 6.0), 1.0 / 6.0);
    float mask = smoothstep(0.35, 1.05, edge);
    vec2 pixel = vec2(InSize.y / InSize.x, 1.0) / 1080.0;
    vec3 color = sampleScreen(texCoord);
    if (mask > 0.0) {
        vec2 shift = direction * pixel * ColorShift * mask;
        color.r = sampleScreen(texCoord + shift).r;
        color.b = sampleScreen(texCoord - shift).b;

        vec2 spread = pixel * BlurRadius * mask;
        vec3 neighbors = sampleScreen(texCoord + vec2(spread.x, 0.0))
                       + sampleScreen(texCoord - vec2(spread.x, 0.0))
                       + sampleScreen(texCoord + vec2(0.0, spread.y))
                       + sampleScreen(texCoord - vec2(0.0, spread.y));
        color = mix(color, neighbors * 0.25, mask * clamp(BlurRadius / 8.0, 0.0, 0.7));
        color *= 1.0 - mask * Darken;
    }
    fragColor = vec4(color, 1.0);
}
