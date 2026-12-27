package fr.eriniumgroup.skyzer.warehouse.remote;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseConfig;
import fr.eriniumgroup.skyzer.warehouse.panel.PanelHandlers;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Tablette (S9.1) : voir le stock et faire fabriquer, de partout. Aucun objet n'y passe : elle ne porte que sa puce. */
public final class TabletItem extends Item {

    private static final String CHIP = "Chip";

    public TabletItem(Properties p) {
        super(p);
    }

    public static ItemStack chip(ItemStack tablet) {
        return tablet.hasTag() && tablet.getTag().contains(CHIP) ? ItemStack.of(tablet.getTag().getCompound(CHIP)) : ItemStack.EMPTY;
    }

    public static void setChip(ItemStack tablet, ItemStack chip) {
        if (chip.isEmpty()) {
            tablet.removeTagKey(CHIP);
        } else {
            tablet.getOrCreateTag().put(CHIP, chip.save(new CompoundTag()));
        }
    }

    /** La Tablette que ce joueur tient ; vide s'il l'a rangée. */
    public static ItemStack held(Player p) {
        for (InteractionHand h : InteractionHand.values()) {
            if (p.getItemInHand(h).getItem() instanceof TabletItem) {
                return p.getItemInHand(h);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && Guard.realPlayer(sp) && WarehouseConfig.enabled()) {
            PanelHandlers.openTablet(sp);
        }
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        ItemStack chip = chip(s);
        lines.add(chip.isEmpty() ? Texts.tr("warehouse.away.no_chip").withStyle(ChatFormatting.GRAY)
                : chip.getHoverName().copy().withStyle(st -> st.withColor(ChipItem.tint(chip))));
    }
}
