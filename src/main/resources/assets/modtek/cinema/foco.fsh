#version 150
in vec2 uv; out vec4 oCol; uniform sampler2D uColor; uniform float uFocus, uLens;
float coc(float z, float H) { return clamp((abs(z - uFocus) - 2.2) / z * uLens, 0.0, 1.0) * H * .013; }
void main() {
    vec2 sz = vec2(textureSize(uColor, 0)); vec4 c = texture(uColor, uv); float me = coc(c.a, sz.y), R = sz.y * .013; vec3 s = c.rgb; float w = 1.0;
    float h = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) * 6.2832;
    for (int i = 0; i < 44; i++) {
        float r = sqrt((float(i) + .5) / 44.0) * R, t = float(i) * 2.39996 + h * .15; vec4 q = textureLod(uColor, uv + vec2(cos(t), sin(t)) * r / sz, 0.0);
        float k = coc(q.a, sz.y); if (q.a > c.a) k = min(k, me);                 // o fundo nao vaza por cima do que esta em foco
        float m = smoothstep(r - 1.0, r + 1.0, k); vec3 b = min(q.rgb, vec3(14.0)); s += b * m * (1.0 + dot(b, vec3(.1))); w += m * (1.0 + dot(b, vec3(.1)));
    }
    oCol = vec4(s / w, 1.0);
}
