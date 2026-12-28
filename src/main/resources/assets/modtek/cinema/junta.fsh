#version 150
in vec2 uv; out vec4 oCol; uniform sampler2D uColor, uAir, uDepth, uWorld, uWorldZ; uniform float uWorldFar, uDim, uFocus;
float z(vec2 p) { float d = texture(uDepth, p).r; return 220.0 / (220.0 - d * 219.0); }
// desfaz a curva de cor do fim, para o mundo sair na tela com a cor que o jogo desenhou
vec3 back(vec3 c) { vec3 y = min(pow(c, vec3(2.2)), vec3(.93)), a = 2.51 - 2.43 * y, b = .03 - .59 * y; return (-b + sqrt(b * b + 4.0 * a * .14 * y)) / (2.0 * a); }
void main() {
    vec2 px = 1.0 / vec2(textureSize(uAir, 0)); float z0 = z(uv), w = 0.0; vec4 a = vec4(0);
    for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) { vec2 p = uv + vec2(x, y) * px; float k = 1.0 / (.06 + abs(z(p) - z0)) ; a += texture(uAir, p) * k; w += k; }
    a /= w; vec4 c = texture(uColor, uv); float l = dot(c.rgb, vec3(.3, .6, .1));
    float d = texture(uWorldZ, uv).r, n = .05, zw = 16.0 * n * uWorldFar / (uWorldFar - d * (uWorldFar - n));                      // distancia do mundo, em pixels
    vec3 world = back(texture(uWorld, uv).rgb) * uDim;
    if (zw < z0 - 12.0 && zw > 3.0 && c.a > 0.0) { c = vec4(0); a.a = 1.0; }                                                        // bloco do mundo na frente da bancada
    float zz = mix(min(zw, uFocus + 16.0), z0, step(.5, c.a));
    oCol = vec4(c.rgb * mix(a.a, 1.0, smoothstep(.8, 2.5, l)) + world * (1.0 - c.a) + a.rgb, zz);
}
