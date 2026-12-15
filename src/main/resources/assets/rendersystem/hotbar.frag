#version 120

uniform sampler2D widgets;
uniform float slot;
uniform float alphaRef;

vec4 layer(vec4 behind, vec2 pixel, vec2 size, float top) {
    if (any(lessThan(pixel, vec2(0.0))) || any(greaterThanEqual(pixel, size))) {
        return behind;
    }
    vec4 src = texture2D(widgets, (pixel + vec2(0.0, top)) / 256.0);
    if (src.a <= alphaRef) {
        return behind;
    }
    return floor(mix(behind, src, src.a) * 255.0 + 0.5) / 255.0;
}

void main() {
    vec2 pixel = gl_TexCoord[0].xy * 256.0;
    vec4 bar = layer(vec4(0.0), pixel - vec2(1.0), vec2(182.0, 22.0), 0.0);
    vec4 result = layer(bar, pixel - vec2(20.0 * slot, 0.0), vec2(24.0, 22.0), 22.0);
    if (result.a == 0.0) {
        discard;
    }
    gl_FragColor = result;
}
