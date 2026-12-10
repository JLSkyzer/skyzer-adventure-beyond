package fr.eriniumgroup.skyzer.actionlog.capture;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Poses et cassages. Priorité la plus basse et événements annulés ignorés : on journalise ce qui a réellement lieu,
 * après les protections. Les seaux ne déclenchent pas {@code EntityPlaceEvent} : les mixins de {@code BucketItem}
 * appellent {@link #bucketEmptied} et {@link #bucketFilled} après un geste réussi.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class BlockCapture {

    private BlockCapture() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent e) {
        if (e.getLevel() instanceof ServerLevel level) {
            ActionLogService.get(level.getServer()).ifPresent(log -> {
                long start = System.nanoTime();
                record(log, level, e.getPos(), ActionType.BLOCK_BREAK, e.getState(), Actors.of(e.getPlayer()));
                log.metrics().add(System.nanoTime() - start);
            });
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ActionLogService.get(level.getServer()).ifPresent(log -> {
            long start = System.nanoTime();
            Actors.Actor actor = Actors.of(e.getEntity());
            // La pose multiple (lit, porte…) est une sous-classe : une ligne par bloc remplacé.
            if (e instanceof BlockEvent.EntityMultiPlaceEvent multi) {
                for (BlockSnapshot snapshot : multi.getReplacedBlockSnapshots()) {
                    BlockPos pos = snapshot.getPos();
                    record(log, level, pos, ActionType.BLOCK_PLACE, level.getBlockState(pos), actor);
                }
            } else {
                record(log, level, e.getPos(), ActionType.BLOCK_PLACE, e.getPlacedBlock(), actor);
            }
            log.metrics().add(System.nanoTime() - start);
        });
    }

    /** Seau vidé par un joueur : rien n'est écrit si le liquide n'est pas là (eau évaporée dans le Nether). */
    public static void bucketEmptied(Level world, BlockPos pos, Fluid fluid, Player player) {
        if (!(world instanceof ServerLevel level) || !level.getFluidState(pos).getType().isSame(fluid)) {
            return;
        }
        fluidAction(level, pos, ActionType.BLOCK_PLACE, fluid.defaultFluidState().createLegacyBlock(), player);
    }

    /** Seau rempli : {@code state} est le bloc avant le ramassage, {@code filled} le seau obtenu. */
    public static void bucketFilled(LevelAccessor world, BlockPos pos, BlockState state, ItemStack filled, Player player) {
        if (!(world instanceof ServerLevel level) || filled.isEmpty()) {
            return;
        }
        // Un bloc immergé (escalier…) garde sa place : c'est son liquide qui est parti.
        BlockState taken = filled.getItem() instanceof BucketItem bucket && bucket.getFluid() != Fluids.EMPTY
                ? bucket.getFluid().defaultFluidState().createLegacyBlock() : state;
        fluidAction(level, pos, ActionType.BLOCK_BREAK, taken, player);
    }

    private static void fluidAction(ServerLevel level, BlockPos pos, ActionType type, BlockState state, Player player) {
        ActionLogService.get(level.getServer()).ifPresent(log -> {
            long start = System.nanoTime();
            record(log, level, pos, type, state, Actors.of(player));
            log.metrics().add(System.nanoTime() - start);
        });
    }

    private static void record(ActionLogService log, ServerLevel level, BlockPos pos, ActionType type, BlockState state,
                               Actors.Actor actor) {
        log.record(level.dimension(), new ActionRecord(System.currentTimeMillis(), type, pos.getX(), pos.getY(),
                pos.getZ(), actor.id(), actor.name(), BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1,
                actor.mark()));
    }
}
