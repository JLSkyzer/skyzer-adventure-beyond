package fr.eriniumgroup.skyzer.warehouse;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Objects;

/** Un type d'objet : même objet, mêmes données. Clé des racks, des soutes et des demandes. */
public final class ItemKey {

    private final ItemStack template;
    private final int hash;
    /** Calculés une fois, quand on en a besoin. */
    private String token;
    private ItemKey face;

    private ItemKey(ItemStack one) {
        this.template = one;
        this.hash = Objects.hash(one.getItem(), one.getTag());
    }

    /** @throws IllegalArgumentException pour une pile vide */
    public static ItemKey of(ItemStack stack) {
        if (stack.isEmpty()) {
            throw new IllegalArgumentException("empty stack");
        }
        return new ItemKey(stack.copyWithCount(1));
    }

    /** Nouvelle pile de ce type ; {@code n} est ramené à une pile. */
    public ItemStack stack(long n) {
        return template.copyWithCount((int) Math.min(n, maxStack()));
    }

    public boolean matches(ItemStack stack) {
        return ItemStack.isSameItemSameTags(template, stack) && template.areCapsCompatible(stack);
    }

    public net.minecraft.world.item.Item item() {
        return template.getItem();
    }

    /** Données de l'objet : ne pas les modifier sans les copier. */
    @javax.annotation.Nullable
    public CompoundTag tag() {
        return template.getTag();
    }

    public int maxStack() {
        return template.getMaxStackSize();
    }

    /** Jeton stable donné aux pages : il désigne un type sans exposer ses données. */
    public String token() {
        return token != null ? token : (token = ForgeRegistries.ITEMS.getKey(template.getItem()) + (template.hasTag() ? "#" + Integer.toHexString(template.getTag().hashCode()) : ""));
    }

    /** Taille, en octets, d'une donnée qu'un écran n'a pas à recevoir, et de tout ce qu'il reçoit au plus. */
    private static final int HEAVY = 512, HEAVIEST = 2048;

    /** De quoi le dessiner et le nommer : le même objet, sans ce qu'il contient. */
    public ItemKey face() {
        if (face == null) {
            CompoundTag full = template.getTag();
            ItemStack light = new ItemStack(template.getItem());
            if (full != null) {
                CompoundTag t = new CompoundTag();
                for (String k : full.getAllKeys()) {
                    if (full.get(k).sizeInBytes() <= HEAVY && t.sizeInBytes() <= HEAVIEST) {
                        t.put(k, full.get(k).copy());
                    }
                }
                light.setTag(t.isEmpty() ? null : t);
            }
            face = of(light);
        }
        return face;
    }

    public CompoundTag save(long count) {
        CompoundTag t = new CompoundTag();
        t.put("Item", template.save(new CompoundTag()));
        t.putLong("Count", count);
        return t;
    }

    /** {@code null} si l'objet n'existe plus (mod retiré). */
    @javax.annotation.Nullable
    public static ItemKey load(CompoundTag t) {
        ItemStack s = ItemStack.of(t.getCompound("Item"));
        return s.isEmpty() ? null : of(s);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || o instanceof ItemKey k && hash == k.hash && matches(k.template);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return token();
    }
}
