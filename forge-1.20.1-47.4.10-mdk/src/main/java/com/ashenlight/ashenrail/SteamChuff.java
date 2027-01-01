package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

// The huffing of a steam locomotive while it pulls: one huff after another, in step, a second
// apart as it pulls away and five a second at top speed. It huffs only while its lever is on
// power: on neutral and on the brake it is quiet. Client only.
//
// Every huff is the same sound at the same pitch. Only how often they come changes with the
// speed. (How loud they are is the engine volume setting: see ClientConfig.)
//
// With every huff a puff of smoke leaves the chimney, on the same tick: the smoke is what the
// huff blows out, so there is none between two huffs, and none while the locomotive is quiet.
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public final class SteamChuff {

    private SteamChuff() {}

    // How many ticks lie between one huff and the next: FASTEST at top speed, and more the
    // slower the locomotive goes, up to SLOWEST. It is always a whole number of ticks, because
    // a sound can only start on a tick - a gap of three and a third ticks would come out as
    // three, three, four, and that is heard as a stumble.
    //
    // (Slower means a longer gap, but not in step with the speed: at an eighth of top speed
    // the gap is three and a half times as long, not eight times, so that a locomotive that
    // crawls goes on huffing. Nor are the huffs tied to the wheels turn for turn. A real engine
    // gives four huffs to a turn of its wheels; these wheels are small and turn four times a
    // second at top speed, and sixteen huffs a second are one long rattle.)
    private static final int FASTEST = 4;
    private static final int SLOWEST = 20;
    private static final double GAP_CURVE = 0.6d;
    // a locomotive slower than this, in blocks per tick, is standing
    private static final double STANDING = 0.002d;

    // how loud a huff is with hardly any power and with the lever at full power (1 is the
    // sound file at full volume), at the normal engine volume setting
    private static final float GENTLE_VOLUME = 0.4f;
    private static final float FULL_VOLUME = 0.7f;
    // Huffs come in fours, as a real engine's do to each turn of its wheels, the first of
    // every four a little stronger than the rest: how loud each of the four is, as a share
    private static final float[] BEAT = {1.0f, 0.8f, 0.9f, 0.8f};

    private static final class Huffing {
        // ticks since its last huff (SLOWEST: long enough for the next to come at once)
        int since = SLOWEST;
        // how many huffs it has given since it began to pull
        int count = 0;
        long lastSeenTick;
    }

    private static final Map<Integer, Huffing> huffing = new HashMap<>();
    private static ClientLevel trackedLevel = null;
    private static long tickCounter = 0;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level != trackedLevel) {
            huffing.clear();
            trackedLevel = level;
        }
        if (level == null || mc.isPaused()) return;
        tickCounter++;

        float setting = ClientConfig.ENGINE_VOLUME.get() / 100.0f;

        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof SteamLocomotive locomotive) || !locomotive.isAlive()) continue;

            Huffing state = huffing.computeIfAbsent(locomotive.getId(), id -> new Huffing());
            state.lastSeenTick = tickCounter;
            if (state.since < SLOWEST) state.since++;

            double speed = locomotive.getAbsSpeed();
            if (locomotive.getLever() <= 0 || speed < STANDING) {
                // not pulling. when it pulls again, it begins with the strong huff
                state.count = 0;
                continue;
            }
            if (state.since < gap(speed / locomotive.getTopSpeed())) continue;
            state.since = 0;

            // the puff of smoke this huff blows out (also with the engine sounds turned off)
            locomotive.puffSmoke();

            float power = locomotive.getEntityData().get(TrainCar.THROTTLE);
            float volume = (GENTLE_VOLUME + (FULL_VOLUME - GENTLE_VOLUME) * power) * BEAT[state.count % BEAT.length] * setting;
            state.count++;
            if (volume <= 0.0f) continue;

            // (from the chimney, which is where a locomotive huffs)
            level.playLocalSound(locomotive.getX(), locomotive.getY() + 2.5d, locomotive.getZ(),
                    AshenRail.STEAM_CHUFF_SOUND.get(), SoundSource.NEUTRAL, volume, 1.0f, false);
        }

        huffing.values().removeIf(state -> state.lastSeenTick != tickCounter);
    }

    // the ticks from one huff to the next at a speed (as a share of its top speed)
    private static int gap(double share) {
        double fast = Math.min(1.0d, share);
        return (int) Math.min(SLOWEST, Math.round(FASTEST / Math.pow(fast, GAP_CURVE)));
    }
}
