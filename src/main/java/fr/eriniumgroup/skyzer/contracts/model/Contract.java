package fr.eriniumgroup.skyzer.contracts.model;

import com.mojang.serialization.JsonOps;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.Set;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Un Contrat d'un joueur. Les récompenses sont figées au tirage (une relecture de config ne les change pas). */
public final class Contract {

    public final UUID id;
    public final String category;
    /** Rang de l'emplacement dans sa catégorie et sa période. */
    public final int slot;
    public final ContractPeriod period;
    public final long periodKey;
    public final SkyzerOrder order;
    public final ContractType type;
    public final TargetKind kind;
    public final String target;
    public final long required;
    public final Difficulty difficulty;
    public final boolean boss;
    public final int act;
    /** Ce qui compte pour une récolte ; vide pour un Contrat tiré avant que ce soit retenu. */
    public final Set<HarvestWay> ways;
    public final List<Reward> rewards;
    public long progress;
    public boolean completed;

    public Contract(UUID id, String category, int slot, ContractDraft d, long periodKey, List<Reward> rewards) {
        this(id, category, slot, d.period(), periodKey, d.order(), d.type(), d.kind(), d.target(), d.required(),
                d.difficulty(), d.boss(), d.act(), d.ways(), rewards);
    }

    private Contract(UUID id, String category, int slot, ContractPeriod period, long periodKey, SkyzerOrder order,
                     ContractType type, TargetKind kind, String target, long required, Difficulty difficulty,
                     boolean boss, int act, Set<HarvestWay> ways, List<Reward> rewards) {
        this.id = id;
        this.category = category;
        this.slot = slot;
        this.period = period;
        this.periodKey = periodKey;
        this.order = order;
        this.type = type;
        this.kind = kind;
        this.target = target;
        this.required = required;
        this.difficulty = difficulty;
        this.boss = boss;
        this.act = act;
        this.ways = Set.copyOf(ways);
        this.rewards = List.copyOf(rewards);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putString("Category", category);
        t.putInt("Slot", slot);
        t.putString("Period", period.name());
        t.putLong("PeriodKey", periodKey);
        t.putString("Order", order.id());
        t.putString("Type", type.name());
        t.putString("Kind", kind.name());
        t.putString("Target", target);
        t.putLong("Required", required);
        t.putString("Difficulty", difficulty.name());
        t.putBoolean("Boss", boss);
        t.putInt("Act", act);
        t.putString("Ways", HarvestWay.encode(ways));
        t.putLong("Progress", progress);
        t.putBoolean("Completed", completed);
        ListTag list = new ListTag();
        for (Reward r : rewards) {
            // en texte JSON : le type exact des nombres est conservé à la relecture
            Reward.CODEC.encodeStart(JsonOps.INSTANCE, r)
                    .resultOrPartial(e -> SkyzerBeyond.LOGGER.error("[Contracts] reward not saved: {}", e))
                    .ifPresent(j -> list.add(StringTag.valueOf(j.toString())));
        }
        t.put("Rewards", list);
        return t;
    }

    /** Null si l'entrée est illisible (elle est alors abandonnée, avec une trace). */
    @Nullable
    public static Contract load(CompoundTag t) {
        try {
            List<Reward> rewards = new ArrayList<>();
            for (Tag e : t.getList("Rewards", Tag.TAG_STRING)) {
                Reward.CODEC.parse(JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(e.getAsString()))
                        .resultOrPartial(m -> SkyzerBeyond.LOGGER.warn("[Contracts] unreadable reward: {}", m))
                        .ifPresent(rewards::add);
            }
            Contract c = new Contract(t.getUUID("Id"), t.getString("Category"), t.getInt("Slot"),
                    ContractPeriod.valueOf(t.getString("Period")), t.getLong("PeriodKey"),
                    SkyzerOrder.byId(t.getString("Order")).orElseThrow(), ContractType.valueOf(t.getString("Type")),
                    TargetKind.valueOf(t.getString("Kind")), t.getString("Target"), t.getLong("Required"),
                    Difficulty.valueOf(t.getString("Difficulty")), t.getBoolean("Boss"), t.getInt("Act"),
                    HarvestWay.decode(t.getString("Ways")), rewards);
            c.progress = t.getLong("Progress");
            c.completed = t.getBoolean("Completed");
            return c;
        } catch (RuntimeException e) {
            SkyzerBeyond.LOGGER.warn("[Contracts] unreadable contract ignored: {}", e.toString());
            return null;
        }
    }
}
