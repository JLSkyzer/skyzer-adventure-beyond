package fr.eriniumgroup.skyzer.world.mount;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.world.fauna.FaunaContent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Le harnais du Planeur. Son propriétaire y range sa monture assise et la ressort ailleurs, y compris sur un autre monde.
 * Le Planeur n'existe jamais des deux côtés : il garde son identifiant, et le harnais ne se vide que s'il est bien ressorti.
 */
public final class GliderHarnessItem extends Item {

    private static final String GLIDER = "Glider";

    public GliderHarnessItem(Properties properties) {
        super(properties);
    }

    public static boolean isFilled(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().contains(GLIDER, Tag.TAG_COMPOUND);
    }

    /** Le Planeur rangé, prêt à être donné ; l'entité doit disparaître aussitôt. */
    static ItemStack fill(SkyGlider glider) {
        CompoundTag saved = glider.saveWithoutId(new CompoundTag());
        saved.remove("Leash");
        saved.remove("Passengers");
        CompoundTag tag = new CompoundTag();
        tag.put(GLIDER, saved);
        if (glider.hasCustomName()) {
            tag.putString("GliderName", Component.Serializer.toJson(glider.getCustomName()));
        }
        ItemStack stack = new ItemStack(FaunaContent.GLIDER_HARNESS.get());
        stack.setTag(tag);
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        ItemStack stack = ctx.getItemInHand();
        if (!isFilled(stack)) {
            return InteractionResult.PASS;
        }
        if (!(ctx.getLevel() instanceof ServerLevel level) || !(ctx.getPlayer() instanceof ServerPlayer p)) {
            return ctx.getLevel().isClientSide ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        BlockPos at = ctx.getClickedPos().relative(ctx.getClickedFace());
        if (!p.mayUseItemAt(at, ctx.getClickedFace(), stack)) {
            return InteractionResult.FAIL;
        }
        SkyGlider glider = FaunaContent.SKY_GLIDER.get().create(level);
        if (glider == null) {
            return InteractionResult.FAIL;
        }
        glider.load(stack.getTag().getCompound(GLIDER));
        glider.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, p.getYRot(), 0);
        glider.setDeltaMovement(Vec3.ZERO);
        // debout : le premier clic doit le monter, pas le ranger de nouveau
        glider.setOrderedToSit(false);
        glider.setInSittingPose(false);
        // un Planeur vendu dans son harnais suit celui qui le ressort
        glider.setOwnerUUID(p.getUUID());
        if (!level.noCollision(glider) || !level.addFreshEntity(glider)) {
            p.displayClientMessage(Texts.tr("mount.harness.no_room"), true);
            return InteractionResult.FAIL;
        }
        stack.shrink(1);
        level.playSound(null, at, SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 1.0F, 0.8F);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isFilled(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (!isFilled(stack)) {
            lines.add(Texts.tr("mount.harness.empty").withStyle(ChatFormatting.GRAY));
            return;
        }
        CompoundTag tag = stack.getTag();
        Component name = tag.contains("GliderName") ? Component.Serializer.fromJson(tag.getString("GliderName")) : null;
        lines.add(Texts.tr("mount.harness.filled", name != null ? name : FaunaContent.SKY_GLIDER.get().getDescription(),
                Math.round(tag.getCompound(GLIDER).getFloat("Health"))).withStyle(ChatFormatting.AQUA));
        lines.add(Texts.tr("mount.harness.release").withStyle(ChatFormatting.GRAY));
    }
}
