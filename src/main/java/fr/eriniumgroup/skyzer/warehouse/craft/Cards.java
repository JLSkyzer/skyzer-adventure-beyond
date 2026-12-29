package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Cartes de vrais objets : enregistrement, et lecture de la grille avec les recettes du serveur. */
public final class Cards {

    /** Quantité la plus grande d'une ligne de carte. */
    public static final long MAX_COUNT = 4096;

    private Cards() {}

    public static CompoundTag save(Card<ItemKey> c) {
        CompoundTag t = new CompoundTag();
        t.putString("Machine", c.machine());
        t.put("In", parts(c.inputs()));
        t.put("Out", parts(c.outputs()));
        if (c.random()) {
            t.putDouble("Odds", c.odds());
        }
        return t;
    }

    private static ListTag parts(List<Card.Part<ItemKey>> parts) {
        ListTag l = new ListTag();
        parts.forEach(p -> l.add(p == null ? new CompoundTag() : p.key().save(p.count())));
        return l;
    }

    /** {@code null} si la carte est vide, abîmée, ou si un de ses objets n'existe plus. */
    @Nullable
    public static Card<ItemKey> load(CompoundTag t) {
        List<Card.Part<ItemKey>> in = parts(t.getList("In", Tag.TAG_COMPOUND)), out = parts(t.getList("Out", Tag.TAG_COMPOUND));
        if (in == null || out == null || out.contains(null)) {
            return null;
        }
        Card<ItemKey> c = new Card<>(t.getString("Machine"), in, out, t.contains("Odds") ? t.getDouble("Odds") : 1);
        return c.valid(MAX_COUNT) ? c : null;
    }

    @Nullable
    private static List<Card.Part<ItemKey>> parts(ListTag l) {
        List<Card.Part<ItemKey>> out = new ArrayList<>();
        for (int i = 0; i < Math.min(l.size(), Card.GRID); i++) {
            CompoundTag t = l.getCompound(i);
            ItemKey k = t.isEmpty() ? null : ItemKey.load(t);
            if (!t.isEmpty() && k == null) {
                return null;
            }
            out.add(k == null ? null : new Card.Part<>(k, t.getLong("Count")));
        }
        return out;
    }

    /** Ce qu'un tour de grille donne : le résultat, puis ce qui reste dans les cases (seau vide). */
    public record Made(ItemStack result, List<ItemStack> left) {}

    /** Ce que ces neuf cases fabriquent maintenant sur ce serveur ; {@code null} sans recette. Les piles ne sont pas touchées. */
    @Nullable
    public static Made craft(Level level, List<ItemStack> grid) {
        Grid g = new Grid(grid);
        CraftingRecipe r = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, g, level).orElse(null);
        ItemStack out = r == null ? ItemStack.EMPTY : r.assemble(g, level.registryAccess());
        if (out.isEmpty() || !out.isItemEnabled(level.enabledFeatures())) {
            return null;
        }
        return new Made(out, r.getRemainingItems(g).stream().filter(s -> !s.isEmpty()).map(ItemStack::copy).toList());
    }

    /** Ce que chaque case rend ; toujours neuf cases, vides si la recette ne sait pas le dire. */
    public static List<ItemStack> left(CraftingRecipe r, List<ItemStack> grid) {
        try {
            List<ItemStack> l = r.getRemainingItems(new Grid(grid));
            return l.size() == Card.GRID ? l : Collections.nCopies(Card.GRID, ItemStack.EMPTY);
        } catch (RuntimeException | LinkageError e) {
            return Collections.nCopies(Card.GRID, ItemStack.EMPTY);
        }
    }

    /** La carte de cette grille, écrite par le serveur : jamais le résultat annoncé par une page. */
    @Nullable
    public static Card<ItemKey> table(Level level, List<ItemKey> cells) {
        List<ItemStack> grid = cells.stream().map(k -> k == null ? ItemStack.EMPTY : k.stack(1)).toList();
        Made m = cells.size() != Card.GRID ? null : craft(level, grid);
        if (m == null) {
            return null;
        }
        List<Card.Part<ItemKey>> out = new ArrayList<>(List.of(new Card.Part<>(ItemKey.of(m.result()), m.result().getCount())));
        m.left().stream().limit(Card.GRID - 1).forEach(s -> out.add(new Card.Part<>(ItemKey.of(s), s.getCount())));
        List<Card.Part<ItemKey>> in = new ArrayList<>(Collections.nCopies(Card.GRID, null));
        for (int i = 0; i < Card.GRID; i++) {
            if (cells.get(i) != null) {
                in.set(i, new Card.Part<>(cells.get(i), 1));
            }
        }
        return new Card<>("", in, out);
    }

    private static final class Grid extends TransientCraftingContainer {
        Grid(List<ItemStack> cells) {
            super(new AbstractContainerMenu(null, -1) {
                @Override
                public ItemStack quickMoveStack(Player p, int i) {
                    return ItemStack.EMPTY;
                }

                @Override
                public boolean stillValid(Player p) {
                    return false;
                }
            }, 3, 3, copy(cells));
        }

        private static NonNullList<ItemStack> copy(List<ItemStack> cells) {
            NonNullList<ItemStack> l = NonNullList.withSize(9, ItemStack.EMPTY);
            for (int i = 0; i < Math.min(9, cells.size()); i++) {
                l.set(i, cells.get(i).copy());
            }
            return l;
        }
    }
}
