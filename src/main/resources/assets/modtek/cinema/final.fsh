#version 150
in vec2 uv; out vec4 oCol; uniform sampler2D uColor, uBloom, uStreak; uniform float uTime, uFade, uBars, uPunch, uAspect;
vec3 aces(vec3 x) { return clamp(x * (2.51 * x + .03) / (x * (2.43 * x + .59) + .14), 0.0, 1.0); }
void main() {
    vec2 d = uv - .5; float r2 = dot(d, d); vec2 ca = d * r2 * (.006 + .02 * uPunch);
    vec3 c = vec3(texture(uColor, uv + ca).r, texture(uColor, uv).g, texture(uColor, uv - ca).b);
    vec3 b = texture(uBloom, uv).rgb; c = mix(c, b, .085) + b * .035;
    vec3 st = vec3(0); float sw = 0.0; for (int i = -20; i <= 20; i++) { float k = exp(-float(i * i) * .010); st += max(texture(uStreak, uv + vec2(float(i) * .011, 0)).rgb - .9, 0.0) * k; sw += k; } c += st / sw * vec3(.22, .48, 1.0) * .20;      // risco horizontal de lente de cinema
    c *= 1.0 - smoothstep(.12, .62, r2 * vec2(1.0).x * 1.25) * .42;
    c = aces(c); float l = dot(c, vec3(.299, .587, .114));
    c = mix(c, c * vec3(.86, 1.0, 1.10), (1.0 - smoothstep(0.0, .38, l)) * .4); c = mix(c, c * vec3(1.06, 1.0, .90), smoothstep(.35, 1.0, l) * .4);      // sombra fria, luz quente
    c = mix(vec3(l), c, 1.10); c = pow(c, vec3(1.0 / 2.2)); c = mix(c, c * c * (3.0 - 2.0 * c), .12);
    float g = fract(sin(dot(gl_FragCoord.xy + fract(uTime) * 97.0, vec2(12.9898, 78.233))) * 43758.5453) - .5; c += g * .008 * (1.0 - l * .6);
    c *= uFade; float bar = uBars * .5; if (uv.y < bar || uv.y > 1.0 - bar) c = vec3(0);
    oCol = vec4(c, 1.0);
}
