package fr.eriniumgroup.skyzer.messenger.upgrade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Objet d'amélioration à glisser dans les quatre cases d'un terminal. */
public class UpgradeItem extends Item {

    private final UpgradeKind kind;

    public UpgradeItem(UpgradeKind kind, Properties p) {
        super(p);
        this.kind = kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("skyzer_beyond.messenger.upgrade." + kind.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
    }
}
