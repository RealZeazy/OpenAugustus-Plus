#version 120

uniform sampler2D texture;
uniform sampler2D mask;
uniform vec2 texelSize;
uniform vec2 direction;
uniform float radius;
uniform vec3 startColor;

varying vec2 uv;

void main() {
    if (direction.y > 0.0 && texture2D(mask, uv).a > 0.0) {
        discard;
    }

    // Box Blur für Shadow mit Custom Color
    float totalAlpha = 0.0;
    int samples = 0;

    // Box filter
    for (float i = -floor(radius); i <= floor(radius); i += 1.0) {
        vec4 smpl = texture2D(texture, uv + direction * i * texelSize);
        totalAlpha += smpl.a;
        samples++;
    }

    if (samples > 0) {
        totalAlpha /= float(samples);
    }

    gl_FragColor = vec4(startColor, totalAlpha);
}
