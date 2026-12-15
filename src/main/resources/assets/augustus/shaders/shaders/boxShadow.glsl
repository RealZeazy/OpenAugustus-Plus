#version 120

uniform sampler2D texture;
uniform sampler2D mask;
uniform vec2 texelSize;
uniform vec2 direction;
uniform float radius;

varying vec2 uv;

void main() {
    if (direction.y > 0.0 && texture2D(mask, uv).a > 0.0) {
        discard;
    }

    // Box Blur für Shadow (nutzt Original-Farbe wie Gaussian)
    vec3 color = vec3(0.0);
    float totalAlpha = 0.0;
    float totalWeight = 0.0;

    // Box filter - alpha-gewichtete Farb-Akkumulation
    for (float i = -floor(radius); i <= floor(radius); i += 1.0) {
        vec4 smpl = texture2D(texture, uv + direction * i * texelSize);
        float weight = smpl.a;  // Gewicht = Alpha
        color += smpl.rgb * weight;  // Farbe mit Alpha gewichtet
        totalAlpha += smpl.a;
        totalWeight += weight;
    }

    // Durchschnitt berechnen
    float count = floor(radius) * 2.0 + 1.0;
    totalAlpha /= count;

    // Farbe durch Gewichtungs-Summe teilen (nur wo Alpha war)
    if (totalWeight > 0.01) {
        color /= totalWeight;
    }

    gl_FragColor = vec4(color, totalAlpha);
}



