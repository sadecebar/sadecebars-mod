package dev.sadecebar.drills.nucleus.scene;

import dev.sadecebar.drills.nucleus.NucleusConfig;
import net.fabricmc.fabric.api.client.sound.v1.FabricSoundInstance;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.valueproviders.ConstantFloat;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

/** The one finished sound of a scene. The picture follows it: {@link #zero} is the moment its first sample was asked for. */
final class Track extends AbstractSoundInstance implements FabricSoundInstance, TickableSoundInstance {
    static final int RATE = 44100;
    /** {@link Cinema#clock()} of the second 0 of the scene, 0 = has not started. Whoever comes first sets it: the sound, or the picture when the sound is late. Then the sound starts in the middle, so both stay together. */
    final AtomicLong zero = new AtomicLong();
    private final short[] pcm; // left, right, left, right ...
    private volatile boolean ended;
    private long fade;

    Track(Identifier name, short[] pcm) {
        super(name, SoundSource.MASTER, SoundInstance.createUnseededRandom());
        this.pcm = pcm;
        volume = NucleusConfig.I.gain();
        relative = true;
        attenuation = Attenuation.NONE;
    }

    @Override public WeighedSoundEvents resolve(SoundManager m) {
        sound = new Sound(identifier, ConstantFloat.of(1), ConstantFloat.of(1), 1, Sound.Type.FILE, true, false, 16);
        WeighedSoundEvents w = new WeighedSoundEvents(identifier, null);
        w.addSound(sound);
        return w;
    }
    @Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary l, Identifier id, boolean loop) { return CompletableFuture.completedFuture(new Stream()); }

    /** The same sound once more, from the moment where this one is now. */
    Track again() { Track t = new Track(identifier, pcm); t.zero.set(zero.get()); return t; }
    void fadeOut() { if (fade == 0) fade = Cinema.clock(); }
    void end() { ended = true; }
    @Override public boolean isStopped() { return ended; }
    @Override public void tick() {
        double k = fade == 0 ? 1 : 1 - (Cinema.clock() - fade) / 0.2e9;
        if (k <= 0) ended = true;
        volume = NucleusConfig.I.gain() * (float) Math.max(0, k);
    }

    private final class Stream implements AudioStream {
        private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 2, true, false);
        private int at = -1;
        @Override public AudioFormat getFormat() { return FORMAT; }
        @Override public ByteBuffer read(int bytes) {
            if (at < 0) {
                long now = Cinema.clock();
                at = zero.compareAndSet(0, now) ? 0 : (int) Math.max(0, (now - zero.get()) * 1e-9 * RATE) * 2;
            }
            int n = Math.min(bytes / 2 & ~1, pcm.length - at);
            if (n <= 0) return null;
            ByteBuffer b = org.lwjgl.BufferUtils.createByteBuffer(n * 2).order(ByteOrder.nativeOrder());
            b.asShortBuffer().put(pcm, at, n);
            at += n;
            return b;
        }
        @Override public void close() {}
    }
}
