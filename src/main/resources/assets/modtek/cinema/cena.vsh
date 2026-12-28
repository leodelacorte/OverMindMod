#version 150
in vec3 aPos; in vec3 aNor; in vec4 aExt;
uniform mat4 uVP, uModel;
out vec3 vPos, vNor, vObj; out vec2 vUV; out float vEdge; flat out int vMat;
void main() {
    vec4 w = uModel * vec4(aPos, 1.0);
    vPos = w.xyz; vObj = aPos;
    vNor = transpose(inverse(mat3(uModel))) * aNor;
    vMat = int(aExt.x + .5); vEdge = aExt.y / 255.0; vUV = aExt.zw / 3.0;
    gl_Position = uVP * w;
}
