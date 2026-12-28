#version 150
in vec3 vPos, vNor, vObj; in vec2 vUV; in float vEdge; flat in int vMat;
uniform vec3 uCam, uKeyPos, uKeyDir, uKeyCol;
uniform mat4 uShadowVP;
uniform sampler2D uShadow, uSkin;
uniform vec4 uTint;          // cor da peca branca; a = quanto troca a cor do material
uniform float uGlow, uTime, uSoft, uAlpha;
uniform vec4 uPin;           // xy = ponto fixo da skin (dedos), zw = onde fica a manga
uniform vec3 uEye;           // forca, olhar x, olhar y
uniform vec3 uDay;           // luz do mundo em volta da bancada
uniform vec4 uLightPos[10]; uniform vec3 uLightCol[10]; uniform int uLights;
out vec4 oCol;

float hash(vec3 p) { p = fract(p * .3183099 + .1); p *= 17.0; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }
float noise(vec3 x) {
    vec3 i = floor(x), f = fract(x); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash(i), hash(i + vec3(1,0,0)), f.x), mix(hash(i + vec3(0,1,0)), hash(i + vec3(1,1,0)), f.x), f.y),
               mix(mix(hash(i + vec3(0,0,1)), hash(i + vec3(1,0,1)), f.x), mix(hash(i + vec3(0,1,1)), hash(i + vec3(1,1,1)), f.x), f.y), f.z);
}
float fbm(vec3 p) { return noise(p) * .55 + noise(p * 2.1 + 3.1) * .28 + noise(p * 4.3 + 7.7) * .17; }

float shadow(vec3 p, vec3 n) {
    vec4 q = uShadowVP * vec4(p + n * .09, 1.0);
    vec3 s = q.xyz / q.w * .5 + .5;
    if (s.x < 0.0 || s.y < 0.0 || s.x > 1.0 || s.y > 1.0 || s.z > 1.0) return 1.0;
    float a = hash(vec3(gl_FragCoord.xy, 1.0)) * 6.2832, bias = .00035, avg = 0.0, cnt = 0.0;
    float near = .012;
    for (int i = 0; i < 10; i++) {                    // procura quem faz a sombra: longe = borda macia
        float r = sqrt((float(i) + .5) / 10.0), t = float(i) * 2.39996 + a;
        float d = texture(uShadow, s.xy + vec2(cos(t), sin(t)) * r * near).r;
        if (d < s.z - bias) { avg += d; cnt += 1.0; }
    }
    if (cnt < .5) return 1.0;
    float zr = 90.0 * 8.0 / (90.0 - s.z * 82.0), zb = 90.0 * 8.0 / (90.0 - avg / cnt * 82.0);
    float w = clamp((zr - zb) / zb * .055, .0006, .014), lit = 0.0;
    for (int i = 0; i < 20; i++) {
        float r = sqrt((float(i) + .5) / 20.0), t = float(i) * 2.39996 + a;
        lit += step(s.z - bias, texture(uShadow, s.xy + vec2(cos(t), sin(t)) * r * w).r);
    }
    return lit / 20.0;
}

float soft(vec2 p, vec2 h, float b) {
    vec2 q = smoothstep(h + b, h - b, abs(p));
    return q.x * q.y * (h.x * h.y) / ((h.x + b * .7) * (h.y + b * .7));
}
// reflexo simples: ceu claro em cima, escuro embaixo
vec3 env(vec3 d) { return mix(vec3(.02, .024, .034), vec3(.10, .12, .15) + uDay * .45, smoothstep(-.3, .9, d.y)); }

