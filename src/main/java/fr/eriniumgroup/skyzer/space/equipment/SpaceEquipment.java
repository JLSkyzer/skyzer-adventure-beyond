package fr.eriniumgroup.skyzer.space.equipment;

import fr.eriniumgroup.skyzer.space.Space;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.ItemStackHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Équipement spatial d'un joueur : onze cases propres, portées par ses données (jamais par une {@code SavedData}).
 * La poussée et le vol plané ne sont pas sauvegardés.
 */
public final class SpaceEquipment {

    public static final Capability<SpaceEquipment> CAP = CapabilityManager.get(new CapabilityToken<>() {});

    private final ItemStackHandler items = new ItemStackHandler(EquipmentSlotKind.SIZE) {
        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return accepts(slot, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed = true;
        }
    };

    private Appearance appearance = Appearance.SUIT;
    private boolean changed;

    public long lastBoost = -1000;
    public long lastPvp = -1000;
    public int boostsInAir;
    public boolean parachuteOpen;
    public boolean thrusting;
    public boolean gliding;
    /** Bits du dernier envoi (parachute, poussée, vol plané). */
    public int sentFlags;

    public static Optional<SpaceEquipment> of(@Nullable Player player) {
        return player == null ? Optional.empty() : player.getCapability(CAP).resolve();
    }

    public ItemStackHandler items() {
        return items;
    }

    public ItemStack get(EquipmentSlotKind kind) {
        return items.getStackInSlot(kind.index());
    }

    public boolean accepts(int slot, ItemStack stack) {
        if (stack.isEmpty() || slot < 0 || slot >= EquipmentSlotKind.SIZE) {
            return false;
        }
        EquipmentSlotKind kind = EquipmentSlotKind.values()[slot];
        return switch (kind) {
            case HEAD, CHEST, LEGS, FEET -> stack.getItem() instanceof ArmorItem armor
                    && armor.getEquipmentSlot() == kind.armorSlot() && stack.is(Space.SUITS);
            case MASK -> stack.is(EquipmentItems.MASKS);
            case HARNESS -> stack.is(EquipmentItems.HARNESSES);
            case TANK_A, TANK_B -> EquipmentItems.isTank(stack);
            case MODULE_1, MODULE_2, MODULE_3 -> {
                Optional<ModuleKind> module = SpaceModuleItem.kindOf(stack);
                if (module.isEmpty()) {
                    yield false;
                }
                boolean twin = false;
                for (int i = EquipmentSlotKind.MODULE_1.index(); i <= EquipmentSlotKind.MODULE_3.index(); i++) {
                    twin |= i != slot && SpaceModuleItem.kindOf(items.getStackInSlot(i)).equals(module);
                }
                yield !twin;
            }
        };
    }

    public ItemStack module(ModuleKind kind) {
        for (int i = EquipmentSlotKind.MODULE_1.index(); i <= EquipmentSlotKind.MODULE_3.index(); i++) {
            ItemStack stack = items.getStackInSlot(i);
            if (stack.getItem() instanceof SpaceModuleItem && SpaceModuleItem.kindOf(stack).orElse(null) == kind) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean hasModule(ModuleKind kind) {
        return !module(kind).isEmpty();
    }

    public boolean fullSuit(TagKey<Item> tag) {
        for (int i = 0; i < 4; i++) {
            if (!items.getStackInSlot(i).is(tag)) {
                return false;
            }
        }
        return true;
    }

    public EquipmentRules.OxygenState oxygenState(TagKey<Item> suitTag) {
        ItemStack a = get(EquipmentSlotKind.TANK_A);
        ItemStack b = get(EquipmentSlotKind.TANK_B);
        return new EquipmentRules.OxygenState(!get(EquipmentSlotKind.MASK).isEmpty(),
                !get(EquipmentSlotKind.HARNESS).isEmpty(), fullSuit(suitTag), EquipmentItems.oxygen(a),
                EquipmentItems.oxygen(b), EquipmentItems.capacity(a), EquipmentItems.capacity(b));
    }

    /** Ce que les modules et le matériel d'oxygène ajoutent sur le joueur ({@code EquipmentRules.GEAR_*}). */
    public int gear() {
        return EquipmentRules.gear(!get(EquipmentSlotKind.MASK).isEmpty(), !get(EquipmentSlotKind.HARNESS).isEmpty(),
                !get(EquipmentSlotKind.TANK_A).isEmpty(), !get(EquipmentSlotKind.TANK_B).isEmpty(),
                hasModule(ModuleKind.PROPULSOR), hasModule(ModuleKind.THERMAL));
    }

    public Appearance appearance() {
        return appearance;
    }

    public void setAppearance(Appearance value) {
        appearance = value;
        changed = true;
    }

    public boolean changed() {
        return changed;
    }

    public void markChanged() {
        changed = true;
    }

    public void clearChanged() {
        changed = false;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items.serializeNBT());
        tag.putString("Appearance", appearance.name());
        tag.putLong("LastBoost", lastBoost);
        tag.putLong("LastPvp", lastPvp);
        tag.putInt("BoostsInAir", boostsInAir);
        tag.putBoolean("Parachute", parachuteOpen);
        return tag;
    }

    public void load(CompoundTag tag) {
        CompoundTag stored = tag.getCompound("Items").copy();
        stored.putInt("Size", EquipmentSlotKind.SIZE); // une taille étrangère changerait le nombre de cases
        items.deserializeNBT(stored);
        appearance = Appearance.byName(tag.getString("Appearance"));
        lastBoost = tag.contains("LastBoost") ? tag.getLong("LastBoost") : -1000;
        lastPvp = tag.contains("LastPvp") ? tag.getLong("LastPvp") : -1000;
        boostsInAir = tag.getInt("BoostsInAir");
        parachuteOpen = tag.getBoolean("Parachute");
        changed = true;
    }

    /** Vide les cases et rend les piles : chaque objet ne sort qu'une fois. */
    public List<ItemStack> takeAll() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack stack = items.getStackInSlot(i);
            if (!stack.isEmpty()) {
                items.setStackInSlot(i, ItemStack.EMPTY);
                out.add(stack);
            }
        }
        return out;
    }

    public static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final SpaceEquipment data = new SpaceEquipment();
        private final LazyOptional<SpaceEquipment> optional = LazyOptional.of(() -> data);

        @Nonnull
        @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
            return CAP.orEmpty(cap, optional);
        }

        @Override
        public CompoundTag serializeNBT() {
            return data.save();
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            data.load(nbt);
        }
    }
}
