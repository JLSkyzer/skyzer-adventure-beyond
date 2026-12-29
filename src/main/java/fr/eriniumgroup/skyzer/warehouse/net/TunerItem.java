package fr.eriniumgroup.skyzer.warehouse.net;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.warehouse.WarehouseAccess;
import fr.eriniumgroup.skyzer.warehouse.WarehouseRight;
import fr.eriniumgroup.skyzer.warehouse.WarehouseService;
import fr.eriniumgroup.skyzer.warehouse.WarehouseSounds;
import fr.eriniumgroup.skyzer.warehouse.port.PortBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;

/**
 * Clé de réglage : sur un port, elle copie ses réglages (Maj) ou les colle ; ailleurs, elle ferme ou rouvre un côté, pour que deux
 * Entrepôts puissent se toucher. En main, les côtés fermés alentour se voient.
 */
public final class TunerItem extends Item {

    private static final String PORT = "Port";
    /** Au-delà, le clic vise le bord de la face plutôt que son milieu ; pour un câble, un de ses bras. */
    private static final double EDGE = 0.25, ARM = 0.13;
    private static final int SEEN = 12;
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1F, .25F, .2F), .8F);

    public TunerItem(Properties p) {
        super(p);
    }

    /** Avant le bloc : sinon le clic ouvrirait son écran. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (ctx.getPlayer() == null || !ctx.getPlayer().mayBuild() || !(level.getBlockState(pos).getBlock() instanceof DataNode)) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        if (!(ctx.getPlayer() instanceof ServerPlayer p) || !Guard.realPlayer(p)
                || level.getBlockEntity(pos) instanceof WarehouseBlockEntity be && !WarehouseAccess.check(p, be, WarehouseRight.MANAGE)) {
            return InteractionResult.FAIL;
        }
        if (level.getBlockEntity(pos) instanceof PortBlockEntity port) {
            port(p, stack, port);
        } else if (TerrainGuard.check(level, pos, p, DomainAction.BUILD)) {
            side(p, sl, ctx);
        }
        return InteractionResult.CONSUME;
    }

    private static void port(ServerPlayer p, ItemStack stack, PortBlockEntity port) {
        if (p.isShiftKeyDown()) {
            stack.getOrCreateTag().put(PORT, port.settings());
            done(p, "copied", 1F);
        } else if (stack.hasTag() && stack.getTag().contains(PORT)) {
            port.applySettings(stack.getTag().getCompound(PORT));
            done(p, "pasted", 1.3F);
        } else {
            WarehouseAccess.refuse(p, "warehouse.tuner.nothing");
        }
    }

    private static void side(ServerPlayer p, ServerLevel level, UseOnContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Closures closures = Closures.of(level);
        Direction d = aimed(closures, level, pos, ctx.getClickedFace(), ctx.getClickLocation().subtract(Vec3.atCenterOf(pos)));
        if (d == null) {
            WarehouseAccess.refuse(p, "warehouse.tuner.alone");
            return;
        }
        boolean closed = closures.toggle(level, pos, d);
        WarehouseService.changed(level, pos);
        done(p, closed ? "closed" : "opened", closed ? .8F : 1.2F);
    }

    /** Le côté visé : un bras de câble, le bord d'une face, sinon la face elle-même ou celle d'en face. */
    @Nullable
    public static Direction aimed(Closures closures, Level level, BlockPos pos, Direction face, Vec3 at) {
        boolean cable = level.getBlockState(pos).getBlock() instanceof CableBlock;
        Direction best = null;
        double far = cable ? ARM : EDGE;
        for (Direction d : Direction.values()) {
            double n = at.x * d.getStepX() + at.y * d.getStepY() + at.z * d.getStepZ();
            if (n > far && (cable || d.getAxis() != face.getAxis())) {
                far = n;
                best = d;
            }
        }
        for (Direction d : best != null ? new Direction[] {best} : new Direction[] {face, face.getOpposite()}) {
            if (closures.has(level, pos, d)) {
                return d;
            }
        }
        return null;
    }

    private static void done(ServerPlayer p, String key, float pitch) {
        p.displayClientMessage(Texts.tr("warehouse.tuner." + key), true);
        p.playNotifySound(WarehouseSounds.LINK.get(), SoundSource.BLOCKS, 1F, pitch);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
        if (selected && level instanceof ServerLevel sl && e instanceof ServerPlayer p && p.tickCount % 8 == 0) {
            Closures.of(sl).near(p.blockPosition(), SEEN, (pos, d) -> {
                Vec3 c = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(d.getNormal()).scale(.5));
                double x = d.getAxis() == Direction.Axis.X ? 0 : .22, y = d.getAxis() == Direction.Axis.Y ? 0 : .22, z = d.getAxis() == Direction.Axis.Z ? 0 : .22;
                sl.sendParticles(p, RED, false, c.x, c.y, c.z, 6, x, y, z, 0);
            });
        }
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Texts.tr("warehouse.tuner.side").withStyle(ChatFormatting.GRAY));
        lines.add(Texts.tr("warehouse.tuner.port").withStyle(ChatFormatting.GRAY));
        if (s.hasTag() && s.getTag().contains(PORT)) {
            lines.add(Texts.tr("warehouse.tuner.copied").withStyle(ChatFormatting.AQUA));
        }
    }
}
