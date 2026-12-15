#version 120

uniform float offset;
uniform sampler2D tex;
uniform sampler2D mask;
uniform bool masked;
uniform vec2 resolution;

void main() {
    if (masked && texture2D(mask, (2.0 * gl_FragCoord.xy) / resolution).a <= 0.0) {
        discard;
    }

    vec4 color = texture2D(tex, (gl_FragCoord.xy + vec2(-1.0, 0.0) * offset) / resolution);
    color += texture2D(tex, (gl_FragCoord.xy + vec2(-0.5, 0.5) * offset) / resolution) * 2.0;
    color += texture2D(tex, (gl_FragCoord.xy + vec2(0.0, 1.0) * offset) / resolution);
    color += texture2D(tex, (gl_FragCoord.xy + vec2(0.5, 0.5) * offset) / resolution) * 2.0;
    color += texture2D(tex, (gl_FragCoord.xy + vec2(1.0, 0.0) * offset) / resolution);
    color += texture2D(tex, (gl_FragCoord.xy + vec2(0.5, -0.5) * offset) / resolution) * 2.0;
    color += texture2D(tex, (gl_FragCoord.xy + vec2(0.0, -1.0) * offset) / resolution);
    color += texture2D(tex, (gl_FragCoord.xy + vec2(-0.5, -0.5) * offset) / resolution) * 2.0;

    color /= 12.0;
    color.a = 1.0;
    gl_FragColor = color;
}