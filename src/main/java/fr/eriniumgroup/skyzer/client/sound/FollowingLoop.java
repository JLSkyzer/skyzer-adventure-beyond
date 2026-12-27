package fr.eriniumgroup.skyzer.client.sound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** Bruit en boucle qui suit ce qui le produit : monte et descend en douceur, s'éteint quand la source se tait. */
public final class FollowingLoop extends AbstractTickableSoundInstance {

    /** Ce que fait la source en ce moment. {@code volume} : 0 à 1. */
    public record Now(Vec3 at, float volume, float pitch) {}

    private static final float STEP = 0.2F;
    private final Supplier<Now> source;

    private FollowingLoop(SoundEvent sound, SoundSource category, Now first, Supplier<Now> source) {
        super(sound, category, SoundInstance.createUnseededRandom());
        this.source = source;
        looping = true;
        delay = 0;
        volume = 0;
        follow(first);
    }

    /** Rend la boucle qui tourne pour cette source, en la lançant s'il le faut ; {@code null} si la source se tait. */
    @Nullable
    public static FollowingLoop keep(@Nullable FollowingLoop old, SoundEvent sound, SoundSource category, Supplier<Now> source) {
        if (old != null && !old.isStopped() && Minecraft.getInstance().getSoundManager().isActive(old)) {
            return old;
        }
        Now now = source.get();
        if (now == null || now.volume() <= 0) {
            return null;
        }
        FollowingLoop loop = new FollowingLoop(sound, category, now, source);
        Minecraft.getInstance().getSoundManager().play(loop);
        return loop;
    }

    private void follow(Now now) {
        x = now.at().x;
        y = now.at().y;
        z = now.at().z;
        pitch = now.pitch();
    }

    @Override
    public void tick() {
        Now now = source.get();
        float target = now == null ? 0 : now.volume();
        if (now != null && target > 0) {
            follow(now);
        }
        volume += Math.max(-STEP, Math.min(STEP, target - volume));
        if (volume <= 0 && target <= 0) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
