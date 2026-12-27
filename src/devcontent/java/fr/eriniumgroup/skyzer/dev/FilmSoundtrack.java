package fr.eriniumgroup.skyzer.dev;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Relevé des sons joués pendant un film, pour en refaire la bande-son : une capture d'écran est muette. Une ligne par son
 * et, pour ceux qui durent, une ligne par tick. {@code s;ms;numéro;fichier;gain;gauche-droite;hauteur;boucle} et, pour les
 * images, {@code i;ms;numéro}. Le gain compte la distance comme le fait Minecraft (atténuation linéaire).
 */
final class FilmSoundtrack {

    private final PrintWriter out;
    private final long start;
    private final List<SoundInstance> fresh = new ArrayList<>();
    private final Map<SoundInstance, Integer> lasting = new IdentityHashMap<>();
    private int count;

    FilmSoundtrack(Path file, long startNs) throws IOException {
        out = new PrintWriter(Files.newBufferedWriter(file));
        start = startNs;
        out.println("d;" + System.currentTimeMillis());
        MinecraftForge.EVENT_BUS.register(this);
    }

    synchronized void image(int n) {
        out.println("i;" + ms() + ";" + n);
    }

    private long ms() {
        return (System.nanoTime() - start) / 1_000_000L;
    }

    /** Le fichier choisi n'est connu qu'après le lancement : la ligne est écrite au tick suivant. */
    @SubscribeEvent
    public synchronized void onPlay(PlaySoundEvent e) {
        if (e.getSound() != null) {
            fresh.add(e.getSound());
        }
    }

    @SubscribeEvent
    public synchronized void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        lasting.entrySet().removeIf(x -> {
            boolean over = ((TickableSoundInstance) x.getKey()).isStopped();
            if (over) {
                out.println("f;" + ms() + ";" + x.getValue());
            } else {
                write(x.getKey(), x.getValue());
            }
            return over;
        });
        for (SoundInstance s : fresh) {
            if (s.getSound() == null) {
                continue;
            }
            write(s, ++count);
            if (s instanceof TickableSoundInstance) {
                lasting.put(s, count);
            }
        }
        fresh.clear();
    }

    private void write(SoundInstance s, int n) {
        Minecraft mc = Minecraft.getInstance();
        float v = s.getVolume();
        double gain = Math.min(1, v), pan = 0;
        if (s.getAttenuation() == SoundInstance.Attenuation.LINEAR && !s.isRelative()) {
            var cam = mc.gameRenderer.getMainCamera();
            Vec3 d = new Vec3(s.getX(), s.getY(), s.getZ()).subtract(cam.getPosition());
            gain *= Math.max(0, 1 - d.length() / (Math.max(v, 1) * s.getSound().getAttenuationDistance()));
            Vec3 right = new Vec3(cam.getLeftVector()).scale(-1);
            pan = d.length() < 0.01 ? 0 : right.dot(d) / d.length();
        }
        out.println(String.format(Locale.ROOT, "s;%d;%d;%s;%.4f;%.3f;%.3f;%b", ms(), n, s.getSound().getLocation(), gain, pan, s.getPitch(), s.isLooping()));
    }

    synchronized void close() {
        MinecraftForge.EVENT_BUS.unregister(this);
        out.close();
    }
}
