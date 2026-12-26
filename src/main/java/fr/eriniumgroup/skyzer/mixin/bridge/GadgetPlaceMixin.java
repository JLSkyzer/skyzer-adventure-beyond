package fr.eriniumgroup.skyzer.mixin.bridge;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.level.BlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Building Gadgets demande la permission pour une position relative au bloc visé, donc toujours près de l'origine du
 * monde : aucune protection ne voit le vrai bloc, et une zone gardée à l'origine interdit le gadget partout.
 */
@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.util.BuildingUtils", remap = false)
public abstract class GadgetPlaceMixin {

    @Redirect(method = "build", at = @At(value = "INVOKE", target = "Lcom/direwolf20/buildinggadgets2/util/EventHelpers;mayPlace(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;)Z"), remap = false)
    private static boolean skyzer$placeThere(Level l, Player p, BlockPos relative, Level level, Player player, ArrayList<?> blocks, BlockPos origin, ItemStack gadget, boolean needItems) {
        return skyzer$mayPlace(l, p, relative.offset(origin));
    }

    @Redirect(method = "exchange", at = @At(value = "INVOKE", target = "Lcom/direwolf20/buildinggadgets2/util/EventHelpers;mayExchange(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;)Z"), remap = false)
    private static boolean skyzer$exchangeThere(Level l, Player p, BlockPos relative, Level level, Player player, ArrayList<?> blocks, BlockPos origin, ItemStack gadget, boolean needItems, boolean returnItems) {
        BlockPos pos = relative.offset(origin);
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l, pos, l.getBlockState(pos), p)) && skyzer$mayPlace(l, p, pos);
    }

    @Unique
    private static boolean skyzer$mayPlace(Level level, Player player, BlockPos pos) {
        BlockState there = level.getBlockState(pos);
        return level.mayInteract(player, pos)
                && !MinecraftForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(level.dimension(), level, pos), there, player));
    }
}
