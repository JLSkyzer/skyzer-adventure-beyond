package fr.eriniumgroup.skyzer.warehouse.panel;

import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/** Qui a pris, posé ou fait fabriquer quoi, et quand. Les 300 dernières lignes. */
public final class History {

    static final int MAX = 300;
    /** Des gestes qui se suivent de près ne font qu'une ligne. */
    private static final long TOGETHER = 60_000;

    public enum Act {
        TAKE, PUT, CRAFT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** @param at heure réelle, en millisecondes */
    public record Line(long at, String who, Act act, ItemKey key, long count) {}

    /** La plus récente d'abord. */
    private final Deque<Line> lines = new ArrayDeque<>();

    public void add(long now, String who, Act act, ItemKey key, long n) {
        Line last = lines.peekFirst();
        if (last != null && last.act == act && last.who.equals(who) && last.key.equals(key) && now - last.at < TOGETHER) {
            lines.pollFirst();
            n += last.count;
        }
        lines.addFirst(new Line(now, who, act, key, n));
        if (lines.size() > MAX) {
            lines.pollLast();
        }
    }

    public List<Line> lines() {
        return List.copyOf(lines);
    }

    ListTag save() {
        ListTag l = new ListTag();
        for (Line x : lines) {
            CompoundTag t = x.key.save(x.count);
            t.putLong("At", x.at);
            t.putString("Who", x.who);
            t.putByte("Act", (byte) x.act.ordinal());
            l.add(t);
        }
        return l;
    }

    void load(ListTag l) {
        lines.clear();
        for (Tag x : l) {
            CompoundTag t = (CompoundTag) x;
            ItemKey k = ItemKey.load(t);
            int act = t.getByte("Act");
            if (k != null && act >= 0 && act < Act.values().length && lines.size() < MAX) {
                lines.addLast(new Line(t.getLong("At"), t.getString("Who"), Act.values()[act], k, t.getLong("Count")));
            }
        }
    }
}
