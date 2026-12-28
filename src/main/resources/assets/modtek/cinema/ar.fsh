#version 150
in vec2 uv; out vec4 oCol;                                       // rgb = poeira iluminada, a = sombra de canto
uniform sampler2D uDepth, uShadow; uniform mat4 uShadowVP, uVP;
uniform vec3 uCam, uRight, uUp, uFwd, uKeyPos, uKeyDir, uKeyCol; uniform vec2 uTan; uniform float uTime; uniform vec4 uLightPos[10]; uniform vec3 uLightCol[10]; uniform int uLights;
const float N = 1.0, F = 220.0;
float zAt(vec2 p) { float d = texture(uDepth, p).r; return N * F / (F - d * (F - N)); }
vec3 pos(vec2 p) { vec2 q = (p * 2.0 - 1.0) * uTan; return uCam + (uFwd + uRight * q.x + uUp * q.y) * zAt(p); }
float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }
float n3(vec3 p) { return .5 + .5 * sin(p.x * 1.1 + sin(p.y * .9 + uTime * .3)) * sin(p.z * 1.3 + sin(p.x * .7 - uTime * .2)); }
void main() {
    vec3 P = pos(uv); vec2 px = 1.0 / vec2(textureSize(uDepth, 0)) * 1.5;
    vec3 a = pos(uv + vec2(px.x, 0)) - P, b = P - pos(uv - vec2(px.x, 0)), c = pos(uv + vec2(0, px.y)) - P, d = P - pos(uv - vec2(0, px.y));
    vec3 n = normalize(cross(dot(a, a) < dot(b, b) ? a : b, dot(c, c) < dot(d, d) ? c : d)); if (dot(n, uCam - P) < 0.0) n = -n;
    float h = hash(gl_FragCoord.xy), ao = 0.0;
    for (int i = 0; i < 14; i++) {
        float t = float(i) * 2.39996 + h * 6.2832, z = 1.0 - (float(i) + .5) / 14.0 * .92, r = sqrt(1.0 - z * z);
        vec3 u = normalize(cross(n, abs(n.y) < .9 ? vec3(0, 1, 0) : vec3(1, 0, 0))), w = cross(n, u);
        vec3 s = P + (u * cos(t) * r + w * sin(t) * r + n * z) * (.25 + 2.3 * fract(h + float(i) * .618));
        vec4 q = uVP * vec4(s, 1.0); vec2 e = q.xy / q.w * .5 + .5; float ze = zAt(e), df = q.w - ze;
        ao += step(.06, df) * smoothstep(3.2, .4, df);
    }
    ao = pow(clamp(1.0 - ao / 14.0 * 1.15, 0.0, 1.0), 1.5);
    vec3 dir = P - uCam; float len = length(dir); dir /= len; len = min(len, 60.0);
    vec3 vol = vec3(0); float st = len / 22.0;
    for (int i = 0; i < 22; i++) {
        vec3 p = uCam + dir * st * (float(i) + h); vec3 L = normalize(uKeyPos - p); float cone = smoothstep(.80, .97, dot(-L, uKeyDir));
        if (cone > 0.0) { vec4 q = uShadowVP * vec4(p, 1.0); vec3 s = q.xyz / q.w * .5 + .5; vol += uKeyCol * cone * step(s.z - .0004, texture(uShadow, s.xy).r) * (.45 + .8 * n3(p * .35)) * .00006 * st; }
        for (int k = 0; k < min(uLights, 4); k++) { vec3 e = uLightPos[k].xyz - p; vol += uLightCol[k] * .00032 * st / (1.0 + dot(e, e) * .5); }
    }
    oCol = vec4(vol, ao);
}
