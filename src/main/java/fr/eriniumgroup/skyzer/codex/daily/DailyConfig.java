package fr.eriniumgroup.skyzer.codex.daily;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexConfig;
import fr.eriniumgroup.skyzer.core.config.DataDir;
import fr.eriniumgroup.skyzer.economy.reward.ItemReward;
import fr.eriniumgroup.skyzer.economy.reward.Reward;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

/** Réglages de la récompense de connexion : section {@code codex.daily} et {@code daily_rewards.json}. */
public final class DailyConfig {

    private static final String FILE = "daily_rewards.json";
    private static final String DEFAULT = "/defaults/skyzer_beyond/" + FILE;

    private static volatile DailyRewards rewards;

    private DailyConfig() {}

    public static DailyRewards rewards() {
        DailyRewards r = rewards;
        if (r == null) {
            r = shipped();
            rewards = r;
        }
        return r;
    }

    /** @return les erreurs, vide si tout va bien ; un fichier refusé laisse les récompenses précédentes */
    public static synchronized List<String> reload() {
        checkTimes();
        try {
            DailyRewards read = DailyRewards.parse(
                    Files.readString(DataDir.root().resolve(FILE), StandardCharsets.UTF_8));
            // un objet inconnu serait « donné » sans rien donner : le fichier est refusé
            for (List<Reward> day : read.days()) {
                for (Reward r : day) {
                    if (r instanceof ItemReward item && !ForgeRegistries.ITEMS.containsKey(item.item())) {
                        throw new IllegalArgumentException("objet inconnu : " + item.item());
                    }
                }
            }
            rewards = read;
            return List.of();
        } catch (IOException | RuntimeException e) {
            SkyzerBeyond.LOGGER.error("[Connexion] {} refusé : {} ; {}", FILE, e.getMessage(),
                    rewards != null ? "les récompenses précédentes restent" : "récompenses par défaut");
            rewards();
            return List.of(FILE + " : " + e.getMessage());
        }
    }

    static DailyRewards shipped() {
        try (InputStream in = DailyConfig.class.getResourceAsStream(DEFAULT)) {
            return DailyRewards.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(DEFAULT, e);
        }
    }

    public static LocalTime resetTime() {
        try {
            return LocalTime.parse(CodexConfig.get(CodexConfig.DAILY_RESET_TIME, "06:00"));
        } catch (DateTimeException e) {
            return LocalTime.of(6, 0);
        }
    }

    public static ZoneId zone() {
        String id = CodexConfig.get(CodexConfig.DAILY_TIMEZONE, "");
        try {
            return id.isBlank() ? ZoneId.systemDefault() : ZoneId.of(id.strip());
        } catch (DateTimeException e) {
            return ZoneId.systemDefault();
        }
    }

    private static void checkTimes() {
        String time = CodexConfig.get(CodexConfig.DAILY_RESET_TIME, "06:00");
        String zone = CodexConfig.get(CodexConfig.DAILY_TIMEZONE, "");
        try {
            LocalTime.parse(time);
        } catch (DateTimeException e) {
            SkyzerBeyond.LOGGER.error("[Connexion] reset_time illisible : « {} » ; 06:00 utilisé", time);
        }
        try {
            if (!zone.isBlank()) {
                ZoneId.of(zone.strip());
            }
        } catch (DateTimeException e) {
            SkyzerBeyond.LOGGER.error("[Connexion] timezone inconnue : « {} » ; celle du serveur utilisée", zone);
        }
    }
}
