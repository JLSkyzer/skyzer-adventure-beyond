package fr.eriniumgroup.skyzer.exchange.trade;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Ce qu'une reprise après arrêt brutal doit mettre au courrier (logique pure). La garde sur le disque date de la dernière
 * sauvegarde du monde ; le fichier d'un joueur, écrit à sa déconnexion, peut être plus récent et porter une marque.
 */
public final class TradeRecovery {

    /**
     * Marque d'une séance dans le fichier d'un participant.
     *
     * @param concluded vrai : échange conclu, le fichier porte sa part reçue ; faux : ses propres objets lui sont rendus.
     * @param overflow  ce qui n'est pas entré dans son inventaire (parti au courrier, perdu avec le monde).
     * @param partner   échange conclu seulement : ce que l'autre participant devait recevoir.
     */
    public record Mark<T>(boolean concluded, List<T> overflow, List<T> partner) {}

    private TradeRecovery() {}

    /**
     * @param escrow garde du disque, une entrée par participant (vide comprise).
     * @param marks  marques lues dans les fichiers des participants.
     */
    public static <T> Map<UUID, List<T>> plan(Map<UUID, List<T>> escrow, Map<UUID, Mark<T>> marks) {
        Mark<T> concluded = marks.values().stream().filter(Mark::concluded).findFirst().orElse(null);
        Map<UUID, List<T>> out = new LinkedHashMap<>();
        escrow.forEach((owner, items) -> {
            Mark<T> mine = marks.get(owner);
            List<T> due = mine != null ? mine.overflow() : concluded != null ? concluded.partner() : items;
            if (!due.isEmpty()) {
                out.put(owner, due);
            }
        });
        return out;
    }
}
