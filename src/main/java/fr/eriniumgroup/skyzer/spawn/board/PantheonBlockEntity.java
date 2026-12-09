package fr.eriniumgroup.skyzer.spawn.board;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maître du Panthéon : instantané des 5 premiers de chaque classement, rafraîchi au plus toutes les 60 s quand un joueur est proche. */
public final class PantheonBlockEntity extends OwnedBlockEntity {

    public static final int TOP = 5;
    public static final long REFRESH_MILLIS = 60_000;
    private static final int RANGE = 48;

    /** Ligne affichable : nom et valeur déjà mise en forme (le client ne reçoit jamais d'UUID). */
    public record Line(String name, String valueText) {}

    private final Map<String, List<Line>> boards = new LinkedHashMap<>();
    private long lastRefreshMillis = Long.MIN_VALUE;

    public PantheonBlockEntity(BlockPos pos, BlockState state) {
        super(SpawnBlocks.PANTHEON_BE.get(), pos, state);
    }

    public Map<String, List<Line>> boards() {
        return boards;
    }

    /** Recalcule si le dernier calcul date de {@link #REFRESH_MILLIS} ou plus ; renvoie vrai s'il y a eu un calcul. */
    public boolean refreshIfDue(MinecraftServer server, long nowMillis) {
        if (lastRefreshMillis != Long.MIN_VALUE && nowMillis - lastRefreshMillis < REFRESH_MILLIS) {
            return false;
        }
        lastRefreshMillis = nowMillis;
        boards.clear();
        for (String id : Leaderboards.ids()) {
            List<Line> lines = new ArrayList<>();
            var format = Leaderboards.format(id);
            for (LeaderboardEntry e : Leaderboards.topVisible(server, id, TOP)) {
                lines.add(new Line(e.name(), Leaderboards.valueText(format, e.value(), ZoneId.systemDefault())));
            }
            boards.put(id, lines);
        }
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PantheonBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || sl.getGameTime() % 20 != 0 || sl.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, RANGE, false) == null) {
            return;
        }
        be.refreshIfDue(sl.getServer(), System.currentTimeMillis());
    }

    private CompoundTag boardsTag() {
        CompoundTag all = new CompoundTag();
        boards.forEach((id, lines) -> {
            ListTag list = new ListTag();
            for (Line l : lines) {
                CompoundTag t = new CompoundTag();
                t.putString("N", l.name());
                t.putString("V", l.valueText());
                list.add(t);
            }
            all.put(id, list);
        });
        return all;
    }

    private void readBoards(CompoundTag all) {
        boards.clear();
        for (String id : all.getAllKeys()) {
            List<Line> lines = new ArrayList<>();
            for (Tag t : all.getList(id, Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                lines.add(new Line(c.getString("N"), c.getString("V")));
            }
            boards.put(id, lines);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag t = super.getUpdateTag();
        t.put("Boards", boardsTag());
        return t;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        super.handleUpdateTag(tag);
        readBoards(tag.getCompound("Boards"));
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readBoards(tag.getCompound("Boards"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Boards", boardsTag());
    }
}
