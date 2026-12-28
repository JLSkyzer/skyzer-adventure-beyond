package fr.eriniumgroup.skyzer.chronicles.objective;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

/** Ce que les autres systèmes du mod annoncent aux Chroniques. */
public enum QuestEvent {
    BORNE_USED, SHOP_SOLD, SHOP_BOUGHT, CONTRACT_DONE, DAILY_CLAIMED, CREW_JOINED, DOMAIN_CREATED, CODEX_READ, RUIN_FOUND, RUIN_RESTORED,
    MINI_BOSS_DEFEATED, GUARDIAN_DEFEATED, MESSENGER_RECEIVED, STALL_OPENED, TRADE_DONE, CITY_QUARTER, CITY_BOSS;

    public static final Codec<QuestEvent> CODEC = Codec.STRING.comapFlatMap(s -> {
        for (QuestEvent e : values()) {
            if (e.id().equals(s)) {
                return DataResult.success(e);
            }
        }
        return DataResult.error(() -> "unknown event: " + s);
    }, QuestEvent::id);

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
