#version 330

#moj_import <nxclient:frame.glsl>

// Zweiter Schritt: Licht, Wasser, Dunst und Himmel zusammensetzen.
uniform sampler2D InSampler;
uniform sampler2D DepthSampler;
uniform sampler2D LichtSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 DepthSize;
    vec2 LichtSize;
};

in vec2 texCoord;

out vec4 fragColor;

float depthAt(vec2 uv) {
    return texture(DepthSampler, uv).r;
}

// Mittelt das verrauschte Licht mit Nachbarn auf derselben Fläche.
vec3 smoothLight(vec3 p, float far) {
    vec2 t = 1.0 / LichtSize;
    vec3 sum = vec3(0.0);
    float weight = 0.0;
    for (int x = -2; x <= 2; x++) {
        for (int y = -2; y <= 2; y++) {
            vec2 uv = texCoord + vec2(float(x), float(y)) * t;
            float d = depthAt(uv);
            float gap = d >= 0.99999 ? 1000.0 : abs(length(toWorld(uv, d)) - far);
            float w = exp(-gap * 6.0 / (0.3 + far * 0.06)) + 0.0001;
            sum += texture(LichtSampler, uv).rgb * w;
            weight += w;
        }
    }
    return sum / weight;
}

float rayBlur() {
    vec2 t = 2.0 / LichtSize;
    float sum = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            sum += texture(LichtSampler, texCoord + vec2(float(x), float(y)) * t).b;
        }
    }
    return sum / 9.0;
}

vec3 waves(vec2 p, float far) {
    float t = Eye.w;
    float e = 0.08;
    #define WAVE(q) (noise((q) * 0.9 + vec2(t * 0.55, t * 0.35)) * 0.55 + noise((q) * 2.3 - vec2(t * 0.75, -t * 0.4)) * 0.30 + noise((q) * 5.1 + vec2(-t, t * 0.9)) * 0.15)
    float h = WAVE(p);
    vec2 slope = vec2(WAVE(p + vec2(e, 0.0)) - h, WAVE(p + vec2(0.0, e)) - h) / e;
    return normalize(vec3(-slope.x * 0.11, 1.0, -slope.y * 0.11) * vec3(1.0 / (1.0 + far * 0.07), 1.0, 1.0 / (1.0 + far * 0.07)));
}

// Sucht im Bild, was sich spiegelt. a = 0, wenn dort nichts zu finden ist.
vec4 mirror(vec3 p, vec3 dir, float turn) {
    int steps = Extra.x < 0.5 ? 14 : Extra.x < 1.5 ? 26 : 44;
    float t = 0.12 + length(p) * 0.01;
    float before = 0.0;
    float grow = Extra.x < 0.5 ? 1.42 : Extra.x < 1.5 ? 1.22 : 1.13;
    t *= 0.8 + 0.4 * turn;
    for (int i = 0; i < steps; i++) {
        vec3 q = p + dir * t;
        vec3 s = toScreen(q);
        if (s.x < 0.0 || s.y < 0.0 || s.x > 1.0 || s.y > 1.0) {
            return vec4(0.0);
        }
        float d = depthAt(s.xy);
        float behind = length(q) - length(toWorld(s.xy, d));
        if (d < 0.99999 && behind > 0.0 && behind < 0.8 + (t - before) * 1.8) {
            float a = before;
            float b = t;
            for (int k = 0; k < 5; k++) {
                float m = (a + b) * 0.5;
                vec3 sm = toScreen(p + dir * m);
                if (length(p + dir * m) > length(toWorld(sm.xy, depthAt(sm.xy)))) {
                    b = m;
                } else {
                    a = m;
                }
            }
            vec2 uv = toScreen(p + dir * b).xy;
            vec2 edge = min(uv, 1.0 - uv);
            return vec4(texture(InSampler, uv).rgb, smoothstep(0.0, 0.10, min(edge.x, edge.y)));
        }
        before = t;
        t = t * grow + 0.05;
    }
    return vec4(0.0);
}

float outline(float far) {
    vec2 t = 1.35 / OutSize;
    float s = 0.0;
    float a = length(toWorld(texCoord + vec2(t.x, 0.0), depthAt(texCoord + vec2(t.x, 0.0))));
    float b = length(toWorld(texCoord - vec2(t.x, 0.0), depthAt(texCoord - vec2(t.x, 0.0))));
    float c = length(toWorld(texCoord + vec2(0.0, t.y), depthAt(texCoord + vec2(0.0, t.y))));
    float d = length(toWorld(texCoord - vec2(0.0, t.y), depthAt(texCoord - vec2(0.0, t.y))));
    // Kanten knicken die Entfernung, glatte Flächen nicht.
    s = max(abs(a + b - 2.0 * far), abs(c + d - 2.0 * far));
    return smoothstep(0.006, 0.022, s / far) * (1.0 - smoothstep(60.0, 110.0, far));
}

