#version 330

// Kommt jedes Bild neu aus dem Spiel: Kamera, Sonne und Himmel. Positionen sind relativ zur Kamera.
layout(std140) uniform NxFrame {
    mat4 ToWorld;
    mat4 ToScreen;
    vec4 Sun;       // Richtung, w = Stärke
    vec4 SunColor;  // w = 1 in der Nacht
    vec4 Zenith;    // w = wie viel Himmel an der Kamera ankommt
    vec4 Horizon;   // w = Regen
    vec4 Eye;       // Kameraposition (gekürzt), w = Zeit in Sekunden
    vec4 Extra;     // x = Qualität, y = unter Wasser, z = Welt hat Himmel, w = Sichtweite
};

layout(std140) uniform NxLook {
    vec4 Light;  // Ecken abdunkeln, Schatten, Sonnenlicht, Strahlen
    vec4 Scene;  // Wasser, Dunst, Leuchten, Himmel
    vec4 Tint;   // Färbung vom Licht, w = Umrisse
};

const float PI = 3.14159265;

vec3 toWorld(vec2 uv, float depth) {
    vec4 h = ToWorld * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    return h.xyz / h.w;
}

vec3 toScreen(vec3 p) {
    vec4 h = ToScreen * vec4(p, 1.0);
    return h.w <= 0.01 ? vec3(-9.0) : vec3(h.xy / h.w * 0.5 + 0.5, h.w);
}

float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

// Gleichmäßiges Rauschen pro Bildpunkt, verschwindet beim Weichzeichnen fast ganz.
float dither(vec2 pixel) {
    return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715))));
}

float luma(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

// Himmel mit Verlauf, Schein um die Sonne und feinen Schleierwolken.
vec3 sky(vec3 dir, bool clouds) {
    float up = max(dir.y, 0.0);
    vec3 c = mix(Horizon.rgb, Zenith.rgb, pow(up, 0.45));
    float mu = max(dot(dir, Sun.xyz), 0.0);
    float clear = 1.0 - Horizon.w * 0.85;
    c += SunColor.rgb * (pow(mu, 6.0) * 0.10 + pow(mu, 48.0) * 0.22 + pow(mu, 700.0) * 0.9) * clear * mix(1.0, 0.35, SunColor.w);
    if (clouds && dir.y > 0.02) {
        vec2 p = (dir.xz / (dir.y + 0.12)) * 1.6 + Eye.xz * 0.0012 + Eye.w * 0.010;
        float n = noise(p) * 0.5 + noise(p * 2.1 + 7.0) * 0.27 + noise(p * vec2(4.6, 3.9) + 3.0) * 0.15 + noise(p * 9.3) * 0.08;
        float cover = smoothstep(0.50 - Horizon.w * 0.25, 0.86, n) * smoothstep(0.02, 0.28, dir.y);
        vec3 white = mix(Horizon.rgb, SunColor.rgb, 0.45 + 0.4 * pow(mu, 4.0)) * mix(1.12, 0.30, SunColor.w);
        c = mix(c, white, cover * 0.62);
    }
    return c;
}
