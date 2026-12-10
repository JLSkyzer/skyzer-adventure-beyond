package fr.eriniumgroup.skyzer.contracts.gen;

import javax.annotation.Nullable;
import java.util.Set;

/** Une table de loot : objets, tags et tables référencées ; {@code owner} = bloc ou entité qui la porte. */
public record LootSource(String table, LootKind kind, @Nullable String owner, Set<String> items, Set<String> tags,
                         Set<String> tables) {}
