package fr.eriniumgroup.skyzer.space.city.boss;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.protection.ProtectedBlock;
import fr.eriniumgroup.skyzer.space.city.quarter.CityState;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

/** Porte scellée du sanctuaire : seul un vainqueur de l'Écho la traverse ; depuis l'intérieur, tout le monde sort. */
public class SanctumDoorBlock extends ProtectedBlock {

    public SanctumDoorBlock(Properties p) {
        super(p.lightLevel(s -> 7).noLootTable());
    }

    @Override
    protected boolean staffOnly() {
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer p && hand == InteractionHand.MAIN_HAND) {
            pass(p, pos);
        }
        return InteractionResult.CONSUME;
    }

    /** Le sanctuaire est au nord de la porte (z décroissant) : on la traverse d'un côté à l'autre. */
    public static boolean pass(ServerPlayer p, BlockPos door) {
        if (!Guard.realPlayer(p) || p.isSpectator() || !Guard.near(p, door, 6.0)) {
            return false;
        }
        boolean inside = p.getZ() < door.getZ();
        if (!inside && QuarterProgress.get(p.server).peek(p.getUUID()).bossFirstDefeat == 0) {
            p.sendSystemMessage(Texts.tr("city.sanctum.sealed"));
            return false;
        }
        BlockPos to = null;
        if (!inside && p.level().dimension() == SkyzerDimensions.FROZEN_CITY) {
            to = CityState.get(p.server).points(Quarter.PALACE, "sanctum").stream().findFirst().orElse(null);
        }
        if (to == null) {
            to = door.offset(0, 0, inside ? 2 : -2);
        }
        p.teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
        return true;
    }
}
