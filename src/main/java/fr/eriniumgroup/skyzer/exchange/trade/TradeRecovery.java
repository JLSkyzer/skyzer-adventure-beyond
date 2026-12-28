package fr.eriniumgroup.skyzer.exchange.trade;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
     * @param partnerCents échange conclu seulement : ce que l'autre a gagné (ou payé, négatif) en argent.
     */
    public record Mark<T>(boolean concluded, List<T> overflow, List<T> partner, long partnerCents) {

        public Mark(boolean concluded, List<T> overflow, List<T> partner) {
            this(concluded, overflow, partner, 0);
        }
    }

    private TradeRecovery() {}

    /**
     * @param escrow garde du disque, une entrée par participant (vide comprise).
     * @param marks  marques lues dans les fichiers des participants.
     */
    /** Argent dû au participant dont le fichier ignore l'échange ; celui qui porte une marque est réglé à sa connexion. */
    public static <T> Map<UUID, Long> money(Set<UUID> participants, Map<UUID, Mark<T>> marks) {
        Map<UUID, Long> out = new LinkedHashMap<>();
        marks.values().stream().filter(m -> m.concluded() && m.partnerCents() != 0).findFirst().ifPresent(m ->
                participants.stream().filter(id -> !marks.containsKey(id)).forEach(id -> out.put(id, m.partnerCents())));
        return out;
    }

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
