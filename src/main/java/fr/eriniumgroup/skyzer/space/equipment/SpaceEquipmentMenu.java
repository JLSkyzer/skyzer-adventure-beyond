package fr.eriniumgroup.skyzer.space.equipment;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.datafixers.util.Pair;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.space.Space;
import fr.eriniumgroup.skyzer.space.SpaceConfig;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import fr.eriniumgroup.skyzer.web.HybridMenu;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSlotZone;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Menu hybride de l'Équipement : cases 0 à 10 dans l'ordre de {@link EquipmentSlotKind}, puis l'inventaire. */
public final class SpaceEquipmentMenu extends AbstractContainerMenu implements HybridMenu {

    public static final String SCREEN = "space_equipment";
    public static final int PANEL_WIDTH = 176;
    public static final int PANEL_HEIGHT = 190;
    public static final int SIDE_WIDTH = 140;

    /** Position (x, y du contenu) des onze cases, dans l'ordre de {@link EquipmentSlotKind}. */
    private static final int[][] SLOTS = {
            {8, 20}, {8, 38}, {8, 56}, {8, 74},
            {44, 20}, {44, 38},
            {80, 20}, {98, 20},
            {80, 74}, {98, 74}, {116, 74}};

    private static final List<WebSlotZone> ZONES = List.of(
            new WebSlotZone("suit", 7, 19, 1, 4),
            new WebSlotZone("mask", 43, 19, 1, 2),
            new WebSlotZone("tanks", 79, 19, 2, 1),
            new WebSlotZone("modules", 79, 73, 3, 1),
            new WebSlotZone("inventory", 7, 107, 9, 3),
            new WebSlotZone("hotbar", 7, 165, 9, 1));

    private final Player player;
    private int ticks;

