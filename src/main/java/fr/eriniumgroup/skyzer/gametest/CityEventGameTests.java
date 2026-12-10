package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.event.FrostStormEvent;
import fr.eriniumgroup.skyzer.space.city.event.ResonanceEvent;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Cité Figée (M17) : événements et survie des créatures. */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CityEventGameTests {

    private CityEventGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "m17Mobs")
    public static void lesCreaturesDeLaCiteSurviventSansAir(GameTestHelper h) {
        TagKey<EntityType<?>> tag = TagKey.create(Registries.ENTITY_TYPE,
                new ResourceLocation("ad_astra", "lives_without_oxygen"));
        for (EntityType<?> type : List.of(CityContent.ECHO.get(), CityContent.VOID_RAY.get(),
                CityContent.CRYSTAL_GRAZER.get(), CityContent.FROST_WARDEN.get(), CityContent.ELITE_SENTINEL.get())) {
            h.assertTrue(type.is(tag), "étouffe : " + EntityType.getKey(type));
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3", batch = "m17Tempete")
    public static void aucunEvenementDansUneCiteVide(GameTestHelper h) {
        ServerLevel city = h.getLevel().getServer().getLevel(SkyzerDimensions.FROZEN_CITY);
        h.assertTrue(city != null && city.players().isEmpty(), "la Cité devrait être vide");
        FrostStormEvent.INSTANCE.start(city);
        ResonanceEvent.INSTANCE.start(city);
        h.assertTrue(!FrostStormEvent.INSTANCE.running() && !ResonanceEvent.INSTANCE.running(),
                "événement lancé sans joueur");
        h.succeed();
    }
}
