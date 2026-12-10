package fr.eriniumgroup.skyzer.client.codex;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.codex.CodexContent;
import fr.eriniumgroup.skyzer.codex.CodexFragmentItem;
import fr.eriniumgroup.skyzer.codex.CodexIndex;
import fr.eriniumgroup.skyzer.codex.CodexText;
import fr.eriniumgroup.skyzer.codex.CodexTheme;
import fr.eriniumgroup.skyzer.codex.ResonanceCompassItem;
import fr.eriniumgroup.skyzer.codex.daily.AutelRecompensesBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.Map;

/** Client du Codex : apparence des fragments, aiguille de la Boussole, rendu de l'Autel. */
public final class CodexClientSetup {

    private CodexClientSetup() {}

    public static void init(IEventBus modBus) {
        CodexText.setClientLocale(() -> Minecraft.getInstance().getLanguageManager().getSelected());
        AutelRecompensesBlockEntity.setReadySupplier(DailyClientState::claimable);
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(CodexClientSetup::properties));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(CodexContent.AUTEL_BE.get(), c -> new AutelRenderer()));
        MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            CodexIndex.receive(Map.of());
            DailyClientState.clear();
        });
    }

    private static void properties() {
        ItemProperties.register(CodexContent.FRAGMENT.get(), new ResourceLocation(SkyzerBeyond.MOD_ID, "theme"),
                (stack, level, entity, seed) -> CodexFragmentItem.ref(stack)
                        .flatMap(r -> CodexIndex.get(r.collection()))
                        .map(entry -> entry.theme()).orElse(CodexTheme.NEUTRE).predicate());
        // sans cible (ou dans une autre dimension), l'aiguille tourne comme celle d'une boussole vanilla
        ItemProperties.register(CodexContent.RESONANCE_COMPASS.get(), new ResourceLocation("angle"),
                new CompassItemPropertyFunction((level, stack, entity) -> ResonanceCompassItem.target(stack)));
    }
}
