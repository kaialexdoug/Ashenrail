package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.sound.sampled.AudioFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

// The fire of a steam locomotive, heard for as long as it is lit: the game's own blast furnace,
// one of its five recordings after another. Client only.
//
// Those recordings are very quiet - their loudest moment is a twentieth of what a sound can be -
// and the game plays nothing louder than it was recorded, whatever volume it is given. So they are
// made louder here on their way to the speakers (see Louder). For that they have to be read bit by
// bit while they play, which is what "stream" says in sounds.json.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class FireboxSound extends AbstractTickableSoundInstance {
    private static final SoundEvent FIREBOX = SoundEvent.createVariableRangeEvent(new ResourceLocation(AshenRail.MODID, "firebox"));

    // how many times louder than they were recorded
    static final float LOUDER = 14.0f;
    // from how far away it is heard, in blocks: as far as sounds.json says
    private static final double RANGE = 24.0d;
    // it dies away over half a second when the fire goes out
    private static final float FADE = 0.1f;

    // what is playing, by the locomotive's id
    private static final Map<Integer, FireboxSound> playing = new HashMap<>();
    private static ClientLevel trackedLevel = null;

    private final SteamLocomotive locomotive;
    private int age = 0;

    private FireboxSound(SteamLocomotive locomotive) {
        super(FIREBOX, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.locomotive = locomotive;
        this.follow();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != trackedLevel) {
            playing.clear();   // (the game stops every sound itself when a world is left)
            trackedLevel = mc.level;
        }
        if (mc.level == null || mc.isPaused()) return;

        // a recording that has come to its end makes room for the next one
        playing.values().removeIf(sound -> sound.isStopped() || (++sound.age > 2 && !mc.getSoundManager().isActive(sound)));

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof SteamLocomotive locomotive) || !locomotive.isAlive() || !locomotive.isFireLit()) continue;
            // (only a few sounds can be read bit by bit at a time: none is spent on one out of earshot)
            if (playing.containsKey(locomotive.getId())
                    || mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(locomotive.position()) > RANGE * RANGE) continue;

            FireboxSound sound = new FireboxSound(locomotive);
            playing.put(locomotive.getId(), sound);
            mc.getSoundManager().play(sound);
        }
    }

    private void follow() {
        this.x = this.locomotive.getX();
        this.y = this.locomotive.getY() + 1.0d;
        this.z = this.locomotive.getZ();
    }

    @Override
    public void tick() {
        this.follow();
        if (this.locomotive.isAlive() && this.locomotive.isFireLit()) return;

        this.volume -= FADE;
        if (this.volume <= 0.0f) this.stop();
    }

    @Override
    public CompletableFuture<AudioStream> getStream(SoundBufferLibrary soundBuffers, Sound sound, boolean looping) {
        return super.getStream(soundBuffers, sound, looping).thenApply(Louder::new);
    }

    // a sound on its way to the speakers, with every sample of it (they are 16 bits each) made larger
    record Louder(AudioStream quiet) implements AudioStream {
        @Override
        public AudioFormat getFormat() {
            return this.quiet.getFormat();
        }

        @Override
        public ByteBuffer read(int size) throws IOException {
            ByteBuffer samples = this.quiet.read(size);
            if (samples == null) return null;

            for (int at = samples.position(); at + 1 < samples.limit(); at += 2) {
                float louder = samples.getShort(at) * LOUDER;
                samples.putShort(at, (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, louder)));
            }
            return samples;
        }

        @Override
        public void close() throws IOException {
            this.quiet.close();
        }
    }
}
