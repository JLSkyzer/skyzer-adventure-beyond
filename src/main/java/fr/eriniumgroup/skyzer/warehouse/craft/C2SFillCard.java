package fr.eriniumgroup.skyzer.warehouse.craft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * « + » de JEI : les cases d'une recette, dessinées dans la carte. Ce ne sont que des images : rien n'est créé ni déplacé.
 *
 * @param machines blocs qui savent faire la recette, au choix du serveur, et son type après {@link #TYPE} ; un texte vide pour la grille
 * @param in       variantes possibles de chaque case
 */
public record C2SFillCard(int menu, List<String> machines, List<List<ItemStack>> in, List<ItemStack> out) {

    public static final int MAX_VARIANTS = 48, MAX_MACHINES = 32, MAX_TAG = 2000;
    public static final String TYPE = "type:";

    public static void encode(C2SFillCard m, FriendlyByteBuf buf) {
        buf.writeVarInt(m.menu);
        buf.writeVarInt(Math.min(MAX_MACHINES, m.machines.size()));
        m.machines.stream().limit(MAX_MACHINES).forEach(s -> buf.writeUtf(s, 128));
        buf.writeVarInt(Math.min(Card.GRID, m.in.size()));
        m.in.stream().limit(Card.GRID).forEach(l -> write(buf, l, MAX_VARIANTS));
        write(buf, m.out, Card.GRID);
    }

    private static void write(FriendlyByteBuf buf, List<ItemStack> l, int max) {
        buf.writeVarInt(Math.min(max, l.size()));
        l.stream().limit(max).forEach(buf::writeItem);
    }

    public static C2SFillCard decode(FriendlyByteBuf buf) {
        int menu = buf.readVarInt();
        List<String> machines = java.util.stream.IntStream.range(0, bounded(buf, MAX_MACHINES)).mapToObj(i -> buf.readUtf(128)).toList();
        List<List<ItemStack>> in = java.util.stream.IntStream.range(0, bounded(buf, Card.GRID)).mapToObj(i -> read(buf, MAX_VARIANTS)).toList();
        return new C2SFillCard(menu, machines, in, read(buf, Card.GRID));
    }

    private static List<ItemStack> read(FriendlyByteBuf buf, int max) {
        return java.util.stream.IntStream.range(0, bounded(buf, max)).mapToObj(i -> buf.readItem()).toList();
    }

    private static int bounded(FriendlyByteBuf buf, int max) {
        int n = buf.readVarInt();
        if (n < 0 || n > max) {
            throw new IllegalArgumentException("recipe card row count " + n);
        }
        return n;
    }
}
