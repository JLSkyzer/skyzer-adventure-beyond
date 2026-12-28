package fr.eriniumgroup.skyzer.chronicles.network;

import fr.eriniumgroup.skyzer.chronicles.ChronicleRepository;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.book.BookJson;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.objective.Objective;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestProgress;
import fr.eriniumgroup.skyzer.chronicles.progress.QuestStatus;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Canal « chronicles » : le toast de quête accomplie, envoyé à l'équipe, et la quête que chacun suit. */
public final class ChroniclesNetwork implements ChroniclesService.Listener {

    private static PacketRegistrar packets;

    public static void init() {
        packets = new PacketRegistrar(SkyzerNetwork.channel("chronicles", "2"));
        packets.toClient(QuestToastPacket.class, QuestToastPacket::encode, QuestToastPacket::decode,
                m -> fr.eriniumgroup.skyzer.client.chronicles.ChroniclesClientPackets.toast(m));
        packets.toClient(FollowPacket.class, FollowPacket::encode, FollowPacket::decode,
                m -> fr.eriniumgroup.skyzer.client.chronicles.FollowOverlay.show(m));
        ChroniclesService.addListener(new ChroniclesNetwork());
    }

    /** Envoie la quête suivie telle qu'elle est maintenant ; réclamée, supprimée ou recachée, elle n'est plus suivie. */
    public static void follow(ServerPlayer p) {
        ChroniclesService service = ChroniclesService.get(p.server);
        String id = service.followed(p.getUUID());
        packets.send(p, id == null ? FollowPacket.NONE : of(p, service, id));
    }

    private static FollowPacket of(ServerPlayer p, ChroniclesService service, String id) {
        Quest q = ChronicleRepository.get().definitions().quests().get(id);
        QuestStatus status = service.status(p.getUUID(), id);
        boolean claimable = service.claimable(p.getUUID(), id);
        if (q == null || !status.active() && !claimable) {
            if (status != QuestStatus.LOCKED) {
                service.follow(p.getUUID(), null);
            }
            return FollowPacket.NONE;
        }
        QuestProgress progress = service.progress(p.getUUID(), id);
        List<FollowPacket.Line> lines = new ArrayList<>();
        for (int i = 0; i < q.objectives().size() && !claimable; i++) {
            Objective o = q.objectives().get(i);
            lines.add(new FollowPacket.Line(BookJson.goal(p, o), progress == null || progress.complete ? 0
                    : Math.min(o.required(), progress.counter(i)), o.required()));
        }
        return new FollowPacket(q.title().toComponent(ChroniclesService.lang(p)), icon(q), lines, claimable);
    }

    private static ItemStack icon(Quest quest) {
        Item item = ForgeRegistries.ITEMS.getValue(quest.icon().item());
        ItemStack icon = new ItemStack(item == null || item == Items.AIR ? Items.BOOK : item);
        quest.icon().nbt().ifPresent(n -> icon.setTag(n.copy()));
        return icon;
    }

    @Override
    public void changed(MinecraftServer server, UUID teamKey, Set<String> quests) {
        for (ServerPlayer p : TeamResolvers.active().onlineMembers(server, teamKey)) {
            String id = ChroniclesService.get(server).followed(p.getUUID());
            if (id != null && quests.contains(id)) {
                follow(p);
            }
        }
    }

    @Override
    public void teamChanged(MinecraftServer server, UUID player) {
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) {
            follow(p);
        }
    }

    @Override
    public void completed(MinecraftServer server, UUID teamKey, Quest quest) {
        for (ServerPlayer p : TeamResolvers.active().onlineMembers(server, teamKey)) {
            Component title = quest.title().toComponent(ChroniclesService.lang(p));
            packets.send(p, new QuestToastPacket(quest.id(), Component.Serializer.toJson(title), icon(quest),
                    QuestToastPacket.KIND_QUEST));
        }
    }
}
