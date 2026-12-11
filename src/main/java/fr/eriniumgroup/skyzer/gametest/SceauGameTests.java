package fr.eriniumgroup.skyzer.gametest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import fr.eriniumgroup.skyzer.sceau.SceauRules;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import fr.eriniumgroup.skyzer.sceau.account.SceauAccount;
import fr.eriniumgroup.skyzer.sceau.crypto.Credentials;
import fr.eriniumgroup.skyzer.sceau.policy.IpGuard;
import fr.eriniumgroup.skyzer.sceau.policy.SceauGate;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/** Sceau : commandes staff et événement d'entrée (M1, tâche 4). */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SceauGameTests {

    private SceauGameTests() {}

    private static final byte[] STORED = new byte[32], SERVER = new byte[32];

    static {
        Arrays.fill(STORED, (byte) 0x41);
        Arrays.fill(SERVER, (byte) 0x42);
    }

    private static SceauState fresh() {
        try {
            return SceauState.openForTest(Files.createTempDirectory("sceau-test"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static SceauAccount account(String name) {
        return new SceauAccount(name, UUID.nameUUIDFromBytes(name.getBytes()),
                Optional.of(new Credentials(new byte[16], 210_000, STORED, SERVER)), 1_000, "1.2.3.4", 2_000, 3_000, "1.2.3.4");
    }

    private static List<String> run(GameTestHelper h, String command) {
        MinecraftServer server = h.getLevel().getServer();
        List<String> out = new ArrayList<>();
        CommandSource capture = new CommandSource() {
            @Override
            public void sendSystemMessage(Component c) {
                out.add(c.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack src = new CommandSourceStack(capture, Vec3.ZERO, Vec2.ZERO, h.getLevel(), 4, "test",
                Component.literal("test"), server, null);
        server.getCommands().performPrefixedCommand(src, command);
        return out;
    }

    @GameTest(template = "empty3x3x3")
    public static void resetEffaceLesIdentifiantsEtGardeLePseudo(GameTestHelper h) {
        SceauState st = fresh();
        st.accounts().put(account("Steve"));
        run(h, "sceau reset steve");
        SceauAccount a = st.accounts().byName("Steve").orElseThrow();
        if (a.credentials().isPresent()) {
            h.fail("identifiants encore là");
        }
        SceauGate.Decision d = SceauGate.decide("steve", "1.2.3.4", 0, Optional.of(a), 0, false,
                new IpGuard.Status(false, 0, 0), false, SceauRules.defaults());
        if (d.outcome() != SceauGate.Outcome.REFUSE_NAME_CASE) {
            h.fail("le pseudo n'est plus verrouillé : " + d.outcome());
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void evenementPublieQuandSceauInactif(GameTestHelper h) {
        List<SceauAuthenticatedEvent> recus = new ArrayList<>();
        Consumer<SceauAuthenticatedEvent> l = recus::add;
        MinecraftForge.EVENT_BUS.addListener(net.minecraftforge.eventbus.api.EventPriority.NORMAL, false, SceauAuthenticatedEvent.class, l);
        ServerPlayer p;
        try {
            p = TestPlayers.join(h, "SansSceau");
        } finally {
            MinecraftForge.EVENT_BUS.unregister(l);
        }
        try {
            if (recus.size() != 1 || recus.get(0).getPlayer() != p) {
                h.fail("événements reçus : " + recus.size());
            }
            SceauAuthenticatedEvent e = recus.get(0);
            if (e.sceauActive() || e.isNewAccount() || e.viaSession()) {
                h.fail("drapeaux du mode inactif incorrects");
            }
        } finally {
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void unregisterLibereLePseudo(GameTestHelper h) {
        SceauState st = fresh();
        st.accounts().put(account("Steve"));
        run(h, "sceau unregister Steve");
        if (st.accounts().byName("steve").isPresent()) {
            h.fail("le compte existe encore");
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void infoNAfficheAucunOctetDeCle(GameTestHelper h) {
        SceauState st = fresh();
        st.accounts().put(account("Steve"));
        List<String> lines = run(h, "sceau info Steve");
        String stored = Base64.getEncoder().encodeToString(STORED), server = Base64.getEncoder().encodeToString(SERVER);
        if (lines.isEmpty()) {
            h.fail("aucune ligne affichée");
        }
        for (String s : lines) {
            if (s.contains(stored) || s.contains(server)) {
                h.fail("une clé apparaît : " + s);
            }
        }
        h.succeed();
    }

    private static SceauAccount real(String name, String pw) {
        byte[] salt = new byte[16];
        Arrays.fill(salt, (byte) 7);
        return new SceauAccount(name, TestPlayers.offlineUuid(name),
                Optional.of(fr.eriniumgroup.skyzer.sceau.crypto.ScramClient.register(pw, salt, 210_000)), 1, "1.2.3.4", 1, 1, "1.2.3.4");
    }

    private static fr.eriniumgroup.skyzer.sceau.net.Msgs.C2SChange answer(fr.eriniumgroup.skyzer.sceau.net.Msgs.S2CChangeChallenge ch,
                                                                         String name, String current, String neu) {
        byte[] nonce = new byte[32];
        Arrays.fill(nonce, (byte) 9);
        var proof = fr.eriniumgroup.skyzer.sceau.crypto.ScramClient.prove(current, name, ch.salt(), ch.iterations(), ch.serverNonce(), nonce);
        var c = fr.eriniumgroup.skyzer.sceau.crypto.ScramClient.register(neu, ch.newSalt(), ch.newIterations());
        return new fr.eriniumgroup.skyzer.sceau.net.Msgs.C2SChange(nonce, proof.clientProof(), c.storedKey(), c.serverKey());
    }

    private static boolean passes(SceauAccount a, String pw) {
        var c = a.credentials().orElseThrow();
        byte[] sn = new byte[32], cn = new byte[32];
        var p = fr.eriniumgroup.skyzer.sceau.crypto.ScramClient.prove(pw, a.name(), c.salt(), c.iterations(), sn, cn);
        return fr.eriniumgroup.skyzer.sceau.crypto.ScramMath.verifyProof(c.storedKey(),
                fr.eriniumgroup.skyzer.sceau.crypto.ScramMath.authMessage(a.name(), c.salt(), c.iterations(), sn, cn), p.clientProof());
    }

    @GameTest(template = "empty3x3x3")
    public static void changementDeMotDePasseAccepte(GameTestHelper h) {
        SceauState st = fresh();
        st.accounts().put(real("Steve", "ancien"));
        ServerPlayer p = TestPlayers.join(h, "Steve");
        try {
            var ch = fr.eriniumgroup.skyzer.sceau.net.ChangeService.begin(p, "", 0).orElseThrow();
            var out = fr.eriniumgroup.skyzer.sceau.net.ChangeService.handle(p, "1.2.3.4", answer(ch, "Steve", "ancien", "nouveau1"), 1);
            if (!out.result().ok()) {
                h.fail("changement refusé : " + out.result().key());
            }
            SceauAccount a = st.accounts().byName("Steve").orElseThrow();
            if (!passes(a, "nouveau1") || passes(a, "ancien")) {
                h.fail("les identifiants ne reflètent pas le changement");
            }
        } finally {
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void changementAvecMauvaisAncienRefuse(GameTestHelper h) {
        SceauState st = fresh();
        st.accounts().put(real("Steve", "ancien"));
        ServerPlayer p = TestPlayers.join(h, "Steve");
        try {
            var ch = fr.eriniumgroup.skyzer.sceau.net.ChangeService.begin(p, "", 0).orElseThrow();
            var out = fr.eriniumgroup.skyzer.sceau.net.ChangeService.handle(p, "1.2.3.4", answer(ch, "Steve", "faux", "nouveau1"), 1);
            if (out.result().ok() || !passes(st.accounts().byName("Steve").orElseThrow(), "ancien")) {
                h.fail("un mauvais ancien mot de passe a modifié le compte");
            }
        } finally {
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty3x3x3")
    public static void defiReutiliseRefuse(GameTestHelper h) {
        SceauState st = fresh();
        st.accounts().put(real("Steve", "ancien"));
        ServerPlayer p = TestPlayers.join(h, "Steve");
        try {
            var ch = fr.eriniumgroup.skyzer.sceau.net.ChangeService.begin(p, "", 0).orElseThrow();
            var m = answer(ch, "Steve", "ancien", "nouveau1");
            fr.eriniumgroup.skyzer.sceau.net.ChangeService.handle(p, "1.2.3.4", m, 1);
            if (fr.eriniumgroup.skyzer.sceau.net.ChangeService.handle(p, "1.2.3.4", m, 2).result().ok()) {
                h.fail("le défi a servi deux fois");
            }
        } finally {
            TestPlayers.leave(p);
        }
        h.succeed();
    }

    /** Vu sur le pack le 11/12 : « délai dépassé », puis le joueur entrait quand même avant d'être coupé. */
    @GameTest(template = "empty3x3x3")
    public static void refusPourDelaiNeTerminePasLaConnexion(GameTestHelper h) {
        SceauState st = fresh();
        var connexion = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connexion);
        long maintenant = System.currentTimeMillis();
        var decision = SceauGate.decide("Intrus", "1.2.3.4", maintenant, Optional.empty(), 0, false,
                st.ipGuard().status("1.2.3.4"), false, fr.eriniumgroup.skyzer.sceau.SceauConfig.rules());
        var negociation = new java.util.concurrent.CompletableFuture<Void>();
        var attentes = fr.eriniumgroup.skyzer.sceau.login.PendingLogins.get();
        attentes.start(connexion, new com.mojang.authlib.GameProfile(null, "Intrus"), decision, negociation);
        attentes.tick(maintenant + 3_600_000);
        h.assertTrue(!negociation.isDone(), "un refus ne doit pas laisser la connexion se terminer");
        h.succeed();
    }
}
