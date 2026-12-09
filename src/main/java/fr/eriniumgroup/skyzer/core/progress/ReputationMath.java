package fr.eriniumgroup.skyzer.core.progress;

/** Arithmétique pure de la réputation : somme saturée, plancher 0. */
public final class ReputationMath {

    private ReputationMath() {}

    public static long addClamped(long current, long delta) {
        long sum;
        try {
            sum = Math.addExact(current, delta);
        } catch (ArithmeticException e) {
            return delta > 0 ? Long.MAX_VALUE : 0;
        }
        return Math.max(0, sum);
    }
}
