#version 150
in vec2 uv; out vec4 oCol; uniform sampler2D uDepth; uniform float uFar; uniform vec2 uProj;                // sombra de contato: quanto cada ponto esta tapado pelos vizinhos
float zAt(vec2 p) { float d = texture(uDepth, p).r; return .05 * uFar / (uFar - d * (uFar - .05)); }
vec3 pos(vec2 p) { float z = zAt(p); return vec3((p * 2.0 - 1.0) * z / uProj, -z); }
void main() {
    vec3 P = pos(uv); if (-P.z > 70.0) { oCol = vec4(1); return; }
    vec2 px = 1.0 / vec2(textureSize(uDepth, 0)) * 1.5;
    vec3 a = pos(uv + vec2(px.x, 0)) - P, b = P - pos(uv - vec2(px.x, 0)), c = pos(uv + vec2(0, px.y)) - P, d = P - pos(uv - vec2(0, px.y));
    vec3 n = normalize(cross(dot(a, a) < dot(b, b) ? a : b, dot(c, c) < dot(d, d) ? c : d)); if (dot(n, P) > 0.0) n = -n;
    float h = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453), ao = 0.0; vec3 u = normalize(cross(n, abs(n.y) < .9 ? vec3(0, 1, 0) : vec3(1, 0, 0))), w = cross(n, u);
    for (int i = 0; i < 16; i++) {
        float t = float(i) * 2.39996 + h * 6.2832, z = 1.0 - (float(i) + .5) / 16.0 * .9, r = sqrt(1.0 - z * z);
        vec3 s = P + n * .01 + (u * cos(t) * r + w * sin(t) * r + n * z) * (.05 + .75 * fract(h + float(i) * .618));
        vec2 e = s.xy * uProj / -s.z * .5 + .5; float df = -s.z - zAt(e); ao += step(.015 - s.z * .0015, df) * smoothstep(1.3, .3, df);
    }
    oCol = vec4(vec3(mix(pow(clamp(1.0 - ao / 16.0 * 1.2, 0.0, 1.0), 1.4), 1.0, smoothstep(40.0, 70.0, -P.z))), 1.0);
}
