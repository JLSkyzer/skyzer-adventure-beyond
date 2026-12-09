package fr.eriniumgroup.skyzer.spawn.site;

/** Les structures importantes (villages, cités, etc.) que le spawn évite. */
@FunctionalInterface
public interface StructureProbe {
    boolean hasMajorStart(int chunkX, int chunkZ);
}
