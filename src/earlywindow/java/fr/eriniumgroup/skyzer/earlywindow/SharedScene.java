package fr.eriniumgroup.skyzer.earlywindow;

/**
 * La scène de la fenêtre anticipée, reprise par le mod : même contexte OpenGL, même horloge. À n'utiliser que sur
 * le fil du jeu.
 */
public interface SharedScene {

    /**
     * Dessine dans le tampon lié, à la taille donnée ; l'état OpenGL est rendu tel quel.
     *
     * @param resourcesProgress avancement du rechargement des ressources, négatif si inconnu
     * @param uiAlpha           opacité de la barre et des textes (0 : calques et logo seuls)
     */
    void render(int width, int height, float resourcesProgress, float uiAlpha);

    /** Millisecondes depuis le début de la scène. */
    long elapsedMillis();

    boolean animations();

    /** Libère textures et programmes (fil du jeu) ; sans effet la deuxième fois. */
    void close();
}
