package fr.eriniumgroup.skyzer.world.miniboss;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.chronicles.objective.QuestEvent;
import fr.eriniumgroup.skyzer.chronicles.tracking.QuestEvents;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.world.ruin.RuinRestoredEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Restauration d'une Ruine (définie par M14) : la dernière Sentinelle vivante de la Ruine tombe sous les coups d'un
 * joueur. La Ruine n'est jugée que si tous ses chunks sont chargés (aucun chargement forcé).
 */
public final class RuinRestorationTracker {

    public static final TagKey<Structure> RUINS =
            TagKey.create(Registries.STRUCTURE, SkyzerBeyond.id("ruins"));
    public static final TagKey<EntityType<?>> SENTINELS =
            TagKey.create(Registries.ENTITY_TYPE, SkyzerBeyond.id("sentinels"));

    private RuinRestorationTracker() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level) || !e.getEntity().getType().is(SENTINELS)
                || !(e.getSource().getEntity() instanceof ServerPlayer player) || !Guard.realPlayer(player)) {
            return;
        }
        BlockPos at = e.getEntity().blockPosition();
        StructureStart start = level.structureManager().getStructureWithPieceAt(at, RUINS);
        if (!start.isValid()) {
            return;
        }
        BoundingBox box = start.getBoundingBox();
        ResourceLocation id = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
        restore(level, box, start.getChunkPos(), id, player, e.getEntity());
    }

    /** Juge une Ruine après la mort de {@code dead} : restaurée s'il ne reste aucune Sentinelle dans sa boîte. */
    public static boolean restore(ServerLevel level, BoundingBox box, net.minecraft.world.level.ChunkPos start,
                                  ResourceLocation id, ServerPlayer player, Entity dead) {
        if (id == null || !level.hasChunksAt(box.minX() - 4, box.minZ() - 4, box.maxX() + 4, box.maxZ() + 4)) {
            return false;
        }
        AABB around = AABB.of(box).inflate(4);
        boolean alone = level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, around,
                s -> s != dead && s.isAlive() && s.getType().is(SENTINELS)).isEmpty();
        if (!alone || !RestoredRuins.get(level.getServer()).markRestored(level.dimension(), start)) {
            return false;
        }
        MinecraftForge.EVENT_BUS.post(new RuinRestoredEvent(level, box, id, player));
        QuestEvents.fire(player, QuestEvent.RUIN_RESTORED);
        return true;
    }
}
