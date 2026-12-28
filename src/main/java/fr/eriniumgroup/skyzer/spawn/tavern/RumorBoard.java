package fr.eriniumgroup.skyzer.spawn.tavern;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Rumeurs du jour : tirées une fois par jour (minuit, fuseau du serveur), 6 au plus par joueur, indices précis révélés joueur par joueur. */
public final class RumorBoard extends SavedData {

    public static final int MAX_RUMORS = 6;
    /** Jour courant ; remplaçable par les tests pour simuler minuit. */
    public static Supplier<String> day = () -> LocalDate.now().toString();

    private String currentDay = "";
    /** Dernier Tableau consulté : les rumeurs du lendemain se préparent sans attendre un visiteur. */
    @Nullable private BlockPos board;
    @Nullable private ResourceKey<Level> boardDim;
    private final List<Rumor> rumors = new ArrayList<>();
    private final Map<UUID, Set<Integer>> bought = new HashMap<>();

    public static RumorBoard get(MinecraftServer server) {
        return SkyzerData.get(server, "skyzer_beyond_rumors", RumorBoard::load, RumorBoard::new);
    }

    /** Renouvelle les rumeurs si le jour a changé ; tant qu'une source cherche encore, celles de la veille restent. */
    public void ensureToday(ServerLevel level, BlockPos boardPos) {
        String today = day.get();
        if (today.equals(currentDay)) {
            return;
        }
        if (!boardPos.equals(board) || !level.dimension().equals(boardDim)) {
            board = boardPos.immutable();
            boardDim = level.dimension();
            setDirty();
        }
        boolean ready = true;
        for (RumorSource s : RumorSources.all()) {
            ready &= s.ready(level, boardPos);
        }
        if (!ready) {
            return;
        }
        currentDay = today;
        rumors.clear();
        bought.clear();
        // les lieux d'une même source tiennent ensemble : chaque joueur n'en lit qu'un
        List<List<Rumor>> all = new ArrayList<>();
        var random = net.minecraft.util.RandomSource.create(today.hashCode() * 31L + level.getSeed());
        for (RumorSource s : RumorSources.all()) {
            try {
                List<Rumor> places = new ArrayList<>();
                for (Rumor r : s.rumors(level, boardPos, random)) {
                    if (r.place().isEmpty()) {
                        all.add(List.of(r));
                    } else {
                        places.add(r);
                    }
                }
                if (!places.isEmpty()) {
                    all.add(places);
                }
            } catch (RuntimeException e) {
                fr.eriniumgroup.skyzer.SkyzerBeyond.LOGGER.error("[skyzer_beyond] rumour source {} failed", s.id(), e);
            }
        }
        java.util.Collections.shuffle(all, new java.util.Random(random.nextLong()));
        all.subList(0, Math.min(MAX_RUMORS, all.size())).forEach(rumors::addAll);
        setDirty();
    }

    /** Prépare les rumeurs du jour en avance ; vrai quand elles viennent de changer. */
    boolean prepare(MinecraftServer server) {
        ServerLevel level = board == null || boardDim == null || day.get().equals(currentDay) ? null : server.getLevel(boardDim);
        if (level == null) {
            return false;
        }
        ensureToday(level, board);
        return day.get().equals(currentDay);
    }

    public String day() {
        return currentDay;
    }

    public List<Rumor> rumors() {
        return List.copyOf(rumors);
    }

    /** Les rumeurs que ce joueur lit : d'une source qui parle de lieux, le premier qu'il ne connaît pas. */
    public Set<Integer> visibleTo(ServerPlayer player) {
        Set<Integer> out = new LinkedHashSet<>();
        Set<String> told = new HashSet<>();
        for (int i = 0; i < rumors.size(); i++) {
            Rumor r = rumors.get(i);
            if (r.place().isEmpty()) {
                out.add(i);
            } else if (!told.contains(r.sourceId())
                    && RumorSources.all().stream().noneMatch(s -> s.id().equals(r.sourceId()) && s.known(player, r.place()))) {
                told.add(r.sourceId());
                out.add(i);
            }
        }
        return out;
    }

    public boolean isRevealed(UUID player, int index) {
        return bought.getOrDefault(player, Set.of()).contains(index);
    }

    public void reveal(UUID player, int index) {
        bought.computeIfAbsent(player, k -> new HashSet<>()).add(index);
        setDirty();
    }

    @Nullable
    public Rumor rumor(int index) {
        return index >= 0 && index < rumors.size() ? rumors.get(index) : null;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putString("Day", currentDay);
        if (board != null && boardDim != null) {
            tag.putLong("Board", board.asLong());
            tag.putString("BoardDim", boardDim.location().toString());
        }
        ListTag list = new ListTag();
        for (Rumor r : rumors) {
            CompoundTag t = new CompoundTag();
            t.putString("Source", r.sourceId());
            t.putString("Vague", Component.Serializer.toJson(r.vague()));
            if (r.precise() != null) {
                t.putString("Precise", Component.Serializer.toJson(r.precise()));
            }
            t.putLong("Cost", r.preciseCostCents());
            CompoundTag langs = new CompoundTag();
            r.byLang().forEach(langs::putString);
            t.put("Langs", langs);
            t.putString("Place", r.place());
            list.add(t);
        }
        tag.put("Rumors", list);
        CompoundTag b = new CompoundTag();
        bought.forEach((uuid, set) -> {
            ListTag l = new ListTag();
            set.forEach(i -> l.add(net.minecraft.nbt.IntTag.valueOf(i)));
            b.put(uuid.toString(), l);
        });
        tag.put("Bought", b);
        return tag;
    }

    static RumorBoard load(CompoundTag tag) {
        RumorBoard r = new RumorBoard();
        r.currentDay = tag.getString("Day");
        ResourceLocation dim = tag.contains("Board") ? ResourceLocation.tryParse(tag.getString("BoardDim")) : null;
        if (dim != null) {
            r.board = BlockPos.of(tag.getLong("Board"));
            r.boardDim = ResourceKey.create(Registries.DIMENSION, dim);
        }
        for (Tag t : tag.getList("Rumors", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Component vague = Component.Serializer.fromJson(c.getString("Vague"));
            Component precise = c.contains("Precise") ? Component.Serializer.fromJson(c.getString("Precise")) : null;
            Map<String, String> langs = new HashMap<>();
            CompoundTag lt = c.getCompound("Langs");
            lt.getAllKeys().forEach(k -> langs.put(k, lt.getString(k)));
            r.rumors.add(new Rumor(c.getString("Source"), vague == null ? Component.empty() : vague, precise, c.getLong("Cost"), langs, c.getString("Place")));
        }
        CompoundTag b = tag.getCompound("Bought");
        for (String k : b.getAllKeys()) {
            Set<Integer> set = new HashSet<>();
            for (Tag t : b.getList(k, Tag.TAG_INT)) {
                set.add(((net.minecraft.nbt.IntTag) t).getAsInt());
            }
            r.bought.put(UUID.fromString(k), set);
        }
        return r;
    }

    @SuppressWarnings("unused")
    private static StringTag unused() { return StringTag.valueOf(""); }
}
