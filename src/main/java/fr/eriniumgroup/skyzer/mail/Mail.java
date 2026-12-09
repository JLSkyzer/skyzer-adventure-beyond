package fr.eriniumgroup.skyzer.mail;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Un courrier : texte, objets (copiés), argent en centimes. Aucun objet n'expire (§9.5). */
public record Mail(UUID id, long createdAt, MailKind kind, String senderName, Component subject, String body,
                   List<ItemStack> items, long cents) {

    public Mail {
        if (cents < 0) {
            throw new IllegalArgumentException("montant négatif");
        }
        if (senderName.length() > 64 || body.length() > 4096) {
            throw new IllegalArgumentException("texte trop long");
        }
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack s : items) {
            if (!s.isEmpty()) {
                copy.add(s.copy());
            }
        }
        items = List.copyOf(copy);
    }

    public static Mail create(MailKind kind, String senderName, Component subject, String body, List<ItemStack> items,
                              long cents) {
        return new Mail(UUID.randomUUID(), System.currentTimeMillis(), kind, senderName, subject, body, items, cents);
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putLong("CreatedAt", createdAt);
        t.putString("Kind", kind.name());
        t.putString("Sender", senderName);
        t.putString("Subject", Component.Serializer.toJson(subject));
        t.putString("Body", body);
        t.putLong("Cents", cents);
        ListTag list = new ListTag();
        for (ItemStack s : items) {
            list.add(s.save(new CompoundTag()));
        }
        t.put("Items", list);
        return t;
    }

    public static Mail fromTag(CompoundTag t) {
        List<ItemStack> items = new ArrayList<>();
        ListTag list = t.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            items.add(ItemStack.of(list.getCompound(i)));
        }
        Component subject = Component.Serializer.fromJson(t.getString("Subject"));
        return new Mail(t.getUUID("Id"), t.getLong("CreatedAt"), MailKind.valueOf(t.getString("Kind")),
                t.getString("Sender"), subject == null ? Component.empty() : subject, t.getString("Body"), items,
                t.getLong("Cents"));
    }
}
