package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.domain.DomainAction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Qui est en train d'agir, quand l'action elle-même ne le dit pas : le bloc ou l'entité dont c'est le tour. Beaucoup de
 * mods cassent un bloc sans événement et sans dire d'où. Fil du serveur seulement ; ailleurs, l'origine est inconnue.
 */
public final class MachineScope {

    @Nullable
    private static BlockEntity block;
    @Nullable
    private static Entity entity;
    /** Acteur annoncé par un pont : joueur, ou véhicule d'un mod qui n'est pas une entité du jeu. */
    @Nullable
    private static Object announced;

    private MachineScope() {}

    public static void block(@Nullable BlockEntity be) {
        block = be;
    }

    public static void entity(@Nullable Entity e) {
        entity = e;
    }

    /** @return l'acteur annoncé jusque-là, à remettre ensuite */
    @Nullable
    public static Object announce(@Nullable Object actor) {
        Object before = announced;
        announced = actor;
        return before;
    }

    /** L'entité dont c'est le tour, sur le fil du serveur. */
    @Nullable
    static Entity acting() {
        return entity != null && here(entity.level()) ? entity : null;
    }

    private static boolean here(Level level) {
        return level.getServer() != null && level.getServer().isSameThread();
    }

    /** Le bloc dont c'est le tour, s'il est dans ce monde. */
    @Nullable
    public static BlockEntity ticking(Level level) {
        return block != null && here(level) && block.getLevel() == level ? block : null;
    }

    /** Une machine, une entité ou un véhicule agit en ce moment. */
    public static boolean active() {
        return block != null || entity != null || announced != null;
    }

    /** L'acteur du moment ; {@code null} si personne n'est annoncé. */
    @Nullable
    static Actor actor(Level level, String source) {
        if (!here(level)) {
            return null;
        }
        if (announced != null && !(announced instanceof FakePlayer)) {
            Entity driver = announced instanceof Entity e ? e : ModBridge.driver(announced);
            return driver == null ? Actor.unknown(source) : Actor.of(driver);
        }
        if (block != null && block.getLevel() == level) {
            return Actor.machine(level, block.getBlockPos(), source);
        }
        return entity != null ? Actor.of(entity) : null;
    }

    /** L'acteur du moment peut-il faire cela ici ? Inconnu : non, dans tout Domaine. */
    public static boolean allows(Level level, BlockPos to, DomainAction action, String source) {
        if (TerrainGuard.free(level, to)) {
            return true;
        }
        BlockEntity machine = announced == null ? ticking(level) : null;
        if (machine != null) {
            return TerrainGuard.machine(level, machine.getBlockPos(), to, action, source);
        }
        Actor actor = actor(level, source);
        return TerrainGuard.allows(level, to, actor == null ? Actor.unknown(source) : actor, action);
    }
}
