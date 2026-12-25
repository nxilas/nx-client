#version 330

#moj_import <minecraft:globals.glsl>

// Alle Nx-Shader in einem: Style sucht den Look aus.
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform NxConfig {
    float Style;
    float Power;
};

in vec2 texCoord;

out vec4 fragColor;

const vec3 LUMA = vec3(0.299, 0.587, 0.114);

vec3 at(vec2 uv) {
    return texture(InSampler, clamp(uv, vec2(0.001), vec2(0.999))).rgb;
}

vec3 saturate3(vec3 c, float amount) {
    return mix(vec3(dot(c, LUMA)), c, amount);
}

vec3 contrast(vec3 c, float amount) {
    return clamp((c - 0.5) * amount + 0.5, 0.0, 1.0);
}

// Sammelt Licht in einer Spirale um den Punkt. cut = ab welcher Helligkeit etwas leuchtet.
vec3 gather(float radius, float cut) {
    vec3 sum = vec3(0.0);
    float weight = 0.0;
    float scale = radius * OutSize.y / 1080.0;
    for (int i = 0; i < 28; i++) {
        float part = sqrt((float(i) + 0.5) / 28.0);
        float angle = float(i) * 2.399963;
        vec3 c = at(texCoord + vec2(cos(angle), sin(angle)) * part * scale / OutSize);
        float light = max(c.r, max(c.g, c.b));
        float w = 1.0 - part * 0.6;
        sum += c * smoothstep(cut, cut + 0.25, light) * w;
        weight += w;
    }
    return sum / weight;
}

float vignette(float strength) {
    vec2 d = (texCoord - 0.5) * vec2(1.0, 0.92);
    return 1.0 - strength * smoothstep(0.25, 0.80, length(d));
}

float grain() {
    return fract(sin(dot(gl_FragCoord.xy + fract(GameTime * 1200.0) * 91.7, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
}

float edges() {
    vec2 t = 1.2 / InSize;
    float a = dot(at(texCoord + vec2(-t.x, -t.y)), LUMA);
    float b = dot(at(texCoord + vec2(t.x, -t.y)), LUMA);
    float c = dot(at(texCoord + vec2(-t.x, t.y)), LUMA);
    float d = dot(at(texCoord + vec2(t.x, t.y)), LUMA);
    return length(vec2(a - d, b - c));
}

void main() {
    vec3 base = at(texCoord);
    vec3 c = base;
    int style = int(Style + 0.5);

    if (style == 0) {
        // Kräftig
        vec2 t = 1.0 / InSize;
        vec3 around = (at(texCoord + vec2(t.x, 0.0)) + at(texCoord - vec2(t.x, 0.0)) + at(texCoord + vec2(0.0, t.y)) + at(texCoord - vec2(0.0, t.y))) * 0.25;
        c = clamp(c + (c - around) * 0.45, 0.0, 1.0);
        c = contrast(saturate3(c, 1.38), 1.10);
    } else if (style == 1) {
        // Leuchten
        c = contrast(saturate3(c, 1.14), 1.05);
        c = 1.0 - (1.0 - c) * (1.0 - gather(34.0, 0.76) * 0.62);
    } else if (style == 2) {
        // Kino
        float l = dot(c, LUMA);
        c = mix(c, c * mix(vec3(0.72, 1.00, 1.16), vec3(1.18, 1.02, 0.80), smoothstep(0.15, 0.75, l)), 0.85);
        c = contrast(saturate3(c, 1.05), 1.14) * vignette(0.55) + grain() * 0.025;
    } else if (style == 3) {
        // Lila Nacht
        float l = dot(c, LUMA);
        vec3 night = mix(vec3(0.05, 0.02, 0.12), vec3(0.80, 0.62, 1.10), pow(l, 1.15));
        c = mix(c * vec3(0.72, 0.60, 0.98), night, 0.55);
        c = (c + gather(30.0, 0.66) * vec3(0.55, 0.35, 0.75)) * vignette(0.45);
    } else if (style == 4) {
        // Traum
        vec3 soft = gather(20.0, -0.3);
        c = mix(c, 1.0 - (1.0 - c) * (1.0 - soft * 0.62), 0.8);
        c = mix(saturate3(c, 1.08), vec3(1.0, 0.86, 0.94), 0.12);
    } else if (style == 5) {
        // Comic
        c = saturate3(c, 1.45);
        float l = max(dot(c, LUMA), 0.001);
        float steps = floor(l * 8.0 + 0.5) / 8.0;
        c = clamp(c * mix(1.0, (steps + 0.03) / l, 0.6), 0.0, 1.0);
        c *= 1.0 - smoothstep(0.17, 0.36, edges()) * 0.85;
    } else if (style == 6) {
        // Schwarz-Weiß
        c = contrast(vec3(dot(c, vec3(0.36, 0.52, 0.12))), 1.28) * vignette(0.5) + grain() * 0.045;
    } else if (style == 7) {
        // Retro
        vec2 grid = floor(OutSize / max(2.0, floor(OutSize.y / 270.0)));
        vec2 uv = (floor(texCoord * grid) + 0.5) / grid;
        float shift = 1.1 / grid.x;
        c = vec3(at(uv + vec2(shift, 0.0)).r, at(uv).g, at(uv - vec2(shift, 0.0)).b);
        c = floor(saturate3(c, 1.2) * 18.0 + 0.5) / 18.0;
        c *= 0.88 + 0.12 * step(0.5, fract(texCoord.y * grid.y * 0.5));
        c *= vignette(0.45) * 1.08;
    } else {
        // Sonnenuntergang
        float l = dot(c, LUMA);
        c *= mix(vec3(0.88, 0.70, 0.98), vec3(1.24, 1.00, 0.70), smoothstep(0.05, 0.7, l));
        c = contrast(saturate3(c, 1.12), 1.06);
        c = 1.0 - (1.0 - clamp(c, 0.0, 1.0)) * (1.0 - gather(32.0, 0.70) * vec3(0.62, 0.40, 0.20));
        c *= vignette(0.25);
    }
    fragColor = vec4(mix(base, clamp(c, 0.0, 1.0), Power), 1.0);
}
