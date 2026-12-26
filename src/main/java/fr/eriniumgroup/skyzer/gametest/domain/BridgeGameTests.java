package fr.eriniumgroup.skyzer.gametest.domain;

import com.google.gson.JsonParser;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Les ponts vers les autres mods ({@code mixin.bridge}) sont facultatifs : une version inattendue les éteint sans bruit. Cet
 * essai charge chaque classe visée et vérifie que notre code y est vraiment appelé. Il lit les classes que Mixin écrit
 * avec {@code -Dmixin.debug.export=true}.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BridgeGameTests {

    private static final Pattern INJECTOR = Pattern.compile("(handler|wrapOperation|wrapWithCondition|wrapMethod|modify\\w*|redirect|localvar|constant)\\$.*skyzer\\$.*");

    /** Un seul pont pour beaucoup de classes : chacune n'a besoin que de l'une de ses injections. */
    private static final Set<String> SHARED = Set.of("MobTerrainMixin", "MobEntityTerrainMixin");

    private BridgeGameTests() {}

    @GameTest(template = "empty3x3x3", batch = "domain_bridges")
    public static void domain_bridges(GameTestHelper h) {
        List<String> alive = new ArrayList<>(), absent = new ArrayList<>(), dead = new ArrayList<>();
        ClassLoader loader = BridgeGameTests.class.getClassLoader();
        try (InputStream in = loader.getResourceAsStream("skyzer_beyond.bridge.mixins.json")) {
            var list = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("mixins");
            for (var e : list) {
                String name = e.getAsString();
                for (String target : targets(loader, name)) {
                    String id = name + " → " + target;
                    try {
                        Class.forName(target, false, loader);
                    } catch (ClassNotFoundException x) {
                        absent.add(id);
                        continue;
                    } catch (Throwable x) {
                        dead.add(id + " : " + x);
                        continue;
                    }
                    String why = whyDead(target, SHARED.contains(name));
                    if (why == null) {
                        alive.add(id);
                    } else {
                        dead.add(id + " : " + why);
                    }
                }
            }
        } catch (IOException x) {
            throw new GameTestAssertException(x.toString());
        }
        SkyzerBeyond.LOGGER.info("[ponts] {} accrochés, {} sans leur mod, {} morts\nsans leur mod :\n{}\nmorts :\n{}", alive.size(), absent.size(), dead.size(),
                String.join("\n", absent), String.join("\n", dead));
        if (!dead.isEmpty()) {
            throw new GameTestAssertException(dead.size() + " ponts morts : " + String.join(" ; ", dead));
        }
        h.succeed();
    }

    private static List<String> targets(ClassLoader loader, String name) throws IOException {
        List<String> l = new ArrayList<>();
        try (InputStream in = loader.getResourceAsStream("fr/eriniumgroup/skyzer/mixin/bridge/" + name + ".class")) {
            ClassNode n = new ClassNode();
            new ClassReader(in).accept(n, ClassReader.SKIP_CODE);
            for (AnnotationNode a : n.invisibleAnnotations) {
                if (a.desc.endsWith("/Mixin;")) {
                    for (int i = 0; i < a.values.size(); i += 2) {
                        if (a.values.get(i).equals("targets")) {
                            ((List<?>) a.values.get(i + 1)).forEach(t -> l.add(t.toString().replace('/', '.')));
                        } else if (a.values.get(i).equals("value")) {
                            ((List<?>) a.values.get(i + 1)).forEach(t -> l.add(((Type) t).getClassName()));
                        }
                    }
                }
            }
        }
        return l;
    }

    /** {@code null} : au moins une de nos méthodes est là, et toutes nos injections sont appelées. */
    private static String whyDead(String target, boolean shared) {
        Path file = Path.of(".mixin.out", "class", target.replace('.', '/') + ".class");
        if (!Files.exists(file)) {
            return "classe non transformée, ou -Dmixin.debug.export=true oublié";
        }
        ClassNode n = new ClassNode();
        try {
            new ClassReader(Files.readAllBytes(file)).accept(n, ClassReader.SKIP_DEBUG);
        } catch (IOException e) {
            return e.toString();
        }
        Set<String> called = new HashSet<>();
        List<String> ours = new ArrayList<>();
        for (MethodNode m : n.methods) {
            if (INJECTOR.matcher(m.name).matches()) {
                ours.add(m.name);
            }
            for (AbstractInsnNode i : m.instructions) {
                if (i instanceof MethodInsnNode c && !c.name.equals(m.name)) {
                    called.add(c.name);
                } else if (i instanceof InvokeDynamicInsnNode d) {
                    for (Object arg : d.bsmArgs) {
                        if (arg instanceof Handle x) {
                            called.add(x.getName());
                        }
                    }
                }
            }
        }
        if (ours.isEmpty()) {
            return (n.access & Opcodes.ACC_INTERFACE) != 0 || n.methods.stream().anyMatch(m -> m.name.contains("skyzer$")) ? null : "rien de nous dans la classe";
        }
        List<String> idle = ours.stream().filter(m -> !called.contains(m)).toList();
        return idle.isEmpty() || shared && idle.size() < ours.size() ? null : "jamais appelé : " + idle;
    }
}
