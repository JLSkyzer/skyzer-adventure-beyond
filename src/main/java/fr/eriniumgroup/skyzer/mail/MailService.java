package fr.eriniumgroup.skyzer.mail;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.core.text.Texts;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Cœur du Relais postal : courriers par destinataire, en {@link SavedData} (§9.5). Écran, bloc et /mail : plan M6. */
public final class MailService extends SavedData {

    private final Map<UUID, List<Mail>> boxes = new HashMap<>();
    private final Map<UUID, Set<UUID>> read = new HashMap<>();
    private MinecraftServer server;

    public static MailService get(MinecraftServer server) {
        MailService s = SkyzerData.get(server, "mail", MailService::load, MailService::new);
        s.server = server;
        return s;
    }

    public void deliver(UUID to, Mail mail) {
        boxes.computeIfAbsent(to, k -> new ArrayList<>()).add(mail);
        setDirty();
        if (server != null) {
            ServerPlayer p = server.getPlayerList().getPlayer(to);
            if (p != null) {
                p.sendSystemMessage(Texts.tr("mail.received", mail.senderName()));
            }
        }
    }

    /** Copie immuable, plus récent d'abord. */
    public List<Mail> inbox(UUID owner) {
        List<Mail> l = new ArrayList<>(boxes.getOrDefault(owner, List.of()));
        l.sort((a, b) -> Long.compare(b.createdAt(), a.createdAt()));
        return Collections.unmodifiableList(l);
    }

    public Optional<Mail> take(UUID owner, UUID mailId) {
        List<Mail> box = boxes.get(owner);
        if (box == null) {
            return Optional.empty();
        }
        for (int i = 0; i < box.size(); i++) {
            if (box.get(i).id().equals(mailId)) {
                Mail m = box.remove(i);
                Set<UUID> r = read.get(owner);
                if (r != null) {
                    r.remove(mailId);
                }
                setDirty();
                return Optional.of(m);
            }
        }
        return Optional.empty();
    }

    public int unread(UUID owner) {
        Set<UUID> r = read.getOrDefault(owner, Set.of());
        int n = 0;
        for (Mail m : boxes.getOrDefault(owner, List.of())) {
            if (!r.contains(m.id())) {
                n++;
            }
        }
        return n;
    }

    public void markRead(UUID owner, UUID mailId) {
        if (boxes.getOrDefault(owner, List.of()).stream().anyMatch(m -> m.id().equals(mailId))
                && read.computeIfAbsent(owner, k -> new HashSet<>()).add(mailId)) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag owners = new ListTag();
        for (Map.Entry<UUID, List<Mail>> e : boxes.entrySet()) {
            CompoundTag o = new CompoundTag();
            o.putUUID("Owner", e.getKey());
            ListTag mails = new ListTag();
            e.getValue().forEach(m -> mails.add(m.toTag()));
            o.put("Mails", mails);
            ListTag rd = new ListTag();
            for (UUID id : read.getOrDefault(e.getKey(), Set.of())) {
                CompoundTag c = new CompoundTag();
                c.putUUID("Id", id);
                rd.add(c);
            }
            o.put("Read", rd);
            owners.add(o);
        }
        tag.put("Boxes", owners);
        return tag;
    }

    public static MailService load(CompoundTag tag) {
        MailService s = new MailService();
        ListTag owners = tag.getList("Boxes", Tag.TAG_COMPOUND);
        for (int i = 0; i < owners.size(); i++) {
            CompoundTag o = owners.getCompound(i);
            UUID owner = o.getUUID("Owner");
            List<Mail> box = new ArrayList<>();
            ListTag mails = o.getList("Mails", Tag.TAG_COMPOUND);
            for (int j = 0; j < mails.size(); j++) {
                box.add(Mail.fromTag(mails.getCompound(j)));
            }
            s.boxes.put(owner, box);
            Set<UUID> rd = new HashSet<>();
            ListTag rl = o.getList("Read", Tag.TAG_COMPOUND);
            for (int j = 0; j < rl.size(); j++) {
                rd.add(rl.getCompound(j).getUUID("Id"));
            }
            s.read.put(owner, rd);
        }
        return s;
    }
}
