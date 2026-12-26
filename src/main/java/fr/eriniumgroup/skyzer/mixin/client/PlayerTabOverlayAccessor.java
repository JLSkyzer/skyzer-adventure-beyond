package fr.eriniumgroup.skyzer.mixin.client;

import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** L'en-tête, le pied et l'ordre des joueurs, tels que le serveur les a donnés. */
@Mixin(PlayerTabOverlay.class)
public interface PlayerTabOverlayAccessor {

    @Accessor("header")
    Component skyzer$header();

    @Accessor("footer")
    Component skyzer$footer();

    @Invoker("getPlayerInfos")
    List<PlayerInfo> skyzer$players();
}
