package fr.eriniumgroup.skyzer.domain.beacon;

import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.domain.DomainOwner;
import fr.eriniumgroup.skyzer.domain.DomainResult;
import fr.eriniumgroup.skyzer.domain.DomainService;
import fr.eriniumgroup.skyzer.domain.net.DomainNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Balise en main : le contour visé s'affiche, vert ou rouge, avec ce qui gêne (E4.1). */
public final class BeaconPreview {

    private static final Set<UUID> SHOWN = new HashSet<>();

    private BeaconPreview() {}

    /** Ce qui empêche ce joueur de poser ici ; {@code null} : rien. */
    @Nullable
    public static DomainResult whyNot(ServerPlayer p, ServerLevel level, BlockPos pos, boolean crew) {
        DomainService s = DomainService.get(p.server);
        DomainOwner owner = s.ownerFor(p, crew);
        return owner == null ? DomainResult.fail("no_crew_right") : s.whyNotCreate(owner, level, pos);
    }

    /** Toutes les demi-secondes pour chaque joueur connecté. */
    public static void tick(ServerPlayer p) {
        ItemStack stack = p.getMainHandItem().getItem() instanceof DomainBeaconItem ? p.getMainHandItem() : p.getOffhandItem();
        if (!(stack.getItem() instanceof DomainBeaconItem)) {
            if (SHOWN.remove(p.getUUID())) {
                DomainNetwork.preview(p, null, false);
            }
            return;
        }
        HitResult aim = p.pick(5, 1, false);
        BlockPos at = aim instanceof BlockHitResult b && aim.getType() == HitResult.Type.BLOCK ? b.getBlockPos().relative(b.getDirection()) : p.blockPosition();
        DomainResult no = whyNot(p, p.serverLevel(), at, DomainBeaconItem.forCrew(stack));
        SHOWN.add(p.getUUID());
        DomainNetwork.preview(p, at, no == null);
        Component text = no == null ? Texts.tr("domain.beacon.ok").withStyle(ChatFormatting.GREEN) : no.text().withStyle(ChatFormatting.RED);
        p.displayClientMessage(text, true);
    }

    public static void forget(UUID player) {
        SHOWN.remove(player);
    }
}
