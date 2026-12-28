package fr.eriniumgroup.skyzer.world.guardian;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/** Coups qui ne comptent pas contre un boss : ceux de qui se tient hors de l'arène, et ceux que personne ne porte. */
public final class BossShield {

    private BossShield() {}

    /** @param inside ce lieu est-il dans l'arène ? */
    public static boolean ignores(DamageSource source, Predicate<Vec3> inside) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        Entity by = source.getEntity();
        if (by == null) {
            Entity direct = source.getDirectEntity();
            return direct instanceof Projectile || direct instanceof PrimedTnt;
        }
        return !inside.test(by.position());
    }
}
