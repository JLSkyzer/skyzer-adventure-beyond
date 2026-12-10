#version 150

in vec2 aPos;
uniform vec2 uScreen;
uniform vec4 uRect;   // x, y, largeur, hauteur en pixels, origine en haut à gauche
uniform vec2 uPivot;  // pixels
uniform float uAngle; // radians, sens horaire à l'écran
uniform vec4 uUv;     // u0, v0, u1, v1
out vec2 vUv;
out vec2 vLocal;

void main() {
    vec2 p = uRect.xy + aPos * uRect.zw;
    vec2 d = p - uPivot;
    float c = cos(uAngle);
    float s = sin(uAngle);
    p = uPivot + vec2(c * d.x - s * d.y, s * d.x + c * d.y);
    vUv = mix(uUv.xy, uUv.zw, aPos);
    vLocal = aPos;
    gl_Position = vec4(p.x / uScreen.x * 2.0 - 1.0, 1.0 - p.y / uScreen.y * 2.0, 0.0, 1.0);
}
