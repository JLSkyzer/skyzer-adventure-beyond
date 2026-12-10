package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.economy.reward.ItemDelivery;
import fr.eriniumgroup.skyzer.mail.MailKind;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Un plan : NBT {@code Result} (pile). Clic droit : le plan se consomme et donne la pile. */
public final class CodexPlanItem extends Item {

    public static final String RESULT = "Result";

    public CodexPlanItem(Properties properties) {
        super(properties);
    }

    /** Vide si le plan est vierge ou si l'objet n'existe plus. */
    public static ItemStack result(ItemStack plan) {
        CompoundTag tag = plan.getTag();
        return tag == null || !tag.contains(RESULT, Tag.TAG_COMPOUND) ? ItemStack.EMPTY
                : ItemStack.of(tag.getCompound(RESULT));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ItemStack result = result(stack);
        if (!result.isEmpty()) {
            tooltip.add(Component.translatable("item.skyzer_beyond.codex_plan.tooltip",
                    result.getCount() > 1 ? Component.literal(result.getCount() + " × ").append(result.getHoverName())
                            : result.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && Guard.realPlayer(sp) && sp.isAlive()) {
            if (!CodexConfig.enabled()) {
                sp.sendSystemMessage(Texts.tr("codex.disabled"));
                return InteractionResultHolder.fail(stack);
            }
            ItemStack result = result(stack);
            if (result.isEmpty()) {
                // objet d'un mod retiré : le plan est gardé
                sp.sendSystemMessage(Texts.tr("codex.plan.empty"));
                return InteractionResultHolder.fail(stack);
            }
            // livrer avant de consommer : sinon le résultat prend la case libérée, que le jeu vide après use()
            ItemDelivery.giveOrMail(sp, List.of(result), MailKind.REWARD, Texts.tr("economy.reward.mail_subject"),
                    "codex:plan");
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
