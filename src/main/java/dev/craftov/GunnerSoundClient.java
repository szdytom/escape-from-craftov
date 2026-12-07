package dev.craftov;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.FiniteAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

@EventBusSubscriber(modid = Craftov.ID, value = Dist.CLIENT)
final class GunnerSoundClient {
    private static final ResourceLocation RAISE_GUN = Craftov.id("gunner_raise_gun");
    private static final ResourceLocation DRAW_SAMPLE = ResourceLocation.fromNamespaceAndPath(
            "tacz", "tacz_sounds/m4a1/m4a1_draw.ogg");
    private static final Clip DRAW_CLIP = new Clip(170, 362, 22);
    private static final Map<ResourceLocation, Clip> CLIPS = Map.of(
            Craftov.id("gunner_alert_villager"), new Clip(54, 322, 26),
            Craftov.id("gunner_alert_pillager"), new Clip(149, 506, 32),
            Craftov.id("gunner_alert_vindicator"), new Clip(33, 277, 23),
            RAISE_GUN, new Clip(33, 250, 24));

    @SubscribeEvent
    public static void playClip(PlaySoundEvent event) {
        var original = event.getSound();
        if (original == null) return;
        var clip = CLIPS.get(original.getLocation());
        if (clip != null) event.setSound(new ClipSound(original, clip));
    }

    private record Clip(int startMs, int endMs, int fadeOutMs) {
        AudioStream read(AudioStream stream) {
            if (!(stream instanceof FiniteAudioStream source)) return stream;
            try (source) {
                var format = source.getFormat();
                var samples = source.readAll().order(ByteOrder.nativeOrder());
                int available = samples.remaining() / format.getFrameSize();
                int first = Math.min(available, frames(format, startMs));
                int count = Math.min(available, frames(format, endMs)) - first;
                int fadeIn = Math.max(1, frames(format, 5));
                int fadeOut = Math.max(1, frames(format, fadeOutMs));
                var mono = ByteBuffer.allocateDirect(count * Short.BYTES).order(ByteOrder.nativeOrder());
                int peak = 0;
                for (int frame = 0; frame < count; frame++) {
                    int offset = samples.position() + (first + frame) * format.getFrameSize();
                    int sum = 0;
                    for (int channel = 0; channel < format.getChannels(); channel++) {
                        sum += samples.getShort(offset + channel * Short.BYTES);
                    }
                    float envelope = Math.min(1, Math.min((float) frame / fadeIn, (float) (count - 1 - frame) / fadeOut));
                    short value = (short) Math.round(sum * envelope / format.getChannels());
                    peak = Math.max(peak, Math.abs((int) value));
                    mono.putShort(value);
                }
                mono.flip();
                if (peak > 0) {
                    float gain = 26000.0F / peak;
                    for (int offset = 0; offset < mono.limit(); offset += Short.BYTES) {
                        mono.putShort(offset, (short) Math.round(mono.getShort(offset) * gain));
                    }
                }
                return new MonoClip(new AudioFormat(format.getSampleRate(), 16, 1, true, false), mono);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }

        private static int frames(AudioFormat format, int millis) {
            return Math.round(format.getSampleRate() * millis / 1000);
        }
    }

    private record ClipSound(SoundInstance original, Clip clip) implements SoundInstance {
        @Override public ResourceLocation getLocation() { return original.getLocation(); }
        @Override public WeighedSoundEvents resolve(SoundManager manager) { return original.resolve(manager); }
        @Override public Sound getSound() { return original.getSound(); }
        @Override public SoundSource getSource() { return original.getSource(); }
        @Override public boolean isLooping() { return original.isLooping(); }
        @Override public boolean isRelative() { return original.isRelative(); }
        @Override public int getDelay() { return original.getDelay(); }
        @Override public float getVolume() { return original.getVolume(); }
        @Override public float getPitch() { return original.getPitch(); }
        @Override public double getX() { return original.getX(); }
        @Override public double getY() { return original.getY(); }
        @Override public double getZ() { return original.getZ(); }
        @Override public Attenuation getAttenuation() { return original.getAttenuation(); }
        @Override public boolean canStartSilent() { return original.canStartSilent(); }
        @Override public boolean canPlaySound() { return original.canPlaySound(); }

        @Override
        public CompletableFuture<AudioStream> getStream(SoundBufferLibrary sounds, Sound sound, boolean looping) {
            if (getLocation().equals(RAISE_GUN) && Minecraft.getInstance().getResourceManager().getResource(DRAW_SAMPLE).isPresent()) {
                return sounds.getStream(DRAW_SAMPLE, false).thenApply(DRAW_CLIP::read);
            }
            return sounds.getStream(sound.getPath(), false).thenApply(clip::read);
        }
    }

    private record MonoClip(AudioFormat format, ByteBuffer samples) implements AudioStream {
        @Override
        public AudioFormat getFormat() { return format; }

        @Override
        public ByteBuffer read(int size) {
            if (!samples.hasRemaining()) return null;
            int length = Math.min(samples.remaining(), size);
            var chunk = samples.slice(samples.position(), length);
            samples.position(samples.position() + length);
            return chunk;
        }

        @Override
        public void close() {}
    }
}
