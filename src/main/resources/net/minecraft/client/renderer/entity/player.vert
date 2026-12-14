#version 130

in vec3 corner;
in vec3 face;
in vec4 coefficients;
in vec2 itemUV;
in vec4 rowX;
in vec4 rowY;
in vec4 rowZ;
in vec4 lightLayerTime;
in vec4 tint;
in vec4 overlay;
in vec4 originU;
in vec4 spanV;
in vec4 dimensions;

uniform sampler2D lightMap;
uniform bool item;
uniform bool lit;
uniform bool lightmapped;
uniform bool radial;
uniform int glint;

out vec3 uv;
out vec4 diffuse;
out vec4 effect;
out float distanceToEye;

void main() {
    mat3 rotation = transpose(mat3(rowX.xyz, rowY.xyz, rowZ.xyz));
    vec3 selector = corner;
    vec4 factors = coefficients;
    // ModelBox.flipFace reverses vertex order as well as the face normal.
    if (!item && spanV.x < 0.0) {
        if (face.y == 0.0) {
            selector.y = 1.0 - selector.y;
            factors.z = 1.0 - factors.z;
        } else {
            selector.z = 1.0 - selector.z;
            factors.w = 1.0 - factors.w;
        }
    }
    vec3 point = item ? corner : originU.xyz + spanV.xyz * selector;
    vec3 position = rotation * point + vec3(rowX.w, rowY.w, rowZ.w);
    vec4 eye = gl_ModelViewMatrix * vec4(position, 1.0);
    gl_Position = gl_ProjectionMatrix * eye;
    distanceToEye = radial ? length(eye.xyz) : abs(eye.z);

    vec2 base = item ? itemUV : vec2(originU.w + dot(factors.xy, dimensions.xy),
                                     spanV.w + dot(factors.zw, dimensions.zw));
    if (glint != 0) {
        bool first = glint == 1;
        float angle = radians(item ? (first ? -50.0 : 10.0) : (first ? 30.0 : -30.0));
        mat2 spin = mat2(cos(angle), sin(angle), -sin(angle), cos(angle));
        if (item) {
            base = spin * (8.0 * base) + vec2(first ? lightLayerTime.z : lightLayerTime.w, 0.0);
        } else {
            base = spin * (base + vec2(0.0, lightLayerTime.w * (first ? 0.02 : 0.08))) / 3.0;
        }
    } else {
        base = (gl_TextureMatrix[0] * vec4(base, 0.0, 1.0)).xy;
    }
    uv = vec3(base, lightLayerTime.z);
    diffuse = tint;
    if (item && glint == 0) diffuse *= coefficients;
    if (lit && glint == 0) {
        vec3 n = face;
        if (!item) n.x *= sign(spanV.x);
        // Match the signed byte normals of the compatibility vertex arrays.
        n = (254.0 * n + 1.0) / 255.0;
        vec3 normal = normalize(gl_NormalMatrix * (rotation * n)) * length(n);
        vec3 illumination = gl_LightModel.ambient.rgb;
        illumination += gl_LightSource[0].diffuse.rgb * max(dot(normal, normalize(gl_LightSource[0].position.xyz)), 0.0);
        illumination += gl_LightSource[1].diffuse.rgb * max(dot(normal, normalize(gl_LightSource[1].position.xyz)), 0.0);
        diffuse.rgb = clamp(diffuse.rgb * illumination, 0.0, 1.0);
    }
    vec2 lm = (gl_TextureMatrix[1] * vec4(lightLayerTime.xy, 0.0, 1.0)).xy;
    vec3 light = lightmapped ? textureLod(lightMap, lm, 0.0).rgb : vec3(1.0);
    diffuse.rgb *= light;
    effect = vec4(overlay.rgb * light, overlay.a);
}
