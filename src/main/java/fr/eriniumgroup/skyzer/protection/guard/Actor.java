package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.core.network.Guard;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import fr.eriniumgroup.skyzer.domain.Domain;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.Plot;
import fr.eriniumgroup.skyzer.essentials.player.PlayerRecords;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Qui agit (E5.1).
 *
 * @param player joueur réel et connecté
 * @param id     joueur au nom de qui l'action se fait, connecté ou non
 * @param home   sans joueur : propriétaire du lieu d'où l'action vient ; {@code null} : inconnu, ou nature
 * @param source pour le journal de diagnostic
 */
public record Actor(@Nullable ServerPlayer player, @Nullable UUID id, @Nullable DomainOwner home, String source) {

    /** Domaine d'où sort une entité sans auteur (TNT, obus, wagon) ; posé à son apparition. */
    private static final String ORIGIN = "skyzer_beyond:origin";
    private static final String TENANT = "skyzer_beyond:origin_tenant";

    public static Actor unknown(String source) {
        return new Actor(null, null, null, source);
    }

    /** Machine posée ici : elle agit au nom du lieu. */
    public static Actor machine(Level level, BlockPos at, String source) {
        return new Actor(null, null, DomainIndex.ownerAt(level.dimension(), at), source);
    }

    public static Actor of(@Nullable Entity e) {
        return of(e, 0);
    }

    private static Actor of(@Nullable Entity e, int depth) {
        if (e == null) {
            return unknown("?");
        }
        String source = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
        if (e instanceof ServerPlayer p) {
            if (Guard.realPlayer(p)) {
                return new Actor(p, p.getUUID(), null, source);
            }
            String fake = p.getClass().getName();
            if (!(p instanceof FakePlayer)) {
                return unknown(fake);
            }
            // l'identité d'un joueur connu du serveur vaut ses droits ; sinon c'est une machine
            if (PlayerRecords.get(p.server).byId(p.getUUID()).isPresent()) {
                return new Actor(null, p.getUUID(), null, fake);
            }
            // un faux joueur se place souvent sur le bloc visé : la machine dont c'est le tour dit mieux d'où il vient
            Actor machine = depth < 4 ? MachineScope.actor(p.level(), fake) : null;
            return machine != null ? machine : machine(p.level(), p.blockPosition(), fake);
        }
        if (e instanceof OwnableEntity o && o.getOwnerUUID() != null) {
            return new Actor(null, o.getOwnerUUID(), null, source);
        }
        if (e instanceof TraceableEntity t && depth < 4) {
            Entity owner = t.getOwner();
            if (owner != null && owner != e) {
                return of(owner, depth + 1);
            }
        }
        // un wagon est recréé à chaque passage dans une zone chargée : seul le lieu d'assemblage ne change pas
        if (e instanceof AbstractContraptionEntity engine && engine.getContraption() != null && engine.getContraption().anchor != null) {
            return machine(e.level(), engine.getContraption().anchor, source);
        }
        return new Actor(null, null, home(e), source);
    }

    @Nullable
    private static DomainOwner home(Entity e) {
        CompoundTag data = e.getPersistentData();
        if (!data.hasUUID(ORIGIN)) {
            return null;
        }
        // sortie d'une Parcelle, elle reste à son occupant ; sinon au Domaine, même s'il a changé de mains
        if (data.hasUUID(TENANT)) {
            return DomainOwner.player(data.getUUID(TENANT));
        }
        Domain d = DomainIndex.byId(data.getUUID(ORIGIN));
        return d == null ? null : d.owner();
    }

    /** Retient d'où sort une entité non vivante : une fois lancée, elle garde l'origine de sa machine. */
    static void markOrigin(Entity e) {
        if (e instanceof LivingEntity || e.getPersistentData().hasUUID(ORIGIN)) {
            return;
        }
        Domain d = DomainIndex.at(e.level().dimension(), e.blockPosition());
        if (d != null) {
            e.getPersistentData().putUUID(ORIGIN, d.id());
            Plot plot = d.tenancy(e.blockPosition());
            if (plot != null && plot.holder() != null) {
                e.getPersistentData().putUUID(TENANT, plot.holder());
            }
        }
    }

    /** Ni joueur, ni machine d'un Domaine. */
    public boolean anonymous() {
        return id == null && home == null;
    }
}
