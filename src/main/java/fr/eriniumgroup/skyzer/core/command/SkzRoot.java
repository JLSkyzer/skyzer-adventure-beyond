package fr.eriniumgroup.skyzer.core.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

/**
 * Racine {@code /skz} partagée. Chaque plan enregistre {@code SkzRoot.literal().then(...)} dans son propre
 * {@code RegisterCommandsEvent} (Brigadier fusionne les nœuds de même nom) ; chaque sous-commande porte son
 * {@code requires(Perms.command("skz.<sous>", ...))}.
 */
public final class SkzRoot {

    private SkzRoot() {}

    public static LiteralArgumentBuilder<CommandSourceStack> literal() {
        return Commands.literal("skz");
    }
}
