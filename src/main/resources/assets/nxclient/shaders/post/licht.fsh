#version 330

#moj_import <nxclient:frame.glsl>

// Erster Schritt: Wo ist Ecke, wo Schatten, wo Sonnenstrahl? Rot = Ecken, Grün = Sonnenlicht, Blau = Strahlen.
uniform sampler2D DepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 DepthSize;
};

in vec2 texCoord;

out vec4 fragColor;

float depthAt(vec2 uv) {
    return texture(DepthSampler, uv).r;
}

vec3 normalAt(vec2 uv, vec3 p) {
    vec2 t = 1.0 / DepthSize;
    vec3 l = p - toWorld(uv - vec2(t.x, 0.0), depthAt(uv - vec2(t.x, 0.0)));
    vec3 r = toWorld(uv + vec2(t.x, 0.0), depthAt(uv + vec2(t.x, 0.0))) - p;
    vec3 d = p - toWorld(uv - vec2(0.0, t.y), depthAt(uv - vec2(0.0, t.y)));
    vec3 u = toWorld(uv + vec2(0.0, t.y), depthAt(uv + vec2(0.0, t.y))) - p;
    vec3 n = normalize(cross(dot(l, l) < dot(r, r) ? l : r, dot(d, d) < dot(u, u) ? d : u));
    n = dot(n, p) > 0.0 ? -n : n;
    // Blöcke haben gerade Seiten, das macht die Richtung ruhig.
    vec3 a = abs(n);
    float m = max(a.x, max(a.y, a.z));
    return m > 0.94 ? sign(n) * step(vec3(m), a) : n;
}

float corners(vec3 p, vec3 n, float far, float turn) {
    int taps = Extra.x < 0.5 ? 6 : Extra.x < 1.5 ? 10 : 16;
    float radius = 0.95;
    vec3 side = toScreen(p + normalize(cross(p, vec3(0.0, 1.0, 0.0001))) * radius);
    vec2 spread = vec2(length((side.xy - texCoord) * vec2(OutSize.x / OutSize.y, 1.0)));
    spread = min(spread, vec2(0.16)) * vec2(OutSize.y / OutSize.x, 1.0);
    float sum = 0.0;
    for (int i = 0; i < taps; i++) {
        float part = (float(i) + 0.5) / float(taps);
        float a = (float(i) * 2.399963) + turn * PI * 2.0;
        vec2 uv = texCoord + vec2(cos(a), sin(a)) * sqrt(part) * spread;
        vec3 v = toWorld(uv, depthAt(uv)) - p;
        float dd = dot(v, v);
        sum += max(dot(v, n) - 0.03 - far * 0.0012, 0.0) / (dd + 0.06) * step(dd, 5.0);
    }
    return clamp(1.0 - sum / float(taps) * 2.1, 0.0, 1.0);
}

float sunlight(vec3 p, vec3 n, float far, float turn) {
    float facing = dot(n, Sun.xyz);
    float lit = smoothstep(-0.02, 0.28, facing);
    if (lit <= 0.0 || Light.y <= 0.0) {
        return lit;
    }
    int steps = Extra.x < 0.5 ? 10 : Extra.x < 1.5 ? 18 : 30;
    float reach = min(3.0 + far * 0.45, 14.0);
    vec3 start = p + n * (0.03 + far * 0.004);
    float blocked = 0.0;
    for (int i = 0; i < steps; i++) {
        float t = pow((float(i) + turn) / float(steps), 1.7) * reach + 0.02;
        vec3 q = start + Sun.xyz * t;
        vec3 s = toScreen(q);
        if (s.x < 0.0 || s.y < 0.0 || s.x > 1.0 || s.y > 1.0) {
            break;
        }
        float d = depthAt(s.xy);
        if (d >= 0.99999) {
            continue;
        }
        float behind = length(q) - length(toWorld(s.xy, d));
        if (behind > 0.03 + t * 0.02 + far * 0.003 && behind < 1.0 + t * 0.35) {
            vec2 edge = min(s.xy, 1.0 - s.xy);
            blocked = smoothstep(0.0, 0.06, min(edge.x, edge.y)) * (1.0 - smoothstep(0.75, 1.0, t / reach) * 0.6);
            break;
        }
    }
    return lit * (1.0 - blocked);
}

float rays(float turn) {
    vec3 s = toScreen(Sun.xyz * 500.0);
    if (Light.w <= 0.0 || s.z < 0.0) {
        return 0.0;
    }
    int steps = Extra.x < 0.5 ? 12 : Extra.x < 1.5 ? 22 : 36;
    vec2 way = (s.xy - texCoord);
    way *= min(1.0, 0.9 / max(length(way), 0.001));
    float sum = 0.0;
    float weight = 0.0;
    for (int i = 0; i < steps; i++) {
        float part = (float(i) + turn) / float(steps);
        vec2 uv = texCoord + way * part;
        float w = 1.0 - part * 0.55;
        if (uv.x > 0.0 && uv.y > 0.0 && uv.x < 1.0 && uv.y < 1.0) {
            sum += step(0.99999, depthAt(uv)) * w;
        }
        weight += w;
    }
    vec3 dir = normalize(toWorld(texCoord, 0.9));
    float toward = max(dot(dir, Sun.xyz), 0.0);
    return sum / weight * (pow(toward, 5.0) * 0.75 + pow(toward, 40.0) * 0.25);
}

void main() {
    float turn = dither(gl_FragCoord.xy);
    float depth = depthAt(texCoord);
    float ray = rays(turn);
    if (depth >= 0.99999) {
        fragColor = vec4(1.0, 1.0, ray, 1.0);
        return;
    }
    vec3 p = toWorld(texCoord, depth);
    float far = length(p);
    vec3 n = normalAt(texCoord, p);
    float fade = 1.0 - smoothstep(70.0, 130.0, far);
    float ao = Light.x <= 0.0 ? 1.0 : mix(1.0, corners(p, n, far, turn), fade);
    float sun = Light.z <= 0.0 || Extra.z < 0.5 ? 1.0 : mix(0.8, sunlight(p, n, far, turn), fade);
    fragColor = vec4(ao, sun, ray, 1.0);
}
