#version 120

uniform sampler2D tex;
uniform vec2 resolution;
uniform float contrast;
uniform float grayscale;
uniform float premultiplied;

void main() {
    vec2 uv = gl_FragCoord.xy / resolution;
    vec4 color = texture2D(tex, uv);
    if (grayscale < 0.5) {
        gl_FragColor = color;
        return;
    }

    float alpha = color.a;
    vec3 rgb = color.rgb;
    if (premultiplied > 0.5 && alpha > 0.0001) {
        rgb = clamp(rgb / alpha, 0.0, 1.0);
    }

    float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    float t = max(contrast, 0.0);
    if (t < 0.0001) {
        luma = 0.5;
    } else if (luma < 0.5) {
        luma = 0.5 * pow(clamp(2.0 * luma, 0.0, 1.0), t);
    } else {
        luma = 1.0 - 0.5 * pow(clamp(2.0 * (1.0 - luma), 0.0, 1.0), t);
    }

    vec3 outRgb = vec3(clamp(luma, 0.0, 1.0));
    if (premultiplied > 0.5) {
        outRgb *= alpha;
    }

    gl_FragColor = vec4(outRgb, color.a);
}
