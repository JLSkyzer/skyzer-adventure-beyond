package fr.eriniumgroup.skyzer.fusion;

import fr.eriniumgroup.skyzer.fusion.port.EnergyPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.FusionPort;
import fr.eriniumgroup.skyzer.fusion.port.KineticPortBlockEntity;
import fr.eriniumgroup.skyzer.fusion.port.ManaPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Noyau de Fusion : valide la structure, choisit la recette, puise mana et énergie dans les ports au fil des ticks.
 * Une entrée qui manque met en pause ; les Cœurs ne sont jamais consommés. Une fusion entamée garde sa recette
 * jusqu'au bout, même si une autre, plus exigeante, devient possible.
 */
public final class FusionCoreBlockEntity extends BlockEntity {

    private static final int REVALIDATE = 40;
    private static final int RETRY_RECIPE = 20;

    private final FusionInventory inventory = new FusionInventory() {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot < FIRST_OUTPUT) {
                recipeStale = true;
            }
        }
    };

    private FusionStructure.Result structure =
            new FusionStructure.Result(false, List.of(), Set.of(), List.of());
    private int sinceCheck = REVALIDATE;
    private boolean recipeStale = true;
    private int sinceRecipe;
    /** Les entrées de la recette en cours sont là. */
    private boolean supplied;
    @Nullable
    private FusionRecipe recipe;
    @Nullable
    private FusionProcess process;
    private boolean paused;
    private String status = "unformed";

    // reprise après chargement
    @Nullable
    private ResourceLocation savedRecipe;
    private int savedProgress;

    public FusionCoreBlockEntity(BlockPos pos, BlockState state) {
        super(FusionContent.CORE_ENTITY.get(), pos, state);
    }

    public FusionInventory inventory() {
        return inventory;
    }

    public FusionStructure.Result structure() {
        return structure;
    }

    /** idle, running, paused, unformed, inputs, mana, energy, rotation ou output. */
    public String status() {
        return status;
    }

    @Nullable
    public FusionRecipe recipe() {
        return recipe;
    }

    public int progress() {
        return process == null ? 0 : process.progress();
    }

    public boolean paused() {
        return paused;
    }

    public void togglePause() {
        paused = !paused;
        setChanged();
    }

    /** Oublie la fusion entamée : les ingrédients restent, le mana et l'énergie déjà brûlés sont perdus. */
    public void abandon() {
        process = null;
        recipe = null;
        savedRecipe = null;
        savedProgress = 0;
        recipeStale = true;
        setChanged();
    }

    public boolean uses(BlockPos port) {
        return structure.formed() && structure.ports().contains(port);
    }

    private PartKind kindAt(BlockPos pos) {
        // un chunk non chargé n'est jamais chargé pour la validation
        if (level == null || !level.hasChunkAt(pos)) {
            return PartKind.OTHER;
        }
        // un port tenu par un autre Noyau formé ne compte pas
        if (level.getBlockEntity(pos) instanceof FusionPort port) {
            FusionCoreBlockEntity holder = port.core();
            if (holder != null && holder != this) {
                return PartKind.OTHER;
            }
        }
        return FusionContent.kindOf(level.getBlockState(pos));
    }

    /** Revérifie la structure tout de suite et rattache les ports. */
    public void revalidate() {
        if (level == null || level.isClientSide) {
            return;
        }
        sinceCheck = 0;
        BlockState state = getBlockState();
        structure = FusionStructure.validate(this::kindAt, worldPosition, state.getValue(FusionCoreBlock.FACING));
        if (structure.formed()) {
            for (BlockPos p : structure.ports()) {
                if (level.getBlockEntity(p) instanceof FusionPort port) {
                    port.setCore(worldPosition);
                }
            }
        }
        if (state.getValue(FusionCoreBlock.FORMED) != structure.formed()) {
            level.setBlock(worldPosition, state.setValue(FusionCoreBlock.FORMED, structure.formed()), 2);
        }
    }

    private <T extends BlockEntity> List<T> ports(Class<T> type) {
        if (level == null || !structure.formed()) {
            return List.of();
        }
        return structure.ports().stream().filter(level::hasChunkAt).map(level::getBlockEntity)
                .filter(type::isInstance).map(type::cast).toList();
    }

    public long mana() {
        return ports(ManaPortBlockEntity.class).stream().mapToLong(ManaPortBlockEntity::getCurrentMana).sum();
    }

    public long manaCapacity() {
        return (long) ports(ManaPortBlockEntity.class).size() * ManaPortBlockEntity.capacity();
    }

    public long energy() {
        return ports(EnergyPortBlockEntity.class).stream().mapToLong(EnergyPortBlockEntity::getEnergyStored).sum();
    }

    public long energyCapacity() {
        return ports(EnergyPortBlockEntity.class).stream().mapToLong(EnergyPortBlockEntity::getMaxEnergyStored).sum();
    }

    /** La plus lente des entrées cinétiques. */
    public float rpm() {
        return (float) ports(KineticPortBlockEntity.class).stream().mapToDouble(k -> Math.abs(k.getSpeed())).min()
                .orElse(0);
    }

    private boolean overStressed() {
        return ports(KineticPortBlockEntity.class).stream().anyMatch(KineticPortBlockEntity::isOverStressed);
    }

    /** Parmi les recettes possibles, la plus exigeante ; à égalité, la première par identifiant. */
    @Nullable
    private FusionRecipe select() {
        if (level == null) {
            return null;
        }
        var view = inventory.view();
        return level.getRecipeManager().getAllRecipesFor(FusionContent.TYPE.get()).stream()
                .filter(r -> r.matches(view, level))
                .min(Comparator.<FusionRecipe>comparingInt(r -> -r.inputs().size())
                        .thenComparingInt(r -> -r.inputs().stream().mapToInt(CountedIngredient::count).sum())
                        .thenComparing(r -> r.getId().toString()))
                .orElse(null);
    }

    private void updateRecipe() {
        // les recettes peuvent changer sous nos pieds (/reload) : on les relit périodiquement
        if (!recipeStale && ++sinceRecipe < RETRY_RECIPE) {
            return;
        }
        recipeStale = false;
        sinceRecipe = 0;
        resume();
        if (process != null && process.progress() > 0) {
            FusionRecipe held = byId(recipe.getId());
            if (held != null) {
                if (!process.requirement().equals(held.requirement())) {
                    process = restored(held, process.progress());
                }
                recipe = held;
                supplied = held.matches(inventory.view(), level);
                return;
            }
            // recette retirée par un datapack : la fusion est abandonnée
            recipe = null;
            process = null;
        }
        FusionRecipe found = select();
        supplied = found != null;
        if (found == null) {
            recipe = null;
            process = null;
            return;
        }
        if (process == null || recipe == null || !recipe.getId().equals(found.getId())
                || !process.requirement().equals(found.requirement())) {
            process = new FusionProcess(found.requirement());
        }
        recipe = found;
    }

    /** Reprend, une fois, la fusion enregistrée avec le bloc. */
    private void resume() {
        if (savedRecipe == null) {
            return;
        }
        FusionRecipe saved = byId(savedRecipe);
        if (saved != null) {
            recipe = saved;
            process = restored(saved, savedProgress);
        }
        savedRecipe = null;
    }

    @Nullable
    private FusionRecipe byId(ResourceLocation id) {
        return level != null && level.getRecipeManager().byKey(id).orElse(null) instanceof FusionRecipe r ? r : null;
    }

    private static FusionProcess restored(FusionRecipe recipe, int progress) {
        FusionProcess p = new FusionProcess(recipe.requirement());
        p.restore(progress);
        return p;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FusionCoreBlockEntity be) {
        be.step();
    }

    private void step() {
        if (++sinceCheck >= REVALIDATE) {
            revalidate();
        }
        if (!structure.formed()) {
            status = "unformed";
            return;
        }
        updateRecipe();
        if (recipe == null || process == null) {
            status = "idle";
            return;
        }
        if (paused) {
            status = "paused";
            return;
        }
        if (!supplied) {
            status = "inputs";
            return;
        }
        // avant de consommer les entrées : la structure et la recette doivent être vraies à cet instant
        if (process.progress() + 1 >= process.requirement().time()) {
            revalidate();
            recipeStale = true;
            updateRecipe();
            if (!structure.formed() || recipe == null || process == null || !supplied) {
                status = !structure.formed() ? "unformed" : recipe == null ? "idle" : "inputs";
                return;
            }
        }
        FusionProcess.TickResult result = process.tick(mana(), energy(), rpm(), overStressed(),
                inventory.addResult(recipe.result().copy(), true));
        switch (result) {
            case PROGRESSED -> {
                draw();
                status = "running";
            }
            case DONE -> finish();
            case STALLED_MANA -> status = "mana";
            case STALLED_ENERGY -> status = "energy";
            case STALLED_ROTATION -> status = "rotation";
            case STALLED_OUTPUT -> status = "output";
        }
    }

    private void draw() {
        long mana = process.manaToConsume();
        for (ManaPortBlockEntity p : ports(ManaPortBlockEntity.class)) {
            mana -= p.takeMana(mana);
        }
        long energy = process.energyToConsume();
        for (EnergyPortBlockEntity p : ports(EnergyPortBlockEntity.class)) {
            energy -= p.takeEnergy(energy);
        }
        setChanged();
    }

    private void finish() {
        FusionRecipe done = recipe;
        int[][] plan = done.plan(inventory.view()).orElse(null);
        if (plan == null) {
            return;
        }
        draw();
        inventory.consume(plan);
        inventory.addResult(done.result().copy(), false);
        process = null;
        recipe = null;
        recipeStale = true;
        status = "idle";
        setChanged();
    }

    public void dropContents() {
        if (level == null) {
            return;
        }
        for (int i = 0; i < inventory.getSlots(); i++) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    inventory.getStackInSlot(i).copy());
            inventory.setStackInSlot(i, net.minecraft.world.item.ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Items", inventory.serializeNBT());
        tag.putBoolean("Paused", paused);
        if (recipe != null && process != null) {
            tag.putString("Recipe", recipe.getId().toString());
            tag.putInt("Progress", process.progress());
        } else if (savedRecipe != null) {
            tag.putString("Recipe", savedRecipe.toString());
            tag.putInt("Progress", savedProgress);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        CompoundTag items = tag.getCompound("Items");
        items.putInt("Size", FusionInventory.SIZE);
        inventory.deserializeNBT(items);
        paused = tag.getBoolean("Paused");
        savedRecipe = tag.contains("Recipe") ? ResourceLocation.tryParse(tag.getString("Recipe")) : null;
        savedProgress = tag.getInt("Progress");
        recipeStale = true;
    }
}
