package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.essentials.rtp.ClaimCheck;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.space.city.layout.CityLayout;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import fr.eriniumgroup.skyzer.world.guardian.arena.ArenaRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;

import javax.annotation.Nullable;

/** Où un chunk peut être lié (E4.2) : la raison du refus, ou rien. */
public final class DomainPlaces {

    /** Ruines, avant-postes : ces lieux restent à tous. */
    public static final TagKey<Structure> SHARED = TagKey.create(Registries.STRUCTURE, SkyzerBeyond.id("domain/shared"));
    /** Une arène déborde de son cœur : ces chunks autour restent libres. */
    private static final int ARENA_MARGIN = 2;

    private DomainPlaces() {}

    @Nullable
    public static DomainResult whyNot(ServerLevel level, long chunk, DomainOwner owner, @Nullable Domain self) {
        DomainResult r = whyNotCheap(level, chunk, owner, self);
        return r != null ? r : inSharedPlace(level, chunk) ? DomainResult.fail("place_ruin") : null;
    }

    /** Ruine, avant-poste : peut demander de préparer le chunk s'il n'a jamais été vu. */
    public static boolean inSharedPlace(ServerLevel level, long chunk) {
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        return !level.structureManager().startsForStructure(new ChunkPos(chunk), s -> structures.wrapAsHolder(s).is(SHARED)).isEmpty();
    }

    /** Tout sauf les lieux partagés, sans toucher au monde : pour colorer une carte. */
    @Nullable
    public static DomainResult whyNotCheap(ServerLevel level, long chunk, DomainOwner owner, @Nullable Domain self) {
        int x = ChunkPos.getX(chunk), z = ChunkPos.getZ(chunk);
        if (DomainConfig.dimensionForbidden(level.dimension().location())) {
            return DomainResult.fail("place_dimension");
        }
        int minX = x << 4, minZ = z << 4;
        for (Zone zone : ZoneService.get(level.getServer()).all()) {
            if (zone.dim().equals(level.dimension()) && zone.has(ZoneFlag.NO_CLAIM) && zone.box().intersects(minX, minZ, minX + 15, minZ + 15)) {
                return DomainResult.fail("place_zone");
            }
        }
        if (level.dimension() == SkyzerDimensions.FROZEN_CITY && CityLayout.chunkHasBridge(x, z)) {
            return DomainResult.fail("place_bridge");
        }
        Domain here = DomainIndex.at(level.dimension(), x, z);
        if (here != null) {
            return here == self ? DomainResult.fail("place_own") : DomainResult.fail("place_taken", here.ownerName());
        }
        int far = DomainConfig.distance();
        for (int dx = -far; dx <= far; dx++) {
            for (int dz = -far; dz <= far; dz++) {
                Domain d = DomainIndex.at(level.dimension(), x + dx, z + dz);
                if (d != null && d != self && !d.owner().equals(owner) && !friends(d.owner(), owner)) {
                    return DomainResult.fail("place_near", d.ownerName(), far);
                }
            }
        }
        for (ArenaRegistry.ArenaInfo a : ArenaRegistry.get(level.getServer()).all()) {
            if (a.dim() == level.dimension() && Math.abs((a.pos().getX() >> 4) - x) <= ARENA_MARGIN && Math.abs((a.pos().getZ() >> 4) - z) <= ARENA_MARGIN) {
                return DomainResult.fail("place_arena");
            }
        }
        if (ClaimCheck.outside().isClaimed(level.dimension(), new ChunkPos(x, z))) {
            return DomainResult.fail("place_claimed");
        }
        return null;
    }

    /** Un joueur et son Équipage, deux Équipages alliés, deux joueurs qui le sont. */
    private static boolean friends(DomainOwner a, DomainOwner b) {
        if (a.crew() && b.crew()) {
            CrewIndex.Info crew = CrewIndex.byId(a.id());
            return crew != null && crew.allies().contains(b.id());
        }
        if (!a.crew() && !b.crew()) {
            return CrewIndex.sameCrew(a.id(), b.id()) || CrewIndex.allied(a.id(), b.id());
        }
        DomainOwner player = a.crew() ? b : a, crew = a.crew() ? a : b;
        CrewIndex.Info of = CrewIndex.of(player.id());
        return of != null && (of.id().equals(crew.id()) || of.allies().contains(crew.id()));
    }
}