void main() {
    vec3 base = texture(InSampler, texCoord).rgb;
    float depth = depthAt(texCoord);
    vec3 p = toWorld(texCoord, min(depth, 0.99999));
    vec3 dir = normalize(p);
    float open = Zenith.w * Extra.z;
    float dry = 1.0 - Extra.y;
    float ray = rayBlur() * Light.w * Sun.w * open * (1.0 - Horizon.w * 0.8);
    vec3 glow = SunColor.rgb * Tint.rgb * ray * 0.55;

    if (depth >= 0.99999) {
        vec3 c = base;
        if (Extra.z > 0.5 && dry > 0.5) {
            vec3 own = sky(dir, Extra.x > 0.5) * Tint.rgb;
            c = mix(base, own, Scene.w);
            // Sonne, Mond und Sterne von Minecraft bleiben sichtbar.
            float extra = max(luma(base) - luma(mix(Horizon.rgb, Zenith.rgb, 0.5)) - 0.12, 0.0) * mix(smoothstep(0.90, 0.97, luma(base)), 1.0, SunColor.w);
            c += base * extra * Scene.w;
        }
        fragColor = vec4(c + glow * (1.0 - c * 0.5), 1.0);
        return;
    }

    float far = length(p);
    float turn = dither(gl_FragCoord.xy);
    vec3 light = smoothLight(p, far);
    float height = fract(p.y + Eye.y);
    bool flatTop = false;
    {
        vec2 t = 1.0 / DepthSize;
        vec3 a = toWorld(texCoord + vec2(t.x * 2.0, 0.0), depthAt(texCoord + vec2(t.x * 2.0, 0.0)));
        vec3 b = toWorld(texCoord - vec2(t.x * 2.0, 0.0), depthAt(texCoord - vec2(t.x * 2.0, 0.0)));
        float slack = 0.004 + far * 0.0016;
        flatTop = p.y < -0.05 && min(abs(a.y - p.y), abs(b.y - p.y)) < slack;
    }
    // Stilles Wasser steht immer genau acht Neuntel hoch, daran erkennt man es sicher.
    bool water = Scene.x > 0.0 && dry > 0.5 && flatTop && abs(height - 0.8889) < 0.006 + far * 0.0011
        && base.b > base.r * 1.08 && far < 110.0;
    vec3 c = base;
    vec3 n = vec3(0.0, 1.0, 0.0);
    vec2 ground = p.xz + Eye.xz;

    if (water) {
        n = waves(ground, far);
        vec2 bend = texCoord + n.xz * 0.10 / (1.0 + far * 0.12);
        if (depthAt(bend) >= depth - 0.0005) {
            c = texture(InSampler, bend).rgb;
        }
        c = mix(c, c * vec3(0.66, 1.00, 1.00), 0.75 * Scene.x);
    }

    // Sonnenlicht und Himmelslicht. Dunkle Stellen wie Höhlen bleiben, wie sie sind.
    float seen = open * smoothstep(0.03, 0.20, luma(base)) * Light.z;
    float power = Sun.w * (1.0 - Horizon.w * 0.75);
    vec3 shade = mix(vec3(1.0), mix(vec3(0.60, 0.68, 0.86), Zenith.rgb + 0.35, 0.30), 0.40 + 0.60 * Light.y);
    shade = mix(shade, vec3(0.92, 0.98, 1.16), SunColor.w * 0.8);
    vec3 warm = vec3(1.0) + (SunColor.rgb * 1.02 - 0.42) * 0.62 * power;
    vec3 lit = mix(shade, warm, mix(0.55, light.g, power));
    c *= mix(vec3(1.0), lit * mix(vec3(1.0), Tint.rgb, 0.85), seen);
    c *= mix(1.0, light.r, Light.x * (water ? 0.35 : 1.0));

    float puddle = 0.0;
    if (!water && Horizon.w > 0.1 && flatTop && dry > 0.5 && Scene.x > 0.0 && far < 60.0 && open > 0.3) {
        puddle = smoothstep(0.46, 0.70, noise(ground * 0.35)) * Horizon.w * 0.55;
        n = waves(ground * 2.0, far + 20.0);
    }
    if (water || puddle > 0.02) {
        vec3 r = reflect(dir, n);
        r.y = abs(r.y);
        vec4 hit = mirror(p + vec3(0.0, 0.02, 0.0), r, turn);
        vec3 above = Extra.z > 0.5 ? sky(r, Extra.x > 0.5) * Tint.rgb * mix(0.25, 1.0, open) : c * 0.6;
        vec3 seenIn = mix(above, hit.rgb, hit.a);
        float fresnel = 0.05 + 0.95 * pow(1.0 - max(dot(-dir, n), 0.0), 4.0);
        c = mix(c, seenIn, clamp(fresnel * 0.92 + 0.05, 0.0, 0.92) * (water ? Scene.x : puddle));
        float spark = pow(max(dot(r, Sun.xyz), 0.0), 340.0) * 2.4 + pow(max(dot(r, Sun.xyz), 0.0), 40.0) * 0.14;
        c += SunColor.rgb * Tint.rgb * spark * power * open * light.g * (1.0 - hit.a) * (water ? Scene.x : puddle);
    }

    if (Tint.w > 0.0) {
        c *= 1.0 - outline(far) * Tint.w;
    }
    if (Extra.z > 0.5 && dry > 0.5) {
        float haze = (1.0 - exp(-pow(far / max(Extra.w, 48.0), 2.0) * 1.9)) * Scene.y;
        vec3 fog = sky(normalize(vec3(dir.x, max(dir.y, 0.02), dir.z)), false) * Tint.rgb;
        c = mix(c, fog, clamp(haze, 0.0, 0.95) * open);
    }
    fragColor = vec4(c + glow * (1.0 - c * 0.5), 1.0);
}
