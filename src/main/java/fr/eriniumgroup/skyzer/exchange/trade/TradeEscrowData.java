package fr.eriniumgroup.skyzer.exchange.trade;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Garde des objets offerts à un échange : leur seul emplacement tant que l'échange n'est pas conclu. Écrite par la
 * sauvegarde du jeu, jamais de force.
 */
public final class TradeEscrowData extends SavedData {

    public static final int SIZE = 12;

    private final Map<UUID, Map<UUID, NonNullList<ItemStack>>> sessions = new LinkedHashMap<>();

    public static TradeEscrowData get(MinecraftServer server) {
        return SkyzerData.getDoubled(server, "skyzer_beyond_exchange_escrow", TradeEscrowData::load, TradeEscrowData::new, TradeEscrowData::new);
    }

    /** La liste vivante d'un joueur dans une séance, créée au besoin. */
    public NonNullList<ItemStack> items(UUID session, UUID owner) {
        return sessions.computeIfAbsent(session, k -> new LinkedHashMap<>())
                .computeIfAbsent(owner, k -> NonNullList.withSize(SIZE, ItemStack.EMPTY));
    }

    public List<UUID> sessionIds() {
        return new ArrayList<>(sessions.keySet());
    }

    /** Retire une séance et rend ses piles par propriétaire : à livrer dans le même appel. */
    public Map<UUID, List<ItemStack>> remove(UUID session) {
        Map<UUID, List<ItemStack>> out = new LinkedHashMap<>();
        Map<UUID, NonNullList<ItemStack>> s = sessions.remove(session);
        if (s == null) {
            return out;
        }
        s.forEach((owner, list) -> {
            List<ItemStack> stacks = new ArrayList<>();
            for (ItemStack i : list) {
                if (!i.isEmpty()) {
                    stacks.add(i.copy());
                }
            }
            out.put(owner, stacks);
            list.clear(); // un menu resté ouvert ne doit plus rien voir
        });
        setDirty();
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        sessions.forEach((id, owners) -> owners.forEach((owner, items) -> {
            CompoundTag c = new CompoundTag();
            c.putUUID("Session", id);
            c.putUUID("Owner", owner);
            ContainerHelper.saveAllItems(c, items, true);
            list.add(c);
        }));
        tag.put("Escrow", list);
        return tag;
    }

    public static TradeEscrowData load(CompoundTag tag) {
        TradeEscrowData d = new TradeEscrowData();
        for (Tag t : tag.getList("Escrow", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ContainerHelper.loadAllItems(c, d.items(c.getUUID("Session"), c.getUUID("Owner")));
        }
        return d;
    }
}
