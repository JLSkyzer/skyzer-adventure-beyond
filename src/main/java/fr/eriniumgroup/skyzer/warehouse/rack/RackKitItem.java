package fr.eriniumgroup.skyzer.warehouse.rack;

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
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Kit : fait passer un rack, un Casier ou un compacteur posé au palier suivant, sans le vider. Chaque kit demande le palier juste en dessous. */
public final class RackKitItem extends Item {

    private final RackTier tier;

    public RackKitItem(RackTier tier, Properties p) {
        super(p);
        this.tier = tier;
    }

    /** Passe avant le bloc : sinon le rack avalerait le kit comme un objet à ranger. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ShelfBlock shelf) || ctx.getPlayer() == null || ctx.getPlayer().isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !(level.getBlockEntity(pos) instanceof ShelfBlockEntity be)) {
            return InteractionResult.SUCCESS;
        }
        if (!WarehouseAccess.may(p, be, WarehouseRight.MANAGE)) {
            WarehouseAccess.refuse(p, WarehouseRight.MANAGE);
        } else if (shelf.tier(state) != tier.below()) {
            p.displayClientMessage(Texts.tr("warehouse.kit.wrong", WarehouseContent.rack(tier.below()).getName()), true);
        } else {
            ShelfBlock.upgrade(level, pos, state, tier);
            if (!p.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, pos, WarehouseSounds.RACK_IN.get(), SoundSource.BLOCKS, 1F, 0.8F);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Texts.tr("warehouse.kit.use", WarehouseContent.rack(tier.below()).getName()).withStyle(ChatFormatting.GRAY));
        lines.add(Texts.tr("warehouse.rack.capacity", tier.stacks()).withStyle(ChatFormatting.GRAY));
    }
}
