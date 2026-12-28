package fr.eriniumgroup.skyzer.warehouse.craft.smart;

import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import fr.eriniumgroup.skyzer.warehouse.rack.DropItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.RecipeType;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlock;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.crafting.IShapedRecipe;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Ce que les machines de Create ne montrent pas dans un inventaire : le vent, le feu, la grille d'assembleurs. */
public final class Contraptions {

    private static final int WIND = 8;

    private Contraptions() {}

    // --- ventilateur ---

    /** Ce que le vent fait ici aux objets posés : lavage ou hantise ; vide sans ventilateur tourné vers ce bloc. */
    static String wind(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            String through = "";
            for (int i = 1; i <= WIND; i++) {
                BlockPos p = pos.relative(d, i);
                if (!level.isLoaded(p)) {
                    break;
                }
                BlockState s = level.getBlockState(p);
                if (AllBlocks.ENCASED_FAN.has(s)) {
                    if (s.getValue(EncasedFanBlock.FACING) == d.getOpposite() && !through.isEmpty()) {
                        return through;
                    }
                    break;
                }
                FanProcessingType t = FanProcessingType.getAt(level, p);
                through = t == AllFanProcessingTypes.SPLASHING ? "splashing" : t == AllFanProcessingTypes.HAUNTING ? "haunting" : through;
            }
        }
        return "";
    }

    /** Un dépôt n'a qu'une place, pour ce qu'on y pose comme pour ce qui en sort, et ne prend rien d'autre tant qu'elle est prise. */
    public static boolean stand(BlockEntity m) {
        return AllBlocks.DEPOT.has(m.getBlockState());
    }

    // --- filtre ---

    /** Le filtre qui choisit la recette : la scie et le bassin en ont un, et enchaînent toutes leurs recettes quand il est vide. */
    @Nullable
    private static FilteringBehaviour filter(@Nullable BlockEntity m) {
        FilteringBehaviour f = m == null ? null : BlockEntityBehaviour.get(m, FilteringBehaviour.TYPE);
        return f != null && f.isRecipeFilter() ? f : null;
    }

    /** Cette machine choisit-elle sa recette avec un filtre ? */
    public static boolean picks(@Nullable BlockEntity m) {
        return filter(m) != null;
    }

    /**
     * Règle le filtre sur {@code want}, ou le vide. Un filtre posé par un joueur reste tel quel.
     *
     * @param ours ce que l'Entrepôt y avait mis
     * @return vrai si le filtre a changé
     */
    public static boolean aim(@Nullable BlockEntity m, ItemStack want, ItemStack ours) {
        FilteringBehaviour f = filter(m);
        if (f == null || ItemStack.isSameItemSameTags(f.getFilter(), want) || !f.getFilter().isEmpty() && !ItemStack.isSameItemSameTags(f.getFilter(), ours)) {
            return false;
        }
        return f.setFilter(want.copy());
    }

    /** Le filtre posé par le joueur laisse-t-il faire une recette dont voici le premier résultat ? */
    public static boolean lets(@Nullable BlockEntity m, Supplier<ItemStack> first, ItemStack ours) {
        FilteringBehaviour f = filter(m);
        return f == null || f.getFilter().isEmpty() || ItemStack.isSameItemSameTags(f.getFilter(), ours) || f.test(first.get());
    }

    /** Le premier résultat de la recette de cette carte, le seul que le filtre regarde : l'objet voulu n'est parfois que le second. */
    public static ItemStack first(Level level, Card<ItemKey> card) {
        ItemStack out = level.getRecipeManager().getRecipes().stream()
                .filter(r -> r instanceof ProcessingRecipe<?> p && Machines.does(card.machine(), String.valueOf(BuiltInRegistries.RECIPE_TYPE.getKey(r.getType()))) && makes(p, card))
                .findFirst().map(r -> first((ProcessingRecipe<?>) r, level)).orElseGet(() -> shown(card.result().key()));
        return out.getItem() instanceof FilterItem ? ItemStack.EMPTY : out; // la machine rend un vrai filtre quand on la casse : ce serait un objet de trop
    }

    private static boolean makes(ProcessingRecipe<?> p, Card<ItemKey> card) {
        ItemKey goal = card.result().key();
        List<ItemStack> in = card.needs().keySet().stream().filter(k -> !DropItem.is(k)).map(k -> k.stack(1)).toList();
        return (p.getRollableResults().stream().anyMatch(o -> goal.matches(o.getStack())) || p.getFluidResults().stream().anyMatch(f -> goal.equals(DropItem.key(f))))
                && p.getIngredients().stream().allMatch(i -> in.stream().anyMatch(i)) && in.stream().allMatch(s -> p.getIngredients().stream().anyMatch(i -> i.test(s)));
    }

    private static ItemStack first(ProcessingRecipe<?> p, Level level) {
        ItemStack out = p.getResultItem(level.registryAccess());
        return !out.isEmpty() ? out.copyWithCount(1) : p.getFluidResults().isEmpty() ? ItemStack.EMPTY : new ItemStack(p.getFluidResults().get(0).getFluid().getBucket());
    }

    private static ItemStack shown(ItemKey k) {
        return DropItem.is(k) ? new ItemStack(DropItem.fluid(k, 1).getFluid().getBucket()) : k.stack(1);
    }

    // --- brûleur ---

    static boolean burner(Level level, BlockPos basin) {
        return level.getBlockState(basin.below()).getBlock() instanceof BlazeBurnerBlock && BlazeBurnerBlock.getHeatLevelOf(level.getBlockState(basin.below())) != BlazeBurnerBlock.HeatLevel.NONE;
    }

    /** Le brûleur chauffe-t-il assez pour cette machine ? Vrai pour une machine froide. */
    public static boolean hot(Level level, BlockPos basin, String machine) {
        HeatCondition c = machine.endsWith(Machines.SUPERHEATED) ? HeatCondition.SUPERHEATED : machine.endsWith(Machines.HEATED) ? HeatCondition.HEATED : HeatCondition.NONE;
        return c.testBlazeBurner(BlazeBurnerBlock.getHeatLevelOf(level.getBlockState(basin.below())));
    }

    /** Donne un combustible au brûleur ; faux s'il n'en veut pas maintenant. */
    public static boolean stoke(Level level, BlockPos basin, ItemStack one) {
        BlockPos at = basin.below();
        BlockState s = level.getBlockState(at);
        return s.getBlock() instanceof BlazeBurnerBlock && BlazeBurnerBlock.tryInsert(s, level, at, one.copy(), false, false, false).getResult().consumesAction();
    }

    // --- assembleurs mécaniques ---

    public static boolean crafter(BlockEntity m) {
        return m instanceof MechanicalCrafterBlockEntity;
    }

    /** Case de la grille → objet. La colonne 0 est à gauche quand on regarde la face des assembleurs. */
    private record Cell(int row, int col) {}

    /**
     * Pose les ingrédients d'une carte dans la grille d'assembleurs dont fait partie {@code m}.
     *
     * @param simulate ne rien poser, dire seulement si c'est possible
     */
    public static boolean lay(Level level, BlockEntity m, Card<ItemKey> card, boolean simulate) {
        Map<Cell, MechanicalCrafterBlockEntity> grid = grid((MechanicalCrafterBlockEntity) m);
        if (grid.isEmpty() || grid.values().stream().anyMatch(MechanicalCrafterBlockEntity::craftingItemPresent)) {
            return false;
        }
        for (Recipe<?> r : level.getRecipeManager().getAllRecipesFor(AllRecipeTypes.MECHANICAL_CRAFTING.<RecipeType<Recipe<Container>>>getType())) {
            if (r instanceof IShapedRecipe<?> s && card.result().key().matches(r.getResultItem(level.registryAccess()))) {
                Map<Cell, ItemKey> plan = arrange(s, r.getIngredients(), card);
                if (plan != null && plan.keySet().stream().allMatch(grid::containsKey) && plan.entrySet().stream().allMatch(e -> put(grid.get(e.getKey()), e.getValue(), true))) {
                    if (!simulate) {
                        plan.forEach((c, k) -> put(grid.get(c), k, false));
                        start(m);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /** Lance l'assemblage, comme un signal de redstone : des cases peuvent rester vides. */
    public static void start(BlockEntity m) {
        MechanicalCrafterBlockEntity c = (MechanicalCrafterBlockEntity) m;
        List<MechanicalCrafterBlockEntity> all = RecipeGridHandler.getAllCraftersOfChain(c);
        if (all != null && all.stream().anyMatch(MechanicalCrafterBlockEntity::craftingItemPresent)) {
            c.checkCompletedRecipe(true);
        }
    }

    private static boolean put(MechanicalCrafterBlockEntity c, ItemKey k, boolean simulate) {
        return c.getInventory().insertItem(0, k.stack(1), simulate).isEmpty();
    }

    private static Map<Cell, MechanicalCrafterBlockEntity> grid(MechanicalCrafterBlockEntity m) {
        List<MechanicalCrafterBlockEntity> all = RecipeGridHandler.getAllCraftersOfChain(m);
        Direction right = m.getBlockState().getValue(MechanicalCrafterBlock.HORIZONTAL_FACING).getCounterClockWise();
        Map<Cell, MechanicalCrafterBlockEntity> out = new HashMap<>();
        if (all == null || all.isEmpty()) {
            return out;
        }
        int top = all.stream().mapToInt(c -> c.getBlockPos().getY()).max().orElse(0), left = all.stream().mapToInt(c -> along(c, right)).min().orElse(0);
        all.forEach(c -> out.put(new Cell(top - c.getBlockPos().getY(), along(c, right) - left), c));
        return out;
    }

    private static int along(BlockEntity c, Direction right) {
        return c.getBlockPos().getX() * right.getStepX() + c.getBlockPos().getZ() * right.getStepZ();
    }

    /** Quel objet de la carte va dans quelle case ; {@code null} si ce n'est pas la recette de la carte. */
    private static Map<Cell, ItemKey> arrange(IShapedRecipe<?> s, List<Ingredient> cells, Card<ItemKey> card) {
        Map<ItemKey, Long> left = new HashMap<>(card.needs());
        Map<Cell, ItemKey> out = new HashMap<>();
        List<Integer> todo = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            if (!cells.get(i).isEmpty()) {
                todo.add(i);
            }
        }
        for (int i : todo) {
            ItemKey k = left.entrySet().stream().filter(e -> e.getValue() > 0 && cells.get(i).test(e.getKey().stack(1))).map(Map.Entry::getKey).findFirst().orElse(null);
            if (k == null) {
                return null;
            }
            left.merge(k, -1L, Long::sum);
            out.put(new Cell(i / s.getRecipeWidth(), i % s.getRecipeWidth()), k);
        }
        return left.values().stream().allMatch(n -> n == 0) ? out : null;
    }
}
