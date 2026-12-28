package fr.eriniumgroup.skyzer.actionlog;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Types d'actions journalisées (§6.3). Le code est écrit sur disque : ne jamais le réattribuer. */
public enum ActionType {
    BLOCK_PLACE(0, "place"),
    BLOCK_BREAK(1, "break"),
    CONTAINER_OPEN(2, "open"),
    ITEM_TAKE(3, "take"),
    ITEM_PUT(4, "put"),
    EXPLOSION(5, "explosion"),
    PLAYER_DEATH(6, "death"),
    STAFF_COMMAND(7, "command"),
    ITEM_DROP(8, "drop"),
    ITEM_PICKUP(9, "pickup"),
    LOGIN(10, "login"),
    LOGOUT(11, "logout");

    private final byte code;
    private final String alias;

    ActionType(int code, String alias) {
        this.code = (byte) code;
        this.alias = alias;
    }

    public byte code() {
        return code;
    }

    public String alias() {
        return alias;
    }

    public static Optional<ActionType> byCode(byte code) {
        for (ActionType t : values()) {
            if (t.code == code) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    /**
     * Liste séparée par des virgules d'alias ou de groupes ({@code block}, {@code container}, {@code item}). Un seul élément inconnu
     * rend l'ensemble vide : on ne cherche jamais autre chose que ce qui a été demandé.
     */
    public static Set<ActionType> parseAliases(String list) {
        EnumSet<ActionType> out = EnumSet.noneOf(ActionType.class);
        for (String token : list.toLowerCase(Locale.ROOT).split(",", -1)) {
            switch (token) {
                case "block" -> out.addAll(EnumSet.of(BLOCK_PLACE, BLOCK_BREAK));
                case "container" -> out.addAll(EnumSet.of(CONTAINER_OPEN, ITEM_TAKE, ITEM_PUT));
                case "item" -> out.addAll(EnumSet.of(ITEM_TAKE, ITEM_PUT, ITEM_DROP, ITEM_PICKUP));
                default -> {
                    ActionType found = null;
                    for (ActionType t : values()) {
                        if (t.alias.equals(token)) {
                            found = t;
                        }
                    }
                    if (found == null) {
                        return EnumSet.noneOf(ActionType.class);
                    }
                    out.add(found);
                }
            }
        }
        return out;
    }
}
