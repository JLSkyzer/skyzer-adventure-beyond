package fr.eriniumgroup.skyzer.vigie.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetworkAccessTest {

    private static final UUID MOI = new UUID(0, 1);
    private static final UUID AMI = new UUID(0, 2);
    private static final UUID AUTRE = new UUID(0, 3);
    private static final BiPredicate<UUID, UUID> SOLO = UUID::equals;
    private static final BiPredicate<UUID, UUID> EQUIPE = (a, b) -> a.equals(b) || (a.equals(MOI) && b.equals(AMI));

    @Test void sonPropreReseauSansControleur() {
        assertTrue(NetworkAccess.allowed(MOI, List.of(), Arrays.asList(MOI, null, MOI), SOLO));
    }

    @Test void leReseauDUnAutreEstRefuseMemeApresYAvoirPoseUnCable() {
        assertFalse(NetworkAccess.allowed(MOI, List.of(), List.of(AUTRE, AUTRE, MOI), SOLO));
        assertFalse(NetworkAccess.allowed(MOI, List.of(AUTRE), List.of(MOI, MOI, AUTRE), SOLO));
    }

    @Test void leControleurFaitAutorite() {
        assertTrue(NetworkAccess.allowed(MOI, List.of(MOI), List.of(MOI, AUTRE), SOLO));
        assertFalse(NetworkAccess.allowed(MOI, List.of(MOI, AUTRE), List.of(MOI), SOLO));
    }

    @Test void lEquipePartage() {
        assertTrue(NetworkAccess.allowed(MOI, List.of(AMI), List.of(AMI), EQUIPE));
        assertFalse(NetworkAccess.allowed(MOI, List.of(AMI), List.of(AMI), SOLO));
    }

    @Test void sansProprietaireConnuToutEstRefuse() {
        assertFalse(NetworkAccess.allowed(null, List.of(MOI), List.of(MOI), SOLO));
        assertFalse(NetworkAccess.allowed(MOI, Arrays.asList((UUID) null), Arrays.asList((UUID) null), SOLO));
        assertFalse(NetworkAccess.allowed(MOI, List.of(), List.of(), SOLO));
    }
}
