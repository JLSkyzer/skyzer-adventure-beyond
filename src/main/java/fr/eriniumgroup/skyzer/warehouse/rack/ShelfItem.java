package fr.eriniumgroup.skyzer.warehouse.rack;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Rack, Casier ou compacteur en main. Plein, il montre son contenu, ne s'empile pas et n'entre pas dans une boîte de Shulker. */
public final class ShelfItem extends BlockItem {

    /** Lignes de contenu au plus dans l'infobulle. */
    private static final int LINES = 6;
    /** Poids au-delà duquel un contenu n'est plus envoyé en entier, en octets. */
    private static final int SHARED = 32 * 1024;

    private final ShelfBlock shelf;

    public ShelfItem(ShelfBlock block, Properties p) {
        super(block, p);
        this.shelf = block;
    }

    public static RackTier tier(ItemStack stack) {
        CompoundTag t = stack.getTagElement("BlockStateTag");
        String id = t == null ? "" : t.getString(SpecialShelfBlock.TIER.getName());
        return SpecialShelfBlock.TIER.getValue(id).orElseGet(() -> stack.getItem() instanceof ShelfItem i ? i.shelf.tier(i.shelf.defaultBlockState()) : RackTier.BASE);
    }

    public static boolean hasContent(ItemStack stack) {
        return stack.getItem() instanceof ShelfItem && stack.getTagElement("BlockEntityTag") != null;
    }

    @Override
    public Component getName(ItemStack stack) {
        RackTier t = tier(stack);
        return shelf instanceof SpecialShelfBlock && t != RackTier.BASE
                ? Texts.tr("warehouse.tier.name", super.getName(stack), Texts.tr("warehouse.tier." + t.id())) : super.getName(stack);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return hasContent(stack) ? 1 : super.getMaxStackSize(stack);
    }

    /**
     * Ce que reçoivent les clients. Un Casier plein d'objets à données dépasserait la taille permise à un paquet : au-delà de
     * ce poids, seules partent les lignes de l'infobulle.
     */
    @Nullable
    @Override
    public CompoundTag getShareTag(ItemStack stack) {
        CompoundTag full = stack.getTag();
        if (full == null || !full.contains("BlockEntityTag") || full.sizeInBytes() <= SHARED) {
            return full;
        }
        CompoundTag out = new CompoundTag();
        full.getAllKeys().stream().filter(k -> !k.equals("BlockEntityTag")).forEach(k -> out.put(k, full.get(k).copy()));
        CompoundTag from = full.getCompound("BlockEntityTag"), to = new CompoundTag();
        for (String list : new String[] {"Slots", "Items", "Forms"}) {
            if (from.contains(list)) {
                ListTag short_ = new ListTag();
                from.getList(list, Tag.TAG_COMPOUND).stream().limit(LINES + 1).forEach(t -> short_.add(light((CompoundTag) t)));
                to.put(list, short_);
            }
        }
        to.putLong("Units", from.getLong("Units"));
        out.put("BlockEntityTag", to);
        return out;
    }

    /** Un objet du contenu, réduit à son nom. */
    private static CompoundTag light(CompoundTag entry) {
        ItemKey k = ItemKey.load(entry);
        if (k == null) {
            return new CompoundTag();
        }
        ItemStack bare = new ItemStack(k.item());
        Component name = k.stack(1).getHoverName();
        if (name.getString().length() <= 100 && !name.equals(bare.getHoverName())) {
            bare.setHoverName(name);
        }
        return ItemKey.of(bare).save(entry.getLong("Count"));
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, level, lines, flag);
        lines.add(shelf.capacity(tier(stack)).copy().withStyle(ChatFormatting.GRAY));
        CompoundTag t = stack.getTagElement("BlockEntityTag");
        if (t == null) {
            return;
        }
        ListTag forms = t.getList("Forms", Tag.TAG_COMPOUND);
        if (!forms.isEmpty()) {
            CompoundTag small = forms.getCompound(0);
            line(lines, small, t.getLong("Units"));
            return;
        }
        ListTag content = t.getList(t.contains("Slots") ? "Slots" : "Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(LINES, content.size()); i++) {
            line(lines, content.getCompound(i), content.getCompound(i).getLong("Count"));
        }
        if (content.size() > LINES) {
            lines.add(Component.literal("…").withStyle(ChatFormatting.GOLD));
        }
    }

    private static void line(List<Component> lines, CompoundTag c, long n) {
        ItemKey k = ItemKey.load(c);
        if (k != null && n > 0) {
            lines.add((DropItem.is(k) ? Texts.tr("warehouse.tank.line", DropItem.buckets(n)) : Component.literal(String.format("%,d × ", n))).append(k.stack(1).getHoverName()).withStyle(ChatFormatting.GOLD));
        }
    }
}
