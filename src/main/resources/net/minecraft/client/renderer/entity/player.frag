#version 130

uniform sampler2D image;
uniform sampler2DArray skins;
uniform bool layered;
uniform float alphaRef;
uniform int fogMode;
in vec3 uv;
in vec4 diffuse;
in vec4 effect;
in float distanceToEye;

void main() {
    vec4 texel = layered ? texture(skins, uv) : texture(image, uv.xy);
    vec4 color = texel * diffuse;
    if (color.a <= alphaRef) discard;
    color.rgb = mix(color.rgb, effect.rgb, effect.a);
    if (fogMode != 0) {
        float d = distanceToEye * gl_Fog.density;
        float amount = fogMode == 2048 ? exp(-d) :
                       fogMode == 2049 ? exp(-d*d) : (gl_Fog.end - distanceToEye) * gl_Fog.scale;
        color.rgb = mix(gl_Fog.color.rgb, color.rgb, clamp(amount, 0.0, 1.0));
    }
    gl_FragColor = color;
}
