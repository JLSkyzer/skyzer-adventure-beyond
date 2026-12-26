package fr.eriniumgroup.skyzer.warehouse.porter;

/**
 * Posture d'un robot à un instant.
 *
 * @param x      centre de la case de rail (y : bas de la case)
 * @param yaw    lacet du chariot, en degrés
 * @param mast   niveau de la tête, en blocs au-dessus de la case (0 à 15)
 * @param armYaw lacet de la tête, en degrés
 * @param arm    bras : 0 replié, 1 collé au bloc
 */
public record Pose(double x, double y, double z, float yaw, float mast, float armYaw, float arm) {

    public Pose at(double nx, double ny, double nz) {
        return new Pose(nx, ny, nz, yaw, mast, armYaw, arm);
    }

    public Pose turned(float newYaw, float newArmYaw) {
        return new Pose(x, y, z, newYaw, mast, newArmYaw, arm);
    }

    public Pose raised(float newMast, float newArmYaw) {
        return new Pose(x, y, z, yaw, newMast, newArmYaw, arm);
    }

    public Pose reach(float newArm) {
        return new Pose(x, y, z, yaw, mast, armYaw, newArm);
    }

    /** Écart le plus court entre deux angles, entre -180 et 180. */
    public static float turnBetween(float from, float to) {
        float d = (to - from) % 360;
        return d > 180 ? d - 360 : d < -180 ? d + 360 : d;
    }
}
