#version 150
in vec3 aPos; in vec4 aUV; in vec4 aCol;
uniform mat4 uVP;
out vec4 vUV; out vec4 vCol;
void main() { vUV = aUV; vCol = aCol; gl_Position = uVP * vec4(aPos, 1.0); }
