package fr.eriniumgroup.skyzer.world.guardian;

import fr.eriniumgroup.skyzer.core.progress.SkyzerOrder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Cœur d'un Ordre, butin de son Gardien ; catalyseur (non consommé) des recettes de Fusion de l'Acte III. */
public class HeartItem extends Item {

    private final SkyzerOrder order;

    public HeartItem(SkyzerOrder order) {
        super(new Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
        this.order = order;
    }

    public SkyzerOrder order() {
        return order;
    }

    public static Item of(SkyzerOrder order) {
        return switch (order) {
            case SEVE -> GuardianContent.SEVE_HEART.get();
            case ENGRENAGE -> GuardianContent.GEAR_HEART.get();
            case ETOILES -> GuardianContent.STELLAR_HEART.get();
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("skyzer_beyond.guardian.heart.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
