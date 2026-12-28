#version 150
in vec4 vUV; in vec4 vCol; out vec4 oCol;
// x, y = -1..1; z = 0 halo, 1 raio, 2 traco de tela, 3 fumaca
void main() {
    float r = vUV.z < .5 || vUV.z > 2.5 ? length(vUV.xy) : abs(vUV.x), k;
    if (vUV.z < .5) k = pow(max(0.0, 1.0 - r), 2.4) * .55 + exp(-r * r * 40.0) * .7;
    else if (vUV.z < 1.5) k = exp(-r * r * 22.0) * 3.0 + exp(-r * r * 4.0) * .35 * (1.0 - r);
    else if (vUV.z < 2.5) k = smoothstep(1.0, .55, r);
    else k = pow(max(0.0, 1.0 - r), 1.5) * .30;
    vec3 c = pow(vCol.rgb, vec3(2.2)); if (vUV.z > .5 && vUV.z < 1.5) c = mix(c, vec3(1), exp(-r * r * 60.0) * .75);
    oCol = vec4(c * vCol.a * k * vUV.w, 0.0);
}
