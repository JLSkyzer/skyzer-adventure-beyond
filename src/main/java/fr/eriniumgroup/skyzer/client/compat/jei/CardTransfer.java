package fr.eriniumgroup.skyzer.client.compat.jei;

import java.util.stream.Stream;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.resources.ResourceLocation;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.craft.AutomationMenu;
import fr.eriniumgroup.skyzer.warehouse.craft.C2SFillCard;
import fr.eriniumgroup.skyzer.warehouse.craft.Card;
import fr.eriniumgroup.skyzer.warehouse.craft.StationMenu;
import fr.eriniumgroup.skyzer.warehouse.net.PorterPackets;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * « + » de JEI (S8.1) : dessine la recette dans la Station de craft ou dans une carte. Les machines possibles sont celles que JEI
 * montre à côté de la recette ; le serveur garde celle qui est vraiment dans l'Entrepôt.
 */
final class CardTransfer {

    private CardTransfer() {}

    private static void send(int menu, List<String> machines, IRecipeSlotsView slots, boolean grid) {
        List<List<ItemStack>> in = slots.getSlotViews(RecipeIngredientRole.INPUT).stream().map(v -> v.getItemStacks().limit(C2SFillCard.MAX_VARIANTS).toList())
                .filter(l -> grid || !l.isEmpty()).limit(Card.GRID).toList();
        List<ItemStack> out = grid ? List.of() : slots.getSlotViews(RecipeIngredientRole.OUTPUT).stream().map(CardTransfer::shown).filter(s -> !s.isEmpty()).limit(Card.GRID).toList();
        PorterPackets.CHANNEL.sendToServer(new C2SFillCard(menu, machines, in, out));
    }

    private static ItemStack shown(IRecipeSlotView v) {
        return v.getDisplayedIngredient(VanillaTypes.ITEM_STACK).or(() -> v.getItemStacks().findFirst()).orElse(ItemStack.EMPTY);
    }

    /** Station de craft : seulement les recettes de grille. */
    record Station() implements IRecipeTransferHandler<StationMenu, CraftingRecipe> {
        @Override
        public Class<? extends StationMenu> getContainerClass() {
            return StationMenu.class;
        }

        @Override
        public Optional<MenuType<StationMenu>> getMenuType() {
            return Optional.of(WarehouseContent.STATION_MENU.get());
        }

        @Override
        public RecipeType<CraftingRecipe> getRecipeType() {
            return RecipeTypes.CRAFTING;
        }

        @Nullable
        @Override
        public IRecipeTransferError transferRecipe(StationMenu menu, CraftingRecipe recipe, IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer) {
            if (doTransfer) {
                send(menu.containerId, List.of(""), slots, true);
            }
            return null;
        }
    }

    /** Station d'automatisation : toutes les recettes dont JEI connaît la machine. */
    static final class Automation implements IUniversalRecipeTransferHandler<AutomationMenu> {

        private final IJeiHelpers helpers;
        private final IRecipeTransferHandlerHelper errors;
        /** Machines par recette : JEI redemande à chaque image. */
        private final Map<Object, List<String>> known = new WeakHashMap<>();
        @Nullable static IJeiRuntime runtime;

        Automation(IJeiHelpers helpers, IRecipeTransferHandlerHelper errors) {
            this.errors = errors;
            this.helpers = helpers;
        }

        @Override
        public Class<? extends AutomationMenu> getContainerClass() {
            return AutomationMenu.class;
        }

        @Override
        public Optional<MenuType<AutomationMenu>> getMenuType() {
            return Optional.of(WarehouseContent.AUTOMATION_MENU.get());
        }

        @Nullable
        @Override
        public IRecipeTransferError transferRecipe(AutomationMenu menu, Object recipe, IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer) {
            List<String> machines = known.computeIfAbsent(recipe, this::machines);
            if (machines.isEmpty() || slots.getSlotViews(RecipeIngredientRole.OUTPUT).stream().allMatch(v -> shown(v).isEmpty())) {
                return errors.createUserErrorWithTooltip(Texts.tr("warehouse.jei.unknown"));
            }
            if (doTransfer) {
                send(menu.containerId, machines, slots, machines.get(0).isEmpty());
            }
            return null;
        }

        private List<String> machines(Object recipe) {
            if (recipe instanceof CraftingRecipe) {
                return List.of("");
            }
            if (runtime == null) {
                return List.of();
            }
            List<RecipeType<?>> types = helpers.getAllRecipeTypes().filter(t -> t.getRecipeClass().isInstance(recipe)).toList();
            Set<String> ids = new LinkedHashSet<>();
            for (RecipeType<?> t : types) {
                // plusieurs catégories partagent parfois la même classe : seule celle qui contient la recette compte
                if (types.size() == 1 || runtime.getRecipeManager().createRecipeLookup(t).get().anyMatch(r -> r == recipe)) {
                    runtime.getRecipeManager().createRecipeCatalystLookup(t).getItemStack().map(ItemStack::getItem).filter(BlockItem.class::isInstance)
                            .map(i -> ForgeRegistries.BLOCKS.getKey(((BlockItem) i).getBlock())).forEach(k -> ids.add(k.toString()));
                }
            }
            ResourceLocation type = recipe instanceof Recipe<?> r ? ForgeRegistries.RECIPE_TYPES.getKey(r.getType()) : null;
            return Stream.concat(type == null ? Stream.empty() : Stream.of(C2SFillCard.TYPE + type), ids.stream()).limit(C2SFillCard.MAX_MACHINES).toList();
        }
    }
}
