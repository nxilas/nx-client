#version 330

#moj_import <nxclient:frame.glsl>

// Letzter Schritt: Helles strahlt weich, dann werden die Farben wie bei einer Kamera abgerundet.
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    if (Scene.z > 0.0) {
        int taps = Extra.x < 0.5 ? 16 : Extra.x < 1.5 ? 28 : 44;
        vec3 sum = vec3(0.0);
        float weight = 0.0;
        float turn = dither(gl_FragCoord.xy) * PI * 2.0;
        for (int i = 0; i < taps; i++) {
            float part = (float(i) + 0.5) / float(taps);
            float a = float(i) * 2.399963 + turn;
            vec2 uv = texCoord + vec2(cos(a), sin(a)) * part * part * 0.075 * vec2(OutSize.y / OutSize.x, 1.0);
            vec3 s = texture(InSampler, clamp(uv, vec2(0.001), vec2(0.999))).rgb;
            float w = 1.0 - part * 0.7;
            sum += s * smoothstep(0.70, 1.0, max(s.r, max(s.g, s.b))) * w;
            weight += w;
        }
        c += sum / weight * Scene.z * (1.0 - c * 0.7);
    }
    // Sanfte Kurve: tiefe Schatten, Helles brennt nicht aus.
    vec3 x = max(c, 0.0) * 1.06;
    vec3 curve = (x * (2.2 * x + 0.12)) / (x * (2.0 * x + 0.62) + 0.10);
    c = mix(x, curve, 0.42);
    fragColor = vec4(clamp(c + (dither(gl_FragCoord.xy) - 0.5) / 255.0, 0.0, 1.0), 1.0);
}
