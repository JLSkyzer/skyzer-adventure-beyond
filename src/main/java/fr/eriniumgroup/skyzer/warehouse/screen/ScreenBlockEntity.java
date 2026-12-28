package fr.eriniumgroup.skyzer.warehouse.screen;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseBlock;
import fr.eriniumgroup.skyzer.warehouse.net.WarehouseNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Un morceau d'écran mural. Le bloc en bas à gauche porte les réglages de l'écran entier. */
public final class ScreenBlockEntity extends WarehouseNode {

    public enum Mode {
        STOCK, ORDERS, PLAN;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Un écran démesuré n'est pas relu en entier à chaque bloc posé. */
    private static final int REACH = 225;
    private static final int MAX_PINS = 60;

    /** Place dans l'écran entier, et taille de celui-ci. */
    private int right, up, width = 1, height = 1;
    private Mode mode = Mode.STOCK;
    private int floor;
    /** Objets choisis ; vide : les plus nombreux. */
    private final Set<ItemKey> pins = new LinkedHashSet<>();

    public ScreenBlockEntity(BlockPos pos, BlockState state) {
        super(WarehouseContent.SCREEN_BE.get(), pos, state);
    }

    // --- écran entier ---

    public Direction front() {
        return getBlockState().getValue(WarehouseBlock.FACING);
    }

    /** La droite de qui regarde l'écran. */
    public static Direction rightOf(Direction front) {
        return front.getCounterClockWise();
    }

    public boolean master() {
        return right == 0 && up == 0;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** Le bloc qui porte les réglages ; {@code null} s'il n'est pas chargé. */
    @Nullable
    public ScreenBlockEntity whole() {
        BlockPos p = getBlockPos().relative(rightOf(front()), -right).below(up);
        return level != null && level.isLoaded(p) && level.getBlockEntity(p) instanceof ScreenBlockEntity s && s.master() && s.front() == front() ? s : null;
    }

    private static Walls.Tile tile(BlockPos p, Direction front) {
        Direction r = rightOf(front);
        return new Walls.Tile(p.getX() * r.getStepX() + p.getZ() * r.getStepZ(), p.getY());
    }

    @Nullable
    private static ScreenBlockEntity at(Level level, BlockPos p, Direction front) {
        return level.isLoaded(p) && level.getBlockEntity(p) instanceof ScreenBlockEntity s && !s.isRemoved() && s.front() == front ? s : null;
    }

    /** Un écran est arrivé ou parti ici : ceux qui se touchent se partagent à nouveau. */
    static void regroup(Level level, BlockPos from, Direction front) {
        Map<Walls.Tile, ScreenBlockEntity> all = new HashMap<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(from));
        Set<BlockPos> seen = new HashSet<>(open);
        Direction r = rightOf(front);
        while (!open.isEmpty() && all.size() < REACH) {
            BlockPos p = open.poll();
            ScreenBlockEntity s = at(level, p, front);
            if (s != null) {
                all.put(tile(p, front), s);
            } else if (!p.equals(from)) {
                continue;
            }
            for (Direction d : new Direction[] {r, r.getOpposite(), Direction.UP, Direction.DOWN}) {
                if (seen.add(p.relative(d))) {
                    open.add(p.relative(d));
                }
            }
        }
        for (Walls.Rect rect : Walls.split(all.keySet())) {
            List<ScreenBlockEntity> in = new ArrayList<>();
            all.forEach((t, s) -> {
                if (rect.has(t)) {
                    in.add(s);
                }
            });
            // les réglages du plus grand écran d'avant sont gardés
            ScreenBlockEntity old = in.stream().filter(ScreenBlockEntity::master).max(Comparator.comparingInt(s -> s.width * s.height)).orElse(in.get(0));
            CompoundTag set = old.settings();
            all.forEach((t, s) -> {
                if (rect.has(t)) {
                    s.place(t.u() - rect.u(), t.v() - rect.v(), rect.w(), rect.h(), set);
                }
            });
        }
    }

    private void place(int right, int up, int width, int height, CompoundTag set) {
        boolean same = this.right == right && this.up == up && this.width == width && this.height == height;
        this.right = right;
        this.up = up;
        this.width = width;
        this.height = height;
        settings(set);
        setChanged();
        if (!same) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // --- réglages ---

    public Mode mode() {
        return mode;
    }

    public int floor() {
        return floor;
    }

    public Set<ItemKey> pins() {
        return pins;
    }

    public void next() {
        mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
        setChanged();
    }

    public void nextFloor() {
        floor++;
        setChanged();
    }

    /** Ajoute ou retire un objet choisi. @return vrai s'il est affiché maintenant */
    public boolean pin(ItemKey key) {
        boolean on = !pins.remove(key) && pins.size() < MAX_PINS && pins.add(key);
        setChanged();
        return on;
    }

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putByte("Mode", (byte) mode.ordinal());
        t.putInt("Floor", floor);
        ListTag l = new ListTag();
        pins.forEach(k -> l.add(k.save(1)));
        t.put("Pins", l);
        return t;
    }

    private void settings(CompoundTag t) {
        mode = Mode.values()[Math.floorMod(t.getByte("Mode"), Mode.values().length)];
        floor = Math.max(0, t.getInt("Floor"));
        pins.clear();
        for (Tag x : t.getList("Pins", Tag.TAG_COMPOUND)) {
            ItemKey k = ItemKey.load((CompoundTag) x);
            if (k != null) {
                pins.add(k);
            }
        }
    }

    @Override
    protected void saveContent(CompoundTag tag) {
        tag.put("Settings", settings());
        saveClient(tag);
    }

    @Override
    protected void saveClient(CompoundTag tag) {
        tag.putIntArray("Screen", new int[] {right, up, width, height});
    }

    @Override
    protected void loadContent(CompoundTag tag) {
        int[] s = tag.getIntArray("Screen");
        if (s.length == 4 && s[2] >= 1 && s[2] <= Walls.WIDTH && s[3] >= 1 && s[3] <= Walls.HEIGHT) {
            right = s[0];
            up = s[1];
            width = s[2];
            height = s[3];
        }
        if (tag.contains("Settings")) {
            settings(tag.getCompound("Settings"));
        }
    }
}
