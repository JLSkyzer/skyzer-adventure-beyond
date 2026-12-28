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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

/**
 * Restauration d'une Ruine (définie par M14) : la dernière Sentinelle vivante de la Ruine tombe. Le mérite va
 * à son tueur, sinon au dernier joueur qui l'a blessée, sinon au plus proche. La Ruine n'est jugée que si tous ses chunks sont chargés (aucun chargement forcé).
 */
public final class RuinRestorationTracker {

    public static final TagKey<Structure> RUINS =
            TagKey.create(Registries.STRUCTURE, SkyzerBeyond.id("ruins"));
    public static final TagKey<EntityType<?>> SENTINELS =
            TagKey.create(Registries.ENTITY_TYPE, SkyzerBeyond.id("sentinels"));

    private static final double NEARBY = 64;

    private RuinRestorationTracker() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level) || !e.getEntity().getType().is(SENTINELS)) {
            return;
        }
        ServerPlayer player = credited(level, e.getEntity(), e.getSource());
        if (player == null) {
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

    /** Une Sentinelle tombée dans un ravin ou tuée par un animal compte aussi. */
    @Nullable
    public static ServerPlayer credited(ServerLevel level, LivingEntity dead, DamageSource source) {
        for (Entity by : new Entity[] {source.getEntity(), dead.getKillCredit()}) {
            Entity who = by instanceof OwnableEntity pet && pet.getOwner() != null ? pet.getOwner() : by;
            if (who instanceof ServerPlayer p && Guard.realPlayer(p)) {
                return p;
            }
        }
        return level.players().stream().filter(p -> Guard.realPlayer(p) && p.isAlive() && !p.isSpectator() && p.distanceToSqr(dead) <= NEARBY * NEARBY)
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(dead))).orElse(null);
    }

    /** Juge une Ruine après la mort de {@code dead} : restaurée s'il ne reste aucune Sentinelle dans sa boîte. */
    public static boolean restore(ServerLevel level, BoundingBox box, net.minecraft.world.level.ChunkPos start,
                                  ResourceLocation id, ServerPlayer player, Entity dead) {
        if (id == null || !level.hasChunksAt(box.minX() - 4, box.minZ() - 4, box.maxX() + 4, box.maxZ() + 4)) {
            return false;
        }
        AABB around = AABB.of(box).inflate(4);
        boolean alone = level.getEntitiesOfClass(LivingEntity.class, around,
                s -> s != dead && s.isAlive() && s.getType().is(SENTINELS)).isEmpty();
        if (!alone || !RestoredRuins.get(level.getServer()).markRestored(level.dimension(), start)) {
            return false;
        }
        MinecraftForge.EVENT_BUS.post(new RuinRestoredEvent(level, box, id, player));
        QuestEvents.fire(player, QuestEvent.RUIN_RESTORED);
        return true;
    }
}
