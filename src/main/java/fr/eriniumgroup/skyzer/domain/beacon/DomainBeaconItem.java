package fr.eriniumgroup.skyzer.domain.beacon;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.DomainService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.List;

/** La Balise en main : clic droit en l'air pour choisir « pour moi » ou « pour mon Équipage ». */
public final class DomainBeaconItem extends BlockItem {

    private static final String CREW = "Crew";

    public DomainBeaconItem(Block block, Properties p) {
        super(block, p);
    }

    public static boolean forCrew(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().getBoolean(CREW);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer p && Guard.realPlayer(p)) {
            boolean crew = !forCrew(stack);
            if (crew && DomainService.get(p.server).ownerFor(p, true) == null) {
                p.displayClientMessage(Texts.tr("domain.ui.msg.no_crew_right"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (crew) {
                stack.getOrCreateTag().putBoolean(CREW, true);
            } else {
                stack.removeTagKey(CREW);
            }
            p.displayClientMessage(mode(crew), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static Component mode(boolean crew) {
        return Texts.tr(crew ? "domain.beacon.for_crew" : "domain.beacon.for_me");
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(mode(forCrew(stack)).copy().withStyle(ChatFormatting.GOLD));
        lines.add(Texts.tr("domain.beacon.hint").withStyle(ChatFormatting.GRAY));
    }
}
