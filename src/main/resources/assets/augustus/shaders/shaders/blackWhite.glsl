#version 120

uniform sampler2D texture;
uniform float saturation;
uniform float contrast;
uniform float brightness;
uniform float invert;

varying vec2 uv;

void main() {
    vec4 color = texture2D(texture, uv);
    float luminance = dot(color.rgb, vec3(0.299, 0.587, 0.114));
    if (invert > 0.5) {
        luminance = 1.0 - luminance;
    }
    vec3 rgb = mix(vec3(luminance), color.rgb, clamp(saturation, 0.0, 1.0));
    rgb = (rgb - vec3(0.5)) * contrast + vec3(0.5);
    rgb *= brightness;
    gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), color.a);
}