    public SpaceEquipmentMenu(int id, Inventory inv) {
        super(SpaceContent.EQUIPMENT_MENU.get(), id);
        this.player = inv.player;
        SpaceEquipment eq = SpaceEquipment.of(player).orElse(null);
        // côté client le contenu arrive par la synchronisation des cases
        IItemHandler items = !player.level().isClientSide && eq != null ? eq.items()
                : new ItemStackHandler(EquipmentSlotKind.SIZE);
        for (int i = 0; i < EquipmentSlotKind.SIZE; i++) {
            addSlot(new SlotItemHandler(items, i, SLOTS[i][0], SLOTS[i][1]) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return SpaceEquipment.of(player).map(e -> e.accepts(getSlotIndex(), stack)).orElse(false);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }

                @Override
                public Pair<ResourceLocation, ResourceLocation> getNoItemIcon() {
                    return Pair.of(InventoryMenu.BLOCK_ATLAS, SkyzerBeyond.id("item/slot/" + hint(getSlotIndex())));
                }

                @Override
                public void setChanged() {
                    SpaceEquipment.of(player).ifPresent(SpaceEquipment::markChanged);
                }
            });
        }
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 108 + r * 18));
            }
        }
        for (int c = 0; c < 9; c++) {
            addSlot(new Slot(inv, c, 8 + c * 18, 166));
        }
    }

    /**
     * Ce qu'attend une case vide : le nom de sa silhouette et de son infobulle. Une case de module montre un module qui n'est pas
     * encore posé, puisque chacun ne se pose qu'une fois.
     */
    public String hint(int slot) {
        EquipmentSlotKind kind = EquipmentSlotKind.values()[slot];
        return switch (kind) {
            case HEAD, CHEST, LEGS, FEET -> "suit_" + kind.name().toLowerCase(Locale.ROOT);
            case MASK -> "mask";
            case HARNESS -> "harness";
            case TANK_A, TANK_B -> "tank";
            case MODULE_1, MODULE_2, MODULE_3 -> {
                List<ModuleKind> left = new ArrayList<>(List.of(ModuleKind.values()));
                int rank = 0;
                for (int i = EquipmentSlotKind.MODULE_1.index(); i <= EquipmentSlotKind.MODULE_3.index(); i++) {
                    ItemStack stack = slots.get(i).getItem();
                    if (!stack.isEmpty()) {
                        SpaceModuleItem.kindOf(stack).ifPresent(left::remove);
                    } else if (i < slot) {
                        rank++;
                    }
                }
                yield left.get(Math.min(rank, left.size() - 1)).name().toLowerCase(Locale.ROOT);
            }
        };
    }

    /** Ouverture demandée par l'onglet de l'inventaire. */
    public static void open(ServerPlayer p) {
        if (!Guard.realPlayer(p) || p.isSpectator() || !p.isAlive() || !Space.active(p.level())) {
            return;
        }
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new SpaceEquipmentMenu(id, inv),
                Component.translatable("skyzer_beyond.space.equipment.title")), buf -> {}, SCREEN, state(p), null);
    }

    public static void registerActions() {
        WebActionRouter.register(SCREEN, "toggle_appearance", (p, in) -> toggleAppearance(p));
    }

    public static void toggleAppearance(ServerPlayer p) {
        if (!Guard.realPlayer(p) || !(p.containerMenu instanceof SpaceEquipmentMenu)) {
            return;
        }
        SpaceEquipment.of(p).ifPresent(eq -> {
            eq.setAppearance(eq.appearance() == Appearance.SUIT ? Appearance.ARMOR : Appearance.SUIT);
            WebNet.push(p, SCREEN, state(p));
        });
    }

    /** État affiché par la page : codes et nombres seulement, les textes sont traduits par la page. */
    public static JsonObject state(Player p) {
        JsonObject out = new JsonObject();
        SpaceEquipment eq = SpaceEquipment.of(p).orElse(null);
        if (eq == null) {
            return out;
        }
        EquipmentRules.OxygenState s = eq.oxygenState(Space.SUITS);
        out.addProperty("breathing", EquipmentRules.canBreathe(s));
        JsonArray missing = new JsonArray();
        if (!s.fullSuit()) {
            missing.add("suit");
        }
        if (!s.mask()) {
            missing.add("mask");
        }
        if (!s.harness()) {
            missing.add("harness");
        }
        if (s.tankA() <= 0 && s.tankB() <= 0) {
            missing.add("tank");
        }
        out.add("missing", missing);
        out.addProperty("tankA", s.tankA());
        out.addProperty("capA", s.capA());
        out.addProperty("tankB", s.tankB());
        out.addProperty("capB", s.capB());
        out.addProperty("seconds", (s.tankA() + s.tankB()) * SpaceConfig.OXYGEN_INTERVAL.get() / 20);
        out.addProperty("cold", ThermalProtection.coldLevel(p));
        out.addProperty("heat", ThermalProtection.heatProtected(eq));
        ItemStack propulsor = eq.module(ModuleKind.PROPULSOR);
        out.addProperty("propulsor", propulsor.isEmpty() ? -1
                : Math.round(100f * PropulsorModuleItem.energy(propulsor) / PropulsorModuleItem.capacity()));
        out.addProperty("appearance", eq.appearance().name());
        return out;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player instanceof ServerPlayer p && ++ticks % 20 == 0) {
            WebNet.push(p, SCREEN, state(p));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < EquipmentSlotKind.SIZE) {
            if (!moveItemStackTo(stack, EquipmentSlotKind.SIZE, slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, EquipmentSlotKind.SIZE, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return p.isAlive() && Space.active(p.level());
    }

    @Override
    public String webScreen() {
        return SCREEN;
    }

    @Override
    public int panelWidth() {
        return PANEL_WIDTH;
    }

    @Override
    public int panelHeight() {
        return PANEL_HEIGHT;
    }

    @Override
    public int sideWidth() {
        return SIDE_WIDTH;
    }

    @Override
    public List<WebSlotZone> zones() {
        return ZONES;
    }
}
