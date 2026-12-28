#version 150
in vec2 uv; out vec4 oCol; uniform sampler2D uColor; uniform float uFirst;
void main() {
    vec2 p = 1.0 / vec2(textureSize(uColor, 0)); vec3 s = vec3(0); float w = 0.0;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) { vec3 c = texture(uColor, uv + vec2(x, y) * p * 1.3).rgb; float k = (2.0 - abs(float(x))) * (2.0 - abs(float(y))); if (uFirst > .5) { k /= 1.0 + dot(c, vec3(.33)) * .25; c = min(c, vec3(24.0)); } s += c * k; w += k; }
    oCol = vec4(s / w, 1.0);
}
