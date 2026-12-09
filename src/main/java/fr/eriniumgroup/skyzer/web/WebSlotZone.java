package fr.eriniumgroup.skyzer.web;

/**
 * Zone de cases réelles d'un écran hybride : {@code x, y} = coin haut gauche du cadre de la première case
 * ({@code slot.x - 1}, {@code slot.y - 1}), cases de 18 x 18.
 */
public record WebSlotZone(String id, int x, int y, int columns, int rows) {

    public WebSlotZone {
        if (columns <= 0 || rows <= 0) {
            throw new IllegalArgumentException("zone vide : " + id);
        }
    }

    public int width() {
        return columns * 18;
    }

    public int height() {
        return rows * 18;
    }

    /** Vrai si la case dont la position de contenu est (slotX, slotY) est dans la zone. */
    public boolean contains(int slotX, int slotY) {
        int fx = slotX - 1, fy = slotY - 1;
        return fx >= x && fy >= y && fx < x + width() && fy < y + height();
    }
}
