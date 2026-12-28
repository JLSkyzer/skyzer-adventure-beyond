package fr.eriniumgroup.skyzer.warehouse.craft;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.ItemKey;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Carte de recette : vierge, ou écrite par la Station d'automatisation. */
public final class RecipeCardItem extends Item {

    private static final String TAG = "Recipe", BY = "By";

    public RecipeCardItem(Properties p) {
        super(p);
    }

    public static ItemStack written(Card<ItemKey> c) {
        ItemStack s = new ItemStack(WarehouseContent.RECIPE_CARD.get());
        s.getOrCreateTag().put(TAG, Cards.save(c));
        // le client ne connaît pas les machines du serveur : la carte porte l'objet à montrer
        s.getOrCreateTag().putString(BY, fr.eriniumgroup.skyzer.warehouse.craft.smart.Machines.shown(c.machine()));
        return s;
    }

    /** {@code null} si la carte est vierge ou illisible. */
    @Nullable
    public static Card<ItemKey> read(ItemStack s) {
        CompoundTag t = s.getTagElement(TAG);
        return t == null ? null : Cards.load(t);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> out, TooltipFlag flag) {
        Card<ItemKey> c = read(s);
        if (c == null) {
            out.add(Texts.tr("warehouse.card.blank").copy().withStyle(ChatFormatting.GRAY));
            return;
        }
        if (c.smart()) {
            out.add(c.result().key().stack(1).getHoverName().copy().withStyle(ChatFormatting.GOLD));
            out.add(Texts.tr("warehouse.card.smart").copy().withStyle(ChatFormatting.GRAY));
            return;
        }
        out.add(Component.literal(c.result().count() + " × ").append(c.result().key().stack(1).getHoverName()).withStyle(ChatFormatting.GOLD));
        if (c.random()) {
            out.add(Texts.tr("warehouse.card.odds", Math.max(1, Math.round(c.odds() * 100))).copy().withStyle(ChatFormatting.GRAY));
        }
        ItemStack by = new ItemStack(OrderFeed.shown(c.grid() || !s.getOrCreateTag().contains(BY) ? c.machine() : s.getOrCreateTag().getString(BY)));
        if (!by.is(net.minecraft.world.item.Items.BARRIER)) {
            out.add(by.getHoverName().copy().withStyle(ChatFormatting.GRAY));
        }
    }
}
