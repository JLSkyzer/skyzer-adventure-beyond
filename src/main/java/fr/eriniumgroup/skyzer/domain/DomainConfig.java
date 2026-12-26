package fr.eriniumgroup.skyzer.domain;

import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;
import java.util.function.Supplier;

/** Section {@code domain} du fichier serveur. Les accesseurs rendent le défaut tant que le fichier n'est pas chargé. */
public final class DomainConfig {

    public static ForgeConfigSpec.BooleanValue ENABLED;
    public static ForgeConfigSpec.LongValue BASE_CENTS;
    public static ForgeConfigSpec.DoubleValue STEP;
    public static ForgeConfigSpec.DoubleValue REFUND;
    public static ForgeConfigSpec.IntValue PLAYER_CHUNKS;
    public static ForgeConfigSpec.IntValue CREW_CHUNKS;
    public static ForgeConfigSpec.IntValue PLAYER_DOMAINS;
    public static ForgeConfigSpec.IntValue CREW_DOMAINS;
    public static ForgeConfigSpec.IntValue DISTANCE;
    public static ForgeConfigSpec.ConfigValue<List<? extends String>> FORBIDDEN_DIMS;
    public static ForgeConfigSpec.IntValue ORPHAN_DAYS;
    public static ForgeConfigSpec.IntValue BACKUP_DAYS;
    public static ForgeConfigSpec.BooleanValue UPKEEP;
    public static ForgeConfigSpec.LongValue UPKEEP_CENTS;
    public static ForgeConfigSpec.IntValue INACTIVE_DAYS;
    public static ForgeConfigSpec.DoubleValue UPGRADE_FACTOR;
    public static ForgeConfigSpec.IntValue ANCHOR_MINUTES;
    public static ForgeConfigSpec.IntValue ANCHOR_TOTAL;
    public static ForgeConfigSpec.IntValue MAX_PLOTS;

    private DomainConfig() {}

    public static void define(ForgeConfigSpec.Builder b) {
        b.push("domain");
        ENABLED = b.comment("Domaines. Faux : on ne peut plus en créer ni les agrandir, mais ceux qui existent restent protégés.")
                .define("enabled", true);
        BASE_CENTS = b.comment("Prix du premier chunk acheté au-delà du noyau (centimes, détruits).").defineInRange("chunkBaseCents", 10_000L, 0L, Money.MAX_CENTS);
        STEP = b.comment("Hausse par chunk déjà acheté : prix(n) = base × (1 + pas × n).").defineInRange("chunkStep", 0.05, 0.0, 10.0);
        REFUND = b.comment("Part du prix rendue quand on libère un chunk.").defineInRange("refundShare", 0.5, 0.0, 1.0);
        PLAYER_CHUNKS = b.comment("Chunks au plus pour un joueur, noyaux compris. Relevable par skyzer_beyond.domain.max_chunks.")
                .defineInRange("playerChunks", 64, 9, 10_000);
        CREW_CHUNKS = b.comment("Chunks au plus pour un Équipage, noyaux compris.").defineInRange("crewChunks", 256, 9, 10_000);
        PLAYER_DOMAINS = b.comment("Domaines au plus pour un joueur, avant-postes compris. Relevable par skyzer_beyond.domain.max_domains.")
                .defineInRange("playerDomains", 1, 0, 100);
        CREW_DOMAINS = b.comment("Domaines au plus pour un Équipage : un principal, le reste en avant-postes.").defineInRange("crewDomains", 3, 0, 100);
        DISTANCE = b.comment("Chunks libres à laisser entre deux Domaines qui ne sont pas alliés.").defineInRange("distance", 2, 0, 32);
        FORBIDDEN_DIMS = b.comment("Dimensions où aucun Domaine ne se crée.")
                .defineList("forbiddenDimensions", List.of(), o -> o instanceof String s && ResourceLocation.isValidResourceLocation(s));
        ORPHAN_DAYS = b.comment("Jours laissés aux Domaines qu'un Équipage dissous laisse en trop à son Capitaine.").defineInRange("orphanDays", 7, 1, 365);
        BACKUP_DAYS = b.comment("Jours pendant lesquels un Domaine libéré par le staff peut être rétabli.").defineInRange("backupDays", 30, 1, 365);
        UPKEEP = b.comment("Entretien hebdomadaire des chunks achetés. Toujours coupé en solo. Le temps ne compte que serveur allumé.")
                .define("upkeep", true);
        UPKEEP_CENTS = b.comment("Entretien d'un chunk acheté, par semaine (centimes, détruits). Le noyau est gratuit.")
                .defineInRange("upkeepCents", 500L, 0L, Money.MAX_CENTS);
        INACTIVE_DAYS = b.comment("Jours sans qu'aucun membre se connecte avant de libérer un Domaine, noyau compris. 0 : jamais.")
                .defineInRange("inactiveDays", 0, 0, 3650);
        UPGRADE_FACTOR = b.comment("Multiplie le prix en Éclats des améliorations de la Balise.").defineInRange("upgradeFactor", 1.0, 0.0, 100.0);
        ANCHOR_MINUTES = b.comment("Ancrage : minutes pendant lesquelles les chunks restent chargés après le départ du dernier membre.")
                .defineInRange("anchorMinutes", 30, 0, 10_080);
        ANCHOR_TOTAL = b.comment("Ancrage : chunks gardés chargés au plus sur tout le serveur.").defineInRange("anchorTotal", 512, 0, 10_000);
        MAX_PLOTS = b.comment("Parcelles au plus par Domaine.").defineInRange("maxPlots", 64, 0, 512);
        b.pop();
    }

    private static <T> T read(Supplier<T> value, T def) {
        try {
            return value == null ? def : value.get();
        } catch (IllegalStateException e) {
            return def;
        }
    }

    public static boolean enabled() {
        return read(ENABLED, true);
    }

    public static long baseCents() {
        return read(BASE_CENTS, 10_000L);
    }

    public static double step() {
        return read(STEP, 0.05);
    }

    public static double refundShare() {
        return read(REFUND, 0.5);
    }

    public static int maxChunks(boolean crew) {
        return crew ? read(CREW_CHUNKS, 256) : read(PLAYER_CHUNKS, 64);
    }

    public static int maxDomains(boolean crew) {
        return crew ? read(CREW_DOMAINS, 3) : read(PLAYER_DOMAINS, 1);
    }

    public static int distance() {
        return read(DISTANCE, 2);
    }

    public static boolean dimensionForbidden(ResourceLocation dim) {
        return DomainConfig.<List<? extends String>>read(FORBIDDEN_DIMS == null ? null : FORBIDDEN_DIMS::get, List.of()).contains(dim.toString());
    }

    public static long orphanMillis() {
        return read(ORPHAN_DAYS, 7) * 86_400_000L;
    }

    public static long backupMillis() {
        return read(BACKUP_DAYS, 30) * 86_400_000L;
    }

    public static boolean upkeep() {
        return read(UPKEEP, true);
    }

    public static long upkeepCents() {
        return read(UPKEEP_CENTS, 500L);
    }

    public static int inactiveDays() {
        return read(INACTIVE_DAYS, 0);
    }

    public static double upgradeFactor() {
        return read(UPGRADE_FACTOR, 1.0);
    }

    public static long anchorGraceMillis() {
        return read(ANCHOR_MINUTES, 30) * 60_000L;
    }

    public static int anchorTotal() {
        return read(ANCHOR_TOTAL, 512);
    }

    public static int maxPlots() {
        return read(MAX_PLOTS, 64);
    }
}
