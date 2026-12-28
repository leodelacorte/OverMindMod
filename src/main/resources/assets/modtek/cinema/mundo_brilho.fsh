#version 150
in vec2 uv; out vec4 oCol; uniform sampler2D uColor, uDepth;                                                // so luz colorida e forte brilha; ceu, neve e quartzo nao
void main() {
    vec3 c = texture(uColor, uv).rgb; float a = max(c.r, max(c.g, c.b)), b = min(c.r, min(c.g, c.b));
    oCol = vec4(texture(uDepth, uv).r > .99999 ? vec3(0) : c * c * smoothstep(.80, .97, a) * smoothstep(.22, .50, a - b), 1.0);
}
