#version 150

in vec2 vLocal;
uniform float uFill;
uniform float uAlpha;
out vec4 fragColor;

void main() {
    // mêmes arrêts que GradientBar
    vec3 a = vec3(255.0, 122.0, 69.0) / 255.0;
    vec3 b = vec3(158.0, 176.0, 133.0) / 255.0;
    vec3 c = vec3(62.0, 230.0, 196.0) / 255.0;
    float x = vLocal.x;
    vec3 col = x < 0.5 ? mix(a, b, x * 2.0) : mix(b, c, x * 2.0 - 1.0);
    if (x > uFill) {
        col = vec3(26.0, 34.0, 51.0) / 255.0;
    }
    fragColor = vec4(col * uAlpha, uAlpha);
}
