#version 150
in vec2 uv; out vec4 oCol; uniform sampler2D uColor, uAir, uDepth, uBloom; uniform float uFar;
float z(vec2 p) { float d = texture(uDepth, p).r; return .05 * uFar / (uFar - d * (uFar - .05)); }
void main() {
    vec2 px = 1.0 / vec2(textureSize(uAir, 0)); float z0 = z(uv), w = 0.0, a = 0.0;
    for (int y = -2; y <= 2; y++) for (int x = -2; x <= 2; x++) { vec2 p = uv + vec2(x, y) * px; float k = 1.0 / (.02 + abs(z(p) - z0) / z0 * 8.0); a += texture(uAir, p).r * k; w += k; }
    a /= w; vec3 c = texture(uColor, uv).rgb; float l = dot(c, vec3(.3, .6, .1));
    c *= mix(vec3(.30, .32, .46), vec3(1), mix(a, 1.0, smoothstep(.75, 1.0, l) * .6));                       // sombra fria
    c += texture(uBloom, uv).rgb * .16; c = mix(c, c * c * (3.0 - 2.0 * c), .16);
    oCol = vec4(c, 1.0);
}