vec3 brdf(vec3 N, vec3 V, vec3 L, vec3 alb, float met, float rgh, out float nl) {
    vec3 H = normalize(V + L); nl = max(dot(N, L), 0.0);
    float nv = max(dot(N, V), .04), nh = max(dot(N, H), 0.0), vh = max(dot(V, H), 0.0), a = rgh * rgh, a2 = a * a;
    float d = nh * nh * (a2 - 1.0) + 1.0, k = (rgh + 1.0) * (rgh + 1.0) / 8.0;
    vec3 F0 = mix(vec3(.04), alb, met), F = F0 + (1.0 - F0) * pow(1.0 - vh, 5.0);
    float G = 1.0 / ((nl * (1.0 - k) + k) * (nv * (1.0 - k) + k));
    return (1.0 - F) * (1.0 - met) * alb / 3.1416 + F * a2 / (3.1416 * d * d) * G * .25;
}

vec3 lin(float r, float g, float b) { return pow(vec3(r, g, b) / 255.0, vec3(2.2)); }

void main() {
    vec3 N = normalize(vNor), V = normalize(uCam - vPos), P = floor(vObj + .013);      // P = pixel do bloco
    float tone = vEdge * 2.0 - 1.0, h = hash(P + 3.7), n1 = noise(vPos * .5);
    vec3 alb = vec3(.5), emi = vec3(0); float met = 0.0, rgh = .62, alpha = 1.0, grain = .05;
    if (vMat == 0) alb = lin(80., 86., 98.);
    else if (vMat == 1) alb = lin(112., 118., 130.);
    else if (vMat == 2) { alb = lin(142., 148., 160.); met = .3; rgh = .5; }
    else if (vMat == 3) alb = lin(38., 40., 48.);
    else if (vMat == 4) { alb = lin(38., 122., 142.); met = .1; rgh = .55; }
    else if (vMat == 5) { alb = vec3(.2); emi = vec3(.30, .82, 1.0) * 1.5; }
    else if (vMat == 6) { alb = vec3(.2); emi = vec3(1.0, .40, .08) * 1.7; }
    else if (vMat == 7) { alb = lin(206., 44., 38.); emi = vec3(1.0, .07, .03) * .12; }
    else if (vMat == 8) { alb = lin(44., 56., 88.); alb = mix(alb, lin(84., 108., 156.), max(step(mod(P.x, 4.0), .5), step(mod(P.z, 4.0), .5)) * .45); }
    else if (vMat == 9) { alb = lin(252., 200., 74.); met = .45; rgh = .36; }
    else if (vMat == 10) {                                   // silicio: cada pixel puxa para uma cor, e muda com o angulo
        float c = max(dot(N, V), 0.0); vec3 ir = .5 + .5 * cos(6.2832 * (vec3(.0, .33, .67) + c * .9 + hash(P) * .22 + (P.x + P.z) * .045));
        alb = mix(lin(62., 58., 124.), ir * .30, .20); alb *= mod(P.x + P.z, 2.0) < .5 ? .90 : 1.0; met = .25; rgh = .4; grain = .0; }
    else if (vMat == 12) {                                   // o olho e uma tela: iris e pupila de pixel, que andam com o olhar
        vec2 d = (floor((vObj.xy - uEye.yz) * 2.0) + .5) / 2.0; float r = max(max(abs(d.x), abs(d.y)), (abs(d.x) + abs(d.y)) * .72), pw = uEye.x;
        alb = lin(20., 14., 16.);
        vec3 col = r < 2.7 && r > 2.1 ? vec3(1.0, .13, .02) * .9 : r <= 2.1 && r > 1.6 ? vec3(.10, .012, .004) : r <= 1.6 ? vec3(1.0, .26, .03) * (.75 + .4 * hash(vec3(d, floor(uTime * 3.0)))) : vec3(0);
        if (abs(d.x) < .5 && abs(d.y) < 1.5) col = vec3(1.0, .84, .42) * 2.3;
        emi = pw * col; if (abs(d.y) > 9.0) emi = vec3(0); }
    else if (vMat == 13) { alb = lin(34., 122., 92.); if (mod(P.x, 2.0) < .5 && hash(vec3(P.x, 1.0, 2.0)) > .4) alb = lin(60., 158., 112.); }
    else if (vMat == 14) { alb = vec3(.75); grain = 0.0; }
    else if (vMat == 18) {
        vec4 s = texture(uSkin, (floor(vUV) + .5) / 64.0); if (s.a < .1) discard;
        alb = pow(s.rgb, vec3(2.2)); rgh = .8; grain = 0.0; }
    else if (vMat == 19) { alb = lin(14., 16., 22.); rgh = .3; grain = .0; }
    else if (vMat == 20) { alb = lin(212., 122., 74.); met = .4; rgh = .42; }
    if (vMat < 5 || vMat == 8 || vMat == 9 || vMat == 20 || vMat == 13) {
        alb *= 1.0 + grain * (step(.80, h) * 1.4 - step(h, .20) * 1.4);
        alb *= tone > 0.0 ? 1.0 + tone * .42 : 1.0 + tone * .48;
    }
    if (vMat == 14 || uTint.a > 0.0) alb = mix(alb, pow(uTint.rgb, vec3(2.2)), vMat == 14 ? 1.0 : uTint.a);
    if (vMat == 14 && uAlpha > 1.5) { met = .5; rgh = .35; }          // metal colorido (solda, ouro)
    emi += pow(uTint.rgb, vec3(2.2)) * uGlow;
    bool clear = vMat >= 15 && vMat <= 17;
    if (vMat == 15) { alb = lin(190., 230., 240.); rgh = .15; alpha = .10; }
    if (clear && vMat != 15) {                               // liquidos em pixels que andam, como a agua do jogo
        vec3 w = floor(vPos + .013); float k = floor(noise(vec3(w.x * .55, w.y * .5 - floor(uTime * 4.0) * .22, w.z * .55 + floor(uTime * 4.0) * .1)) * 4.0) / 4.0;
        if (vMat == 16) { alb = lin(96., 206., 60.) * (.75 + .5 * k); emi = vec3(.06, .34, .03) * (.12 + .5 * k); alpha = .62; }
        else { alb = lin(66., 186., 236.) * (.75 + .5 * k); emi = vec3(.03, .26, .42) * (.15 + .5 * k); alpha = .66; }
        rgh = .3; }

    vec3 L = normalize(uKeyPos - vPos); float nl;
    float cone = smoothstep(.80, .955, dot(-L, uKeyDir));
    float sh = cone > 0.0 && !clear ? shadow(vPos, N) : 1.0;
    vec3 f = brdf(N, V, L, alb, met, rgh, nl), c = f * nl * uKeyCol * cone * sh;
    vec3 R1 = normalize(vec3(.72, .42, .55)); f = brdf(N, V, R1, alb, met, rgh, nl); c += f * nl * vec3(.22, .55, 1.0) * .8;                          // contraluz fria
    vec3 R2 = normalize(vec3(-.8, .25, .35)); f = brdf(N, V, R2, alb, met, rgh, nl); c += f * nl * vec3(1.0, .45, .20) * .35;
    for (int i = 0; i < uLights; i++) {
        vec3 d = uLightPos[i].xyz - vPos; float r2 = dot(d, d), at = 1.0 / (1.0 + r2 * .22); at *= smoothstep(uLightPos[i].w, 0.0, sqrt(r2));
        f = brdf(N, V, d / sqrt(r2 + 1e-4), alb, met, max(rgh, .3), nl); c += f * nl * uLightCol[i] * at;
    }
    float nv = max(dot(N, V), 0.0); vec3 F0 = mix(vec3(.04), alb, met), F = F0 + (max(vec3(1.0 - rgh), F0) - F0) * pow(1.0 - nv, 5.0);
    float face = dot(N * N, vec3(.62, N.y > 0.0 ? 1.0 : .5, .80));                     // o mesmo claro e escuro por lado que o jogo usa nos blocos
    c += env(reflect(-V, N)) * F * .6 + alb * (uDay * mix(.45, 1.0, sh) + vec3(.050, .058, .078) + uSoft) * face;
    c += emi;
    if (clear) { alpha = clamp(alpha + F.x * .3, 0.0, 1.0); oCol = vec4(c * alpha, alpha); return; }
    oCol = vec4(max(c, 0.0), 1.0);
}
