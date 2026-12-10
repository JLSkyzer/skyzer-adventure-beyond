package fr.eriniumgroup.skyzer.space.moon;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.SpaceContent;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/**
 * Épave de Messager. Clic droit : démontée une fois, elle devient une carcasse sans butin. Elle ne se lâche jamais
 * elle-même (sa table de bloc renvoie à la même table de butin) : un seul butin par épave, quel que soit le geste.
 */
public class MessengerWreckBlock extends Block {

    public static final ResourceLocation LOOT = SkyzerBeyond.id("gameplay/messenger_wreck");

    public MessengerWreckBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer p) || p instanceof FakePlayer || p.isSpectator() || !p.mayBuild()) {
            return InteractionResult.FAIL;
        }
        ServerLevel server = (ServerLevel) level;
        // la carcasse d'abord : un second clic ne trouve plus rien
        server.setBlock(pos, SpaceContent.MESSENGER_WRECK_DEBRIS.get().defaultBlockState(), Block.UPDATE_ALL);
        LootParams params = new LootParams.Builder(server)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.THIS_ENTITY, p)
                .withLuck(p.getLuck())
                .create(LootContextParamSets.CHEST);
        for (ItemStack stack : server.getServer().getLootData().getLootTable(LOOT).getRandomItems(params)) {
            Block.popResource(server, pos.above(), stack);
        }
        server.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1f, 0.7f);
        return InteractionResult.CONSUME;
    }
}
