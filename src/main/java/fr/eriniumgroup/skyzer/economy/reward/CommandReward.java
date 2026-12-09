package fr.eriniumgroup.skyzer.economy.reward;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Locale;

/** Commande exécutée par le serveur (niveau 4, muette) ; {@code {player}} et {@code {uuid}} sont remplacés. */
public record CommandReward(String command) implements Reward {

    public static final Codec<CommandReward> CODEC = RecordCodecBuilder.<CommandReward>mapCodec(i -> i.group(
            Codec.STRING.flatXmap(s -> s.isBlank() || s.length() > 256 ? DataResult.<String>error(() -> "commande vide ou trop longue")
                    : DataResult.success(s), DataResult::success).fieldOf("command").forGetter(CommandReward::command))
            .apply(i, CommandReward::new)).codec();

    @Override
    public String type() {
        return "command";
    }

    @Override
    public void apply(ServerPlayer player, RewardContext ctx) {
        String cmd = command.replace("{player}", player.getGameProfile().getName()).replace("{uuid}", player.getUUID().toString());
        SkyzerBeyond.LOGGER.info("[skyzer_beyond] récompense par commande ({}) : {}", ctx.ref(), cmd);
        var src = player.server.createCommandSourceStack().withPermission(4).withSuppressedOutput()
                .withPosition(player.position()).withLevel(player.serverLevel());
        player.server.getCommands().performPrefixedCommand(src, cmd);
    }

    @Override
    public Component describe(Locale locale) {
        return Component.translatable("skyzer_beyond.economy.reward.command");
    }

    @Override
    public ItemStack icon() {
        return new ItemStack(Items.COMMAND_BLOCK);
    }
}
