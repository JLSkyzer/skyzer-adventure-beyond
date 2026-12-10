package fr.eriniumgroup.skyzer.space.city.bridge;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.space.city.City;
import fr.eriniumgroup.skyzer.space.city.block.CityLampBlock;
import fr.eriniumgroup.skyzer.space.city.block.LightBridgeAnchorBlock;
import fr.eriniumgroup.skyzer.space.city.block.LightBridgeSegmentBlock;
import fr.eriniumgroup.skyzer.space.city.layout.BridgeSpan;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import fr.eriniumgroup.skyzer.space.city.quarter.CityState;
import fr.eriniumgroup.skyzer.space.city.quarter.Quarter;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.world.SkyzerMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Ponts et lanternes : l'état voulu est dans {@link CityState} ; les blocs sont mis d'accord dans les chunks déjà
 * chargés, et au chargement des autres. Aucun chunk n'est chargé de force.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class BridgeService {

    private static final Set<Long> PENDING = new LinkedHashSet<>();

    private BridgeService() {}

    public static boolean fuel(ItemStack stack) {
        return stack.is(SkyzerMaterials.REFINED_FUSIONITE.get()) || stack.is(SkyzerMaterials.SAP_CRYSTAL.get());
    }

    public static boolean useAnchor(ServerPlayer p, BlockPos pos, ItemStack held) {
        if (!City.active() || !Guard.realPlayer(p) || p.isSpectator() || !Guard.near(p, pos, 6.0)
                || p.level().dimension() != SkyzerDimensions.FROZEN_CITY) {
            return false;
        }
        BridgeSpan span = CityLayout.bridgeAt(pos.getX(), pos.getY(), pos.getZ()).orElse(null);
        if (span == null) {
            return false;
        }
        CityState state = CityState.get(p.server);
        if (state.isLit(span.id())) {
            p.displayClientMessage(Texts.tr("city.bridge.already"), true);
            return false;
        }
        if (!fuel(held)) {
            p.displayClientMessage(Texts.tr("city.bridge.needs"), true);
            return false;
        }
        if (!p.isCreative()) {
            held.shrink(1);
        }
        light(p.server, span.id());
        p.serverLevel().playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0f, 1.2f);
        for (ServerPlayer other : p.serverLevel().players()) {
            other.sendSystemMessage(Texts.tr("city.bridge.lit", Texts.tr("city.bridge." + span.id()), p.getDisplayName()));
        }
        return true;
    }

    public static void light(MinecraftServer server, String id) {
        CityState.get(server).light(id);
        refresh(server, id);
    }

    public static void unlight(MinecraftServer server, String id) {
        CityState.get(server).unlight(id);
        refresh(server, id);
    }

    private static void refresh(MinecraftServer server, String id) {
        ServerLevel level = server.getLevel(SkyzerDimensions.FROZEN_CITY);
        BridgeSpan span = CityLayout.bridge(id).orElse(null);
        if (level == null || span == null) {
            return;
        }
        for (int cx = span.minX() >> 4; cx <= span.maxX() >> 4; cx++) {
            for (int cz = span.minZ() >> 4; cz <= span.maxZ() >> 4; cz++) {
                if (level.hasChunk(cx, cz)) {
                    reconcileBridges(level, cx, cz);
                }
            }
        }
    }

    /** Pose l'état voulu sur les blocs de pont d'un chunk chargé. */
    private static void reconcileBridges(ServerLevel level, int cx, int cz) {
        CityState state = CityState.get(level.getServer());
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (BridgeSpan span : CityLayout.bridgesInChunk(cx, cz)) {
            boolean lit = state.isLit(span.id());
            for (int x = Math.max(span.minX(), cx << 4); x <= Math.min(span.maxX(), (cx << 4) + 15); x++) {
                for (int z = Math.max(span.minZ(), cz << 4); z <= Math.min(span.maxZ(), (cz << 4) + 15); z++) {
                    BlockState s = level.getBlockState(pos.set(x, span.y(), z));
                    if ((s.getBlock() instanceof LightBridgeSegmentBlock || s.getBlock() instanceof LightBridgeAnchorBlock)
                            && s.getValue(BlockStateProperties.LIT) != lit) {
                        level.setBlock(pos, s.setValue(BlockStateProperties.LIT, lit), 2);
                    }
                }
            }
        }
    }

    /** Lanternes d'un quartier : allumées tant que la date n'est pas passée. Seuls les chunks chargés sont touchés. */
    public static void refreshLamps(ServerLevel level, Quarter q, boolean lit) {
        for (BlockPos pos : CityState.get(level.getServer()).points(q, "lamp")) {
            if (level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
                BlockState s = level.getBlockState(pos);
                if (s.getBlock() instanceof CityLampBlock && s.getValue(CityLampBlock.LIT) != lit) {
                    level.setBlock(pos, s.setValue(CityLampBlock.LIT, lit), 2);
                }
            }
        }
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load e) {
        if (e.getLevel() instanceof ServerLevel level && level.dimension() == SkyzerDimensions.FROZEN_CITY) {
            ChunkPos c = e.getChunk().getPos();
            if (CityLayout.chunkHasBridge(c.x, c.z)) {
                synchronized (PENDING) {
                    PENDING.add(c.toLong());
                }
            }
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel level)
                || level.dimension() != SkyzerDimensions.FROZEN_CITY) {
            return;
        }
        long[] ready;
        synchronized (PENDING) {
            if (PENDING.isEmpty()) {
                return;
            }
            ready = PENDING.stream().mapToLong(Long::longValue).toArray();
        }
        for (long key : ready) {
            ChunkPos c = new ChunkPos(key);
            // un chunk pas encore complet reste en attente ; un chunk déchargé reviendra par son prochain chargement
            if (level.getChunkSource().getChunkNow(c.x, c.z) != null) {
                reconcileBridges(level, c.x, c.z);
                synchronized (PENDING) {
                    PENDING.remove(key);
                }
            } else if (level.getGameTime() % 1200 == 0) {
                synchronized (PENDING) {
                    PENDING.remove(key);
                }
            }
        }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        CityState.get(e.getServer()); // publie l'instantané des ponts pour le générateur
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        synchronized (PENDING) {
            PENDING.clear();
        }
        CityState.clearSnapshot();
    }
}
