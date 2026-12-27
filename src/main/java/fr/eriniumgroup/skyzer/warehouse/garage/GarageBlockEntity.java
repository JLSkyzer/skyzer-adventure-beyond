package fr.eriniumgroup.skyzer.warehouse.garage;

import fr.eriniumgroup.skyzer.warehouse.panel.PanelHandlers;
import java.util.Arrays;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** Réserve d'énergie du Garage. Le robot lui-même vit dans la {@code SavedData} de l'Entrepôt. */
public final class GarageBlockEntity extends WarehouseBlockEntity {

    private final class Battery extends EnergyStorage {
        Battery() {
            super(WarehouseConfig.energyCapacity(), WarehouseConfig.energyReceive(), 0);
        }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            int n = super.receiveEnergy(max, simulate);
            if (n > 0 && !simulate) {
                setChanged();
            }
            return n;
        }

        void set(int n) {
            energy = Math.max(0, Math.min(n, capacity));
        }
    }

    private final Battery battery = new Battery();
    private LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> battery);
    /** Charge rapportée par un Garage démonté, jusqu'à ce que son robot la reprenne. */
    private final Map<ItemKey, Long> carried = new LinkedHashMap<>();

    private Duty duty = Duty.ANY;
    private String nickname = "";
    private final int[] upgrades = new int[GarageUpgradeItem.Kind.values().length];

    public GarageBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.GARAGE_BE.get(), pos, state);
    }

    public int energy() {
        return battery.getEnergyStored();
    }

    public int capacity() {
        return battery.getMaxEnergyStored();
    }

    public void setEnergy(int n) {
        battery.set(n);
        setChanged();
    }

    public Duty duty() {
        return duty;
    }

    public void setDuty(Duty d) {
        duty = d;
        setChanged();
    }

    /** Nom donné par le joueur ; vide tant qu'il n'en a pas. */
    public String nickname() {
        return nickname;
    }

    public void setNickname(String name) {
        nickname = PanelHandlers.nickname(name);
        setChanged();
    }

    public int level(GarageUpgradeItem.Kind kind) {
        return upgrades[kind.ordinal()];
    }

    /** Pose une amélioration de plus ; faux s'il n'y a plus de place. */
    public boolean upgrade(GarageUpgradeItem.Kind kind) {
        if (level(kind) >= GarageUpgradeItem.MAX) {
            return false;
        }
        upgrades[kind.ordinal()]++;
        setChanged();
        return true;
    }

    /** Charge rapportée, que le robot reprend par des mouvements numérotés, comme dans n'importe quel bloc. */
    public Map<ItemKey, Long> carried() {
        return Map.copyOf(carried);
    }

    /** Le robot disparaît avec son Garage : l'entité retirée retient sa charge, le temps que l'objet tombe. */
    public void leaveCargo(Map<ItemKey, Long> cargo) {
        cargo.forEach((k, n) -> carried.merge(k, n, Long::sum));
    }

    public ItemStack asItem() {
        if (level instanceof ServerLevel sl) {
            leaveCargo(WarehouseService.get(sl.getServer()).takeCargo(storeId()));
        }
        ItemStack s = new ItemStack(getBlockState().getBlock());
        if (!carried.isEmpty() || energy() > 0 || !nickname.isEmpty() || Arrays.stream(upgrades).sum() > 0) {
            CompoundTag t = new CompoundTag();
            saveContent(t);
            t.remove("Duty"); // les rails d'ici n'existent pas là-bas
            s.getOrCreateTag().put("BlockEntityTag", t);
        }
        return s;
    }

    @Override
    public long takeable(ItemKey key) {
        return carried.getOrDefault(key, 0L);
    }

    @Override
    public long room(ItemKey key, long wanted) {
        return 0;
    }

    @Override
    public long move(ItemKey key, long delta) {
        long before = carried.getOrDefault(key, 0L), after = Math.max(0, before + delta);
        if (after == 0) {
            carried.remove(key);
        } else {
            carried.put(key, after);
        }
        return Math.abs(before + delta - after);
    }

    @Override
    public long undo(ItemKey key, long delta) {
        return move(key, -delta);
    }

    @Override
    protected void saveClient(CompoundTag tag) {}

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.putInt("Energy", energy());
        ListTag l = new ListTag();
        carried.forEach((k, n) -> l.add(k.save(n)));
        tag.put("Cargo", l);
        tag.put("Duty", duty.save());
        tag.putString("Nickname", nickname);
        tag.putIntArray("Upgrades", upgrades);
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        battery.set(tag.getInt("Energy"));
        duty = Duty.load(tag.getCompound("Duty"));
        nickname = PanelHandlers.nickname(tag.getString("Nickname"));
        int[] u = tag.getIntArray("Upgrades");
        for (int i = 0; i < upgrades.length; i++) {
            upgrades[i] = i < u.length ? Math.max(0, Math.min(GarageUpgradeItem.MAX, u[i])) : 0;
        }
        carried.clear();
        for (Tag t : tag.getList("Cargo", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) t);
            if (k != null) {
                carried.merge(k, ((CompoundTag) t).getLong("Count"), Long::sum);
            }
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        cap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        cap = LazyOptional.of(() -> battery);
    }
}
