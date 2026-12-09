package fr.eriniumgroup.skyzer.client.web;

/**
 * Traduction des codes de touche GLFW (ceux de Minecraft) en codes de touche Windows (ceux que Chromium attend).
 * MCEF 2.1.6 passe le code GLFW tel quel, ce qui décale les flèches, Retour arrière, Suppr, etc. (note BDC).
 * Constantes en dur : aucune dépendance à GLFW, testable sans jeu.
 */
public final class KeyCodes {

    private KeyCodes() {}

    /** Code Windows de la touche, 0 si inconnue (le caractère passe alors seulement par {@code charTyped}). */
    public static int toWindows(int glfw) {
        if (glfw == 32 || (glfw >= 48 && glfw <= 57) || (glfw >= 65 && glfw <= 90)) {
            return glfw;
        }
        if (glfw >= 290 && glfw <= 301) {
            return 112 + (glfw - 290);
        }
        if (glfw >= 320 && glfw <= 329) {
            return 96 + (glfw - 320);
        }
        return switch (glfw) {
            case 256 -> 27;
            case 257, 335 -> 13;
            case 258 -> 9;
            case 259 -> 8;
            case 260 -> 45;
            case 261 -> 46;
            case 262 -> 39;
            case 263 -> 37;
            case 264 -> 40;
            case 265 -> 38;
            case 266 -> 33;
            case 267 -> 34;
            case 268 -> 36;
            case 269 -> 35;
            case 330 -> 110;
            case 331 -> 111;
            case 332 -> 106;
            case 333 -> 109;
            case 334 -> 107;
            case 340, 344 -> 16;
            case 341, 345 -> 17;
            case 342, 346 -> 18;
            case 39 -> 222;
            case 44 -> 188;
            case 45 -> 189;
            case 46 -> 190;
            case 47 -> 191;
            case 59 -> 186;
            case 61 -> 187;
            case 91 -> 219;
            case 92 -> 220;
            case 93 -> 221;
            case 96 -> 192;
            default -> 0;
        };
    }
}
