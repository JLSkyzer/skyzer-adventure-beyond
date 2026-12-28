package fr.eriniumgroup.skyzer.essentials.report;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Signalements des joueurs, gardés jusqu'à ce que le staff les ferme. */
public final class ReportService extends SavedData {

    /** Signalements ouverts par joueur, au plus. */
    public static final int MAX_OPEN = 5;

    public record Report(int number, UUID author, String authorName, String text, String place, long at) {}

    private final List<Report> open = new ArrayList<>();
    private int last;

    public static ReportService get(MinecraftServer server) {
        return SkyzerData.get(server, "essentials_reports", ReportService::load, ReportService::new);
    }

    public List<Report> open() {
        return List.copyOf(open);
    }

    public long openBy(UUID author) {
        return open.stream().filter(r -> r.author().equals(author)).count();
    }

    public Report add(UUID author, String name, String text, String place) {
        Report r = new Report(++last, author, name, text, place, System.currentTimeMillis());
        open.add(r);
        setDirty();
        return r;
    }

    public Optional<Report> close(int number) {
        Optional<Report> r = open.stream().filter(x -> x.number() == number).findFirst();
        r.ifPresent(x -> {
            open.remove(x);
            setDirty();
        });
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("last", last);
        ListTag l = new ListTag();
        for (Report r : open) {
            CompoundTag c = new CompoundTag();
            c.putInt("number", r.number());
            c.putUUID("author", r.author());
            c.putString("name", r.authorName());
            c.putString("text", r.text());
            c.putString("place", r.place());
            c.putLong("at", r.at());
            l.add(c);
        }
        tag.put("open", l);
        return tag;
    }

    public static ReportService load(CompoundTag tag) {
        ReportService s = new ReportService();
        s.last = tag.getInt("last");
        for (Tag t : tag.getList("open", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            s.open.add(new Report(c.getInt("number"), c.getUUID("author"), c.getString("name"), c.getString("text"), c.getString("place"), c.getLong("at")));
        }
        return s;
    }
}
