package fr.eriniumgroup.skyzer.mail;

import fr.eriniumgroup.skyzer.core.persistence.SkyzerData;
import fr.eriniumgroup.skyzer.mail.relay.MailboxPolicy;
import fr.eriniumgroup.skyzer.mail.relay.PostalConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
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

    public static MailService get(MinecraftServer server) {
        return SkyzerData.get(server, "mail", MailService::load, MailService::new);
    }

    /**
     * Toujours accepté. Au-delà de la capacité, les avis lus sans contenu les plus anciens sont retirés. L'avis en jeu
     * est donné par {@code mail.relay.MailNotifier}.
     */
    public void deliver(UUID to, Mail mail) {
        boxes.computeIfAbsent(to, k -> new ArrayList<>()).add(mail);
        for (UUID id : MailboxPolicy.pruneForCapacity(entries(to), PostalConfig.capacity())) {
            take(to, id);
        }
        setDirty();
    }

    private List<MailboxPolicy.Entry> entries(UUID owner) {
        Set<UUID> r = read.getOrDefault(owner, Set.of());
        List<MailboxPolicy.Entry> out = new ArrayList<>();
        for (Mail m : boxes.getOrDefault(owner, List.of())) {
            out.add(new MailboxPolicy.Entry(m.id(), m.kind(), !m.items().isEmpty() || m.cents() > 0, r.contains(m.id()),
                    m.createdAt()));
        }
        return out;
    }

    /** Vrai si un message de joueur peut encore entrer dans cette boîte. */
    public boolean canAcceptMessage(UUID owner) {
        return MailboxPolicy.acceptsPlayerMessage(entries(owner), PostalConfig.capacity());
    }

    /** Le courrier, sans le retirer. Ses piles ne doivent pas être modifiées : les copier. */
    public Optional<Mail> get(UUID owner, UUID mailId) {
        return boxes.getOrDefault(owner, List.of()).stream().filter(m -> m.id().equals(mailId)).findFirst();
    }

    public boolean isRead(UUID owner, UUID mailId) {
        return read.getOrDefault(owner, Set.of()).contains(mailId);
    }

    private void replace(UUID owner, Mail old, List<ItemStack> items, long cents) {
        List<Mail> box = boxes.get(owner);
        box.set(box.indexOf(old), new Mail(old.id(), old.createdAt(), old.kind(), old.senderName(), old.subject(),
                old.body(), items, cents));
        setDirty();
    }

    /**
     * Retire jusqu'à {@code maxCount} objets de la pile {@code index}. Un courrier lu qui ne contient plus rien est
     * supprimé. L'appelant remet les objets dans le même appel.
     */
    public ItemStack takeItem(UUID owner, UUID mailId, int index, int maxCount) {
        Mail m = get(owner, mailId).orElse(null);
        if (m == null || index < 0 || index >= m.items().size() || maxCount <= 0) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> items = new ArrayList<>();
        m.items().forEach(i -> items.add(i.copy()));
        ItemStack out = items.get(index).split(maxCount);
        items.removeIf(ItemStack::isEmpty);
        replace(owner, m, items, m.cents());
        if (items.isEmpty() && m.cents() == 0 && isRead(owner, mailId)) {
            take(owner, mailId);
        }
        return out;
    }

    /**
     * Ajoute des objets à un courrier encore présent, en complétant les piles identiques, et le remet en non lu.
     * Faux s'il n'existe plus : l'appelant en crée alors un autre.
     */
    public boolean appendItems(UUID owner, UUID mailId, List<ItemStack> added) {
        Mail m = get(owner, mailId).orElse(null);
        if (m == null) {
            return false;
        }
        List<ItemStack> items = new ArrayList<>();
        m.items().forEach(i -> items.add(i.copy()));
        for (ItemStack s : added) {
            ItemStack rest = s.copy();
            for (ItemStack into : items) {
                if (ItemStack.isSameItemSameTags(into, rest)) {
                    int n = Math.max(0, Math.min(rest.getCount(), into.getMaxStackSize() - into.getCount()));
                    into.grow(n);
                    rest.shrink(n);
                }
            }
            if (!rest.isEmpty()) {
                items.add(rest);
            }
        }
        replace(owner, m, items, m.cents());
        Set<UUID> r = read.get(owner);
        if (r != null) {
            r.remove(mailId);
        }
        return true;
    }

    /** Rend l'argent joint et le remet à zéro. L'appelant crédite dans le même appel. */
    public long takeCents(UUID owner, UUID mailId) {
        Mail m = get(owner, mailId).orElse(null);
        if (m == null || m.cents() <= 0) {
            return 0;
        }
        replace(owner, m, m.items(), 0);
        return m.cents();
    }

    /** Refusé tant qu'il reste des objets ou de l'argent : rien ne disparaît sans action du joueur (§9.5). */
    public boolean delete(UUID owner, UUID mailId) {
        Mail m = get(owner, mailId).orElse(null);
        if (m == null || !m.items().isEmpty() || m.cents() > 0) {
            return false;
        }
        return take(owner, mailId).isPresent();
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

    /** Messages non lus de cet expéditeur dans cette boîte. */
    public long unreadMessagesFrom(UUID owner, String senderName) {
        Set<UUID> r = read.getOrDefault(owner, Set.of());
        return boxes.getOrDefault(owner, List.of()).stream().filter(m -> m.kind() == MailKind.MESSAGE
                && m.senderName().equals(senderName) && !r.contains(m.id())).count();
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
