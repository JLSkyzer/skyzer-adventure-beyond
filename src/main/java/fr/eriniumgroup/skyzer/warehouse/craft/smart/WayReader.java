package fr.eriniumgroup.skyzer.warehouse.craft.smart;

import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import fr.eriniumgroup.skyzer.warehouse.craft.Cards;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.crafting.IShapedRecipe;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Traduit les recettes du serveur en façons de fabriquer (S8.4). Une recette illisible est ignorée, un résultat
 * au hasard garde ses chances. Sans effet de bord : se fait hors du fil du serveur, sur la liste des recettes prise dans le fil.
 */
public final class WayReader {

    /** Variantes gardées pour un ingrédient : au-delà, un objet du tag en vaut un autre. */
    private static final int MAX_ANY = 64;

    /** @param read recettes lues, par type : pour le journal et les essais */
    public record Book(Map<ItemKey, List<Way<ItemKey>>> byResult, Map<String, Integer> read) {
        public List<Way<ItemKey>> of(ItemKey k) {
            return byResult.getOrDefault(k, List.of());
        }
    }

    /** @param with ce qui s'ajoute à l'identifiant de la machine : un brûleur */
    private record Raw(List<Way.Need<ItemKey>> in, List<Card.Part<ItemKey>> out, List<Way.Luck<ItemKey>> lucky, String with) {
        Raw(List<Way.Need<ItemKey>> in, List<Card.Part<ItemKey>> out) {
            this(in, out, List.of(), "");
        }
    }

    private final RegistryAccess access;
    private final Map<String, AccessibleObject> members = new HashMap<>();

    private WayReader(RegistryAccess access) {
        this.access = access;
    }

    public static Book read(Collection<Recipe<?>> recipes, List<Machines.Entry> machines, RegistryAccess access) {
        return new WayReader(access).read(recipes, machines);
    }

