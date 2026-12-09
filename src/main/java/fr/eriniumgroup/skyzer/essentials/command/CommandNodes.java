package fr.eriniumgroup.skyzer.essentials.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.commands.CommandSourceStack;

import java.lang.reflect.Field;
import java.util.Map;

/** Retrait d'une commande racine (vanilla homonyme) : réflexion sur les champs privés de Brigadier. */
public final class CommandNodes {

    private CommandNodes() {}

    @SuppressWarnings("unchecked")
    public static boolean removeRoot(CommandDispatcher<CommandSourceStack> d, String name) {
        CommandNode<CommandSourceStack> root = d.getRoot();
        if (root.getChild(name) == null) {
            return false;
        }
        try {
            for (String field : new String[]{"children", "literals", "arguments"}) {
                Field f = CommandNode.class.getDeclaredField(field);
                f.setAccessible(true);
                Map<String, ?> m = (Map<String, ?>) f.get(root);
                m.remove(name);
            }
            return true;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("impossible de retirer la commande " + name, e);
        }
    }
}
