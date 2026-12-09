package fr.eriniumgroup.skyzer.spawn.block;

import fr.eriniumgroup.skyzer.essentials.kit.Kit;
import fr.eriniumgroup.skyzer.essentials.kit.KitService;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Icônes des trois premiers kits (par ordre), synchronisées avec le client pour l'affichage tournant. */
public final class PresentoirKitsBlockEntity extends OwnedBlockEntity {

    public static final int SHOWN = 3;
    private final List<ItemStack> icons = new ArrayList<>();
    private long lastSync = Long.MIN_VALUE;

    public PresentoirKitsBlockEntity(BlockPos pos, BlockState state) {
        super(SpawnBlocks.PRESENTOIR_BE.get(), pos, state);
    }

    public List<ItemStack> icons() {
        return icons;
    }

    /** Recalcule les icônes au plus une fois par minute de jeu et prévient les clients si elles changent. */
    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, PresentoirKitsBlockEntity be) {
        long now = level.getGameTime();
        if (be.lastSync != Long.MIN_VALUE && now - be.lastSync < 1200) {
            return;
        }
        be.lastSync = now;
        List<ItemStack> fresh = new ArrayList<>();
        KitService.all().stream().sorted(Comparator.comparingInt(Kit::order)).limit(SHOWN).forEach(k -> fresh.add(k.icon().copy()));
        boolean same = fresh.size() == be.icons.size();
        for (int i = 0; same && i < fresh.size(); i++) {
            same = ItemStack.matches(fresh.get(i), be.icons.get(i));
        }
        if (!same) {
            be.icons.clear();
            be.icons.addAll(fresh);
            be.setChanged();
            level.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    private ListTag iconsTag() {
        ListTag list = new ListTag();
        for (ItemStack s : icons) {
            list.add(s.save(new CompoundTag()));
        }
        return list;
    }

    private void readIcons(CompoundTag tag) {
        icons.clear();
        for (Tag t : tag.getList("Icons", Tag.TAG_COMPOUND)) {
            icons.add(ItemStack.of((CompoundTag) t));
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.put("Icons", iconsTag());
        return t;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        readIcons(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readIcons(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Icons", iconsTag());
    }
}
