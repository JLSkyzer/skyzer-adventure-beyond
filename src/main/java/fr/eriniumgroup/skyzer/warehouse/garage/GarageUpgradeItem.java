package fr.eriniumgroup.skyzer.warehouse.garage;

import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseContent;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Amélioration d'un robot, posée d'un clic droit sur son Garage : elle y reste et le suit quand on le déménage. */
public final class GarageUpgradeItem extends Item {

    /** Trois de chaque au plus. */
    public static final int MAX = 3;

    public enum Kind { SPEED, ARM }

    private final Kind kind;

    public GarageUpgradeItem(Kind kind, Properties p) {
        super(p);
        this.kind = kind;
    }

    /** Vitesse gagnée pour ce nombre d'améliorations : un tiers de plus à chacune. */
    public static double factor(int level) {
        return 1 + level / 3.0;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!level.getBlockState(pos).is(WarehouseContent.GARAGE.get()) || ctx.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof GarageBlockEntity g)) {
            return InteractionResult.SUCCESS;
        }
        if (!WarehouseAccess.may(p, g, WarehouseRight.MANAGE)) {
            WarehouseAccess.refuse(p, WarehouseRight.MANAGE);
        } else if (!g.upgrade(kind)) {
            WarehouseAccess.refuse(p, "warehouse.upgrade.max");
        } else {
            if (!p.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, pos, WarehouseSounds.GARAGE_START.get(), SoundSource.BLOCKS, 1F, 1.1F);
            p.displayClientMessage(Component.empty().append(getDescription()).append(" " + g.level(kind) + "/" + MAX), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Texts.tr("warehouse.kit.use", WarehouseContent.GARAGE.get().getName()).withStyle(ChatFormatting.GRAY));
    }
}
