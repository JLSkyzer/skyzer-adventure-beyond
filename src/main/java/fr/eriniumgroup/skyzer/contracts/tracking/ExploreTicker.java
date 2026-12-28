package fr.eriniumgroup.skyzer.contracts.tracking;

import fr.eriniumgroup.skyzer.contracts.ContractService;
import fr.eriniumgroup.skyzer.contracts.ContractsConfig;
import fr.eriniumgroup.skyzer.contracts.model.Contract;
import fr.eriniumgroup.skyzer.contracts.model.ContractType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Contrats d'exploration : contrôle espacé, sans jamais charger de chunk. */
public final class ExploreTicker {

    private static final int REMINDER_TICKS = 200;

    private ExploreTicker() {}

    public static void onTick(TickEvent.ServerTickEvent event) {
        int interval = ContractsConfig.get(ContractsConfig.EXPLORE_CHECK_INTERVAL_TICKS, 20);
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % interval != 0
                || !ContractsConfig.enabled() || event.getServer().getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        ContractService service = ContractService.get(event.getServer());
        for (ServerPlayer p : List.copyOf(event.getServer().getPlayerList().getPlayers())) {
            check(service, p);
            if (event.getServer().getTickCount() % REMINDER_TICKS < interval) {
                service.remind(p, ContractsConfig.get(ContractsConfig.REMINDER_MINUTES, 30));
            }
        }
    }

    /** Un contrôle pour un joueur. */
    public static void check(ContractService service, ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive()) {
            return;
        }
        List<Contract> wanted = service.activeExploration(p);
        if (wanted.isEmpty()) {
            return;
        }
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        if (!level.hasChunkAt(pos)) {
            return;
        }
        for (Contract c : wanted) {
            if (reached(level, pos, c)) {
                service.addProgress(p, ContractType.EXPLORE, c.kind, c.target, 1);
            }
        }
    }

    /** Dimension, biome et structures où le joueur se trouve : une exploration y serait remplie d'avance. */
    public static Set<String> here(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos pos = p.blockPosition();
        Set<String> out = new HashSet<>();
        out.add(level.dimension().location().toString());
        if (!level.hasChunkAt(pos)) {
            return out;
        }
        level.getBiome(pos).unwrapKey().ifPresent(k -> out.add(k.location().toString()));
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        level.structureManager().getAllStructuresAt(pos).keySet().forEach(structure -> {
            if (level.structureManager().getStructureWithPieceAt(pos, structure).isValid()) {
                ResourceLocation id = registry.getKey(structure);
                if (id != null) {
                    out.add(id.toString());
                }
            }
        });
        return out;
    }

    private static boolean reached(ServerLevel level, BlockPos pos, Contract c) {
        ResourceLocation id = ResourceLocation.tryParse(c.target);
        if (id == null) {
            return false;
        }
        return switch (c.kind) {
            case DIMENSION -> level.dimension().location().equals(id);
            case BIOME -> level.getBiome(pos).is(ResourceKey.create(Registries.BIOME, id));
            case STRUCTURE -> level.structureManager()
                    .getStructureWithPieceAt(pos, ResourceKey.create(Registries.STRUCTURE, id)).isValid();
            default -> false;
        };
    }
}
