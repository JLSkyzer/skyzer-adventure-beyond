package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ce qui se compacte, lu dans les recettes du serveur : 4 ou 9 fois le même objet donnent un seul objet, et cet objet les
 * redonne tous. Du grès ne redonne pas son sable : il ne se compacte pas.
 */
public final class Compacting {

    /** Formes d'une matière au plus : la façade en montre trois. */
    private static final int FORMS = 3;

    private record Step(Item to, int n) {}

    private static Map<Item, Step> bigger, smaller;

    private Compacting() {}

    /** Recettes rechargées : tout est à relire. */
    public static void forget() {
        bigger = smaller = null;
    }

    /** Formes d'un objet, de la plus petite (1) à la plus grande ; vide s'il ne se compacte pas. */
    public static List<CompactStorage.Form<ItemKey>> chain(ServerLevel level, ItemKey key) {
        ItemStack one = key.stack(1);
        if (one.hasTag()) {
            return List.of();
        }
        if (bigger == null) {
            read(level);
        }
        Item at = one.getItem();
        for (int i = 1; i < FORMS && smaller.containsKey(at); i++) {
            at = smaller.get(at).to();
        }
        List<CompactStorage.Form<ItemKey>> out = new ArrayList<>();
        long units = 1;
        while (at != null && out.size() < FORMS) {
            out.add(new CompactStorage.Form<>(ItemKey.of(new ItemStack(at)), units));
            Step up = bigger.get(at);
            units *= up == null ? 1 : up.n();
            at = up == null ? null : up.to();
        }
        return out.size() < 2 || out.stream().noneMatch(f -> f.key().equals(key)) ? List.of() : out;
    }

    private static void read(ServerLevel level) {
        Map<Item, List<Step>> packs = new HashMap<>(), unpacks = new HashMap<>();
        RegistryAccess access = level.registryAccess();
        for (CraftingRecipe r : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            List<Ingredient> in = r.isSpecial() ? List.of() : r.getIngredients().stream().filter(i -> !i.isEmpty()).toList();
            ItemStack out = in.isEmpty() ? ItemStack.EMPTY : r.getResultItem(access);
            if (out.isEmpty() || out.hasTag()) {
                continue;
            }
            if (in.size() == 1 && square(out.getCount())) {
                for (ItemStack s : in.get(0).getItems()) {
                    unpacks.computeIfAbsent(s.getItem(), k -> new ArrayList<>()).add(new Step(out.getItem(), out.getCount()));
                }
            } else if (square(in.size()) && out.getCount() == 1) {
                for (ItemStack s : in.get(0).getItems()) {
                    if (in.stream().allMatch(i -> i.test(s))) {
                        packs.computeIfAbsent(s.getItem(), k -> new ArrayList<>()).add(new Step(out.getItem(), in.size()));
                    }
                }
            }
        }
        Map<Item, Step> up = new HashMap<>(), down = new HashMap<>();
        packs.forEach((small, steps) -> steps.stream()
                .filter(s -> s.to() != small && unpacks.getOrDefault(s.to(), List.of()).contains(new Step(small, s.n())))
                .min(order(small)).ifPresent(s -> up.put(small, s)));
        // une forme n'a qu'une plus petite : celle dont elle est la plus grande
        up.forEach((small, s) -> down.merge(s.to(), new Step(small, s.n()), (a, b) -> Arrays.asList(a, b).stream().min(order(s.to())).orElse(a)));
        up.entrySet().removeIf(e -> down.get(e.getValue().to()).to() != e.getKey());
        smaller = down;
        bigger = up;
    }

    private static boolean square(int n) {
        return n == 4 || n == 9;
    }

    /** Plusieurs mods font le même lingot : celui du même mod d'abord, puis celui de Minecraft, puis toujours le même. */
    private static Comparator<Step> order(Item of) {
        String mod = id(of).split(":")[0];
        return Comparator.comparing((Step s) -> !id(s.to()).startsWith(mod + ":")).thenComparing(s -> !id(s.to()).startsWith("minecraft:"))
                .thenComparing(s -> -s.n()).thenComparing(s -> id(s.to()));
    }

    private static String id(Item i) {
        return String.valueOf(ForgeRegistries.ITEMS.getKey(i));
    }
}
