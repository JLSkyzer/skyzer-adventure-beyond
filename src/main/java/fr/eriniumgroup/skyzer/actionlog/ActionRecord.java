package fr.eriniumgroup.skyzer.actionlog;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Une action journalisée. {@code actor} : pseudo, {@code [faux joueur]}, ou {@code #<type d'entité>},
 * {@code #console}, {@code #unknown}. {@code target} : id de bloc ou d'objet, tueur ou commande. {@code extra} : cause
 * d'explosion, type de dégât, {@code nbt}, {@code fake}.
 */
public record ActionRecord(long time, ActionType type, int x, int y, int z, @Nullable UUID actorId, String actor,
                           String target, int count, String extra) {
}
