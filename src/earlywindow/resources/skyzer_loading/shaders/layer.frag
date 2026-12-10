#version 150

in vec2 vUv;
uniform sampler2D uTex;
uniform vec4 uColor; // prémultipliée
uniform int uMode;   // 0 : calque (texture prémultipliée), 1 : texte (couverture dans le rouge)
out vec4 fragColor;

void main() {
    fragColor = uMode == 1 ? uColor * texture(uTex, vUv).r : uColor * texture(uTex, vUv);
}
