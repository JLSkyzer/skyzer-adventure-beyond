package fr.eriniumgroup.skyzer.chronicles.network;

import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import fr.eriniumgroup.skyzer.chronicles.model.Quest;
import fr.eriniumgroup.skyzer.chronicles.team.TeamResolvers;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.economy.Money;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Locale;
import java.util.UUID;

/** Canal « chronicles » : le toast de quête accomplie, envoyé à l'équipe. */
public final class ChroniclesNetwork implements ChroniclesService.Listener {

    private static PacketRegistrar packets;

    public static void init() {
        packets = new PacketRegistrar(SkyzerNetwork.channel("chronicles", "1"));
        packets.toClient(QuestToastPacket.class, QuestToastPacket::encode, QuestToastPacket::decode,
                m -> fr.eriniumgroup.skyzer.client.chronicles.ChroniclesClientPackets.toast(m));
        ChroniclesService.addListener(new ChroniclesNetwork());
    }

    @Override
    public void completed(MinecraftServer server, UUID teamKey, Quest quest) {
        for (ServerPlayer p : TeamResolvers.active().onlineMembers(server, teamKey)) {
            Locale locale = Money.locale(p);
            Component title = quest.title().toComponent("fr".equals(locale.getLanguage()) ? "fr_fr" : "en_us");
            Item item = ForgeRegistries.ITEMS.getValue(quest.icon().item());
            ItemStack icon = new ItemStack(item == null || item == Items.AIR ? Items.BOOK : item);
            quest.icon().nbt().ifPresent(n -> icon.setTag(n.copy()));
            packets.send(p, new QuestToastPacket(quest.id(), Component.Serializer.toJson(title), icon,
                    QuestToastPacket.KIND_QUEST));
        }
    }
}
