#version 150

in vec2 vLocal;
uniform float uFill;
uniform float uAlpha;
out vec4 fragColor;

void main() {
    // mêmes arrêts que GradientBar
    vec3 a = vec3(168.0, 85.0, 247.0) / 255.0;
    vec3 b = vec3(56.0, 189.0, 248.0) / 255.0;
    vec3 c = vec3(251.0, 146.0, 60.0) / 255.0;
    float x = vLocal.x;
    vec3 col = x < 0.5 ? mix(a, b, x * 2.0) : mix(b, c, x * 2.0 - 1.0);
    if (x > uFill) {
        col = vec3(33.0, 38.0, 45.0) / 255.0;
    }
    fragColor = vec4(col * uAlpha, uAlpha);
}