    private Book read(Collection<Recipe<?>> recipes, List<Machines.Entry> machines) {
        Map<RecipeType<?>, List<Machines.Entry>> byType = new HashMap<>();
        machines.forEach(e -> {
            RecipeType<?> t = ForgeRegistries.RECIPE_TYPES.getValue(net.minecraft.resources.ResourceLocation.tryParse(e.type()));
            if (t != null) {
                byType.computeIfAbsent(t, x -> new ArrayList<>()).add(e);
            }
        });
        Map<ItemKey, List<Way<ItemKey>>> ways = new HashMap<>();
        Map<String, Integer> read = new TreeMap<>();
        int broken = 0;
        for (Recipe<?> r : recipes) {
            try {
                if (r.getType() == RecipeType.CRAFTING && r instanceof CraftingRecipe c) {
                    add(ways, read, "minecraft:crafting", grid(c));
                }
                for (Machines.Entry e : byType.getOrDefault(r.getType(), List.of())) {
                    Raw raw = machine(r, e);
                    for (String m : raw == null ? List.<String>of() : e.machines()) {
                        add(ways, m.equals(e.machines().get(0)) ? read : null, e.type(), new Way<>(m + raw.with(), raw.in(), raw.out(), raw.lucky()));
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                if (broken++ == 0) {
                    SkyzerBeyond.LOGGER.warn("[skyzer_beyond] Warehouse: unreadable recipe {}", r.getId(), ex);
                }
            }
        }
        if (broken > 1) {
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] Warehouse: {} unreadable recipes skipped", broken);
        }
        return new Book(ways, read);
    }

    private static void add(Map<ItemKey, List<Way<ItemKey>>> ways, Map<String, Integer> read, String type, Way<ItemKey> w) {
        if (w == null || w.outputs().isEmpty() && w.lucky().isEmpty() || w.needs().isEmpty() || w.needs().size() > Card.GRID || w.needs().stream().anyMatch(n -> n.any().isEmpty())) {
            return;
        }
        java.util.stream.Stream.concat(w.outputs().stream().map(Card.Part::key), w.lucky().stream().map(Way.Luck::key)).distinct().forEach(k -> ways.computeIfAbsent(k, x -> new ArrayList<>()).add(w));
        if (read != null) {
            read.merge(type, 1, Integer::sum);
        }
    }

    // --- établi ---

    private Way<ItemKey> grid(CraftingRecipe r) {
        ItemStack out = r.getResultItem(access);
        List<Ingredient> in = r.getIngredients();
        int width = r instanceof IShapedRecipe<?> s ? s.getRecipeWidth() : 3;
        if (r.isSpecial() || out.isEmpty() || in.isEmpty() || in.size() > Card.GRID || width > 3 || r instanceof IShapedRecipe<?> s && s.getRecipeHeight() > 3) {
            return null;
        }
        List<Way.Need<ItemKey>> cells = new ArrayList<>(Collections.nCopies(Card.GRID, null));
        List<ItemStack> first = new ArrayList<>(Collections.nCopies(Card.GRID, ItemStack.EMPTY));
        for (int i = 0; i < in.size(); i++) {
            if (!in.get(i).isEmpty()) {
                int at = i / width * 3 + i % width;
                cells.set(at, need(Arrays.asList(in.get(i).getItems()), 1));
                first.set(at, in.get(i).getItems().length == 0 ? ItemStack.EMPTY : in.get(i).getItems()[0].copyWithCount(1));
            }
        }
        List<ItemStack> left = Cards.left(r, first);
        for (int i = 0; i < Card.GRID; i++) {
            Way.Need<ItemKey> n = cells.get(i);
            if (n != null && !first.get(i).isEmpty() && ItemStack.isSameItemSameTags(first.get(i), left.get(i)) && (n.any().size() == 1 || n.any().stream().allMatch(WayReader::returned))) {
                cells.set(i, new Way.Need<>(n.any(), n.count(), true));
            }
        }
        return new Way<>("", cells, List.of(part(out)));
    }

    /** Un ustensile qui revient tel quel, comme la marmite. */
    private static boolean returned(ItemKey k) {
        ItemStack s = k.stack(1);
        return s.hasCraftingRemainingItem() && ItemStack.isSameItemSameTags(s, s.getCraftingRemainingItem());
    }

    // --- machines ---

    private Raw machine(Recipe<?> r, Machines.Entry e) throws ReflectiveOperationException {
        if (r instanceof ProcessingRecipe<?> p) {
            return create(p, e);
        }
        if (r instanceof SequencedAssemblyRecipe s) {
            return line(s);
        }
        List<Way.Need<ItemKey>> in = new ArrayList<>();
        if (e.inputs().isEmpty()) {
            r.getIngredients().stream().filter(i -> !i.isEmpty()).forEach(i -> in.add(need(Arrays.asList(i.getItems()), 1)));
        }
        for (String name : e.inputs()) {
            for (Object one : each(get(r, name))) {
                if (one != null) {
                    List<ItemStack> any = stacks(one);
                    in.add(need(any, any.isEmpty() ? 1 : any.get(0).getCount()));
                }
            }
        }
        List<Card.Part<ItemKey>> out = new ArrayList<>();
        if (e.outputs().isEmpty()) {
            out.addAll(parts(List.of(r.getResultItem(access))));
        }
        for (String name : e.outputs()) {
            out.addAll(parts(stacks(get(r, name))));
        }
        return new Raw(merged(in), out);
    }

    /** Une valeur seule, ou chacune de celles d'une liste : autant d'ingrédients. */
    private static List<Object> each(Object v) {
        if (v instanceof Collection<?> l) {
            return new ArrayList<>(l);
        }
        return v instanceof Object[] a ? Arrays.asList(a) : Collections.singletonList(v);
    }

    private static Raw create(ProcessingRecipe<?> p, Machines.Entry e) {
        HeatCondition heat = p.getRequiredHeat();
        if (heat != HeatCondition.NONE && !e.traits().heat() || p instanceof ItemApplicationRecipe a && a.shouldKeepHeldItem()) {
            return null; // un outil gardé s'use dans la main du déployeur : ce n'est pas un ingrédient
        }
        List<Way.Need<ItemKey>> in = new ArrayList<>();
        p.getIngredients().forEach(i -> in.add(need(Arrays.asList(i.getItems()), 1)));
        p.getFluidIngredients().forEach(f -> in.add(new Way.Need<>(f.getMatchingFluidStacks().stream().limit(MAX_ANY).map(DropItem::key).distinct().toList(), f.getRequiredAmount())));
        List<Way.Need<ItemKey>> all = merged(in);
        if (e.traits().fed() && all.size() != in.size()) {
            return null; // deux fois le même objet, l'un dessous et l'autre dans l'outil : la carte ne saurait pas les séparer
        }
        List<Card.Part<ItemKey>> out = new ArrayList<>(parts(p.getRollableResults().stream().filter(o -> o.getChance() >= 1).map(ProcessingOutput::getStack).toList()));
        p.getFluidResults().stream().filter(f -> !f.isEmpty()).forEach(f -> out.add(new Card.Part<>(DropItem.key(f), f.getAmount())));
        return new Raw(all, out, luck(p.getRollableResults(), 1), heat == HeatCondition.NONE ? "" : heat == HeatCondition.HEATED ? Machines.HEATED : Machines.SUPERHEATED);
    }

    /** Une chaîne d'assemblage : la pièce de départ seulement, le reste attend dans les déployeurs et les becs de la chaîne. */
    private static Raw line(SequencedAssemblyRecipe s) {
        double all = s.resultPool.stream().mapToDouble(ProcessingOutput::getChance).sum();
        List<Way.Luck<ItemKey>> lucky = all <= 0 ? List.of() : luck(s.resultPool, all);
        List<Card.Part<ItemKey>> sure = s.resultPool.size() == 1 ? parts(List.of(s.resultPool.get(0).getStack())) : List.of();
        return new Raw(List.of(need(Arrays.asList(s.getIngredient().getItems()), 1)), sure, sure.isEmpty() ? lucky : List.of(), "");
    }

    /** @param all somme des chances : 1 quand chaque résultat se tire à part */
    private static List<Way.Luck<ItemKey>> luck(List<ProcessingOutput> pool, double all) {
        return pool.stream().filter(o -> o.getChance() > 0 && o.getChance() < all && !o.getStack().isEmpty()).map(o -> new Way.Luck<>(ItemKey.of(o.getStack()), o.getStack().getCount(), o.getChance() / all)).toList();
    }

    /** Une ligne par ingrédient : trois fois le même en font une de trois. */
    private static List<Way.Need<ItemKey>> merged(List<Way.Need<ItemKey>> in) {
        Map<List<ItemKey>, Long> sum = new java.util.LinkedHashMap<>();
        in.forEach(n -> sum.merge(n.any(), n.count(), Long::sum));
        return sum.entrySet().stream().map(x -> new Way.Need<>(x.getKey(), x.getValue())).toList();
    }

    private static Way.Need<ItemKey> need(List<ItemStack> any, long count) {
        return new Way.Need<>(any.stream().filter(s -> !s.isEmpty()).limit(MAX_ANY).map(ItemKey::of).distinct().toList(), count);
    }

    private static List<Card.Part<ItemKey>> parts(List<ItemStack> stacks) {
        return stacks.stream().filter(s -> !s.isEmpty()).map(WayReader::part).toList();
    }

    private static Card.Part<ItemKey> part(ItemStack s) {
        return new Card.Part<>(ItemKey.of(s), s.getCount());
    }

    /** Les piles que désigne cette valeur : pile, ingrédient, liste, valeur retardée, ou ingrédient compté d'un mod. */
    private List<ItemStack> stacks(Object v) throws ReflectiveOperationException {
        if (v instanceof ItemStack s) {
            return List.of(s);
        }
        if (v instanceof Ingredient i) {
            return Arrays.asList(i.getItems());
        }
        if (v instanceof Supplier<?> s) {
            return stacks(s.get());
        }
        if (v instanceof Object[] a) {
            return stacks(Arrays.asList(a));
        }
        if (v instanceof Collection<?> l) {
            List<ItemStack> out = new ArrayList<>();
            for (Object x : l) {
                out.addAll(stacks(x));
            }
            return out;
        }
        for (String name : List.of("getMatchingStacks", "getRepresentations")) {
            if (v != null && member(v.getClass(), name) != null) {
                return stacks(get(v, name));
            }
        }
        throw new NoSuchMethodException("no item in " + (v == null ? "null" : v.getClass().getName()));
    }

    private Object get(Object o, String name) throws ReflectiveOperationException {
        AccessibleObject m = member(o.getClass(), name);
        if (m == null) {
            throw new NoSuchMethodException(o.getClass().getName() + "." + name);
        }
        return m instanceof Method x ? x.invoke(o) : ((Field) m).get(o);
    }

    private AccessibleObject member(Class<?> c, String name) {
        return members.computeIfAbsent(c.getName() + "." + name, k -> {
            AccessibleObject m = Arrays.stream(c.getMethods()).filter(x -> x.getName().equals(name) && x.getParameterCount() == 0).map(x -> (AccessibleObject) x)
                    .findFirst().orElseGet(() -> Arrays.stream(c.getFields()).filter(x -> x.getName().equals(name)).findFirst().orElse(null));
            if (m != null) {
                m.setAccessible(true);
            }
            return m;
        });
    }
}
