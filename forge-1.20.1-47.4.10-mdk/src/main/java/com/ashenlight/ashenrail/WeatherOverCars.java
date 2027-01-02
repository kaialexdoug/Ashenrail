package com.ashenlight.ashenrail;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

// Rain and snow stop on the roof of a car. Client only.
//
// The game draws rain and snow as upright sheets, one to each column of blocks round the
// camera, from high up down to the highest block of the column. A car is not a block, so the
// sheets hang right through it, room and all.
//
// Forge lets a mod draw the weather of a dimension in the game's place, and that is what this
// does, for the overworld - but only while a car with a roof is near the camera. The sheets are
// the game's own (LevelRenderer.renderSnowAndRain), with one thing added: where a sheet passes
// over the roof of a car it ends on that roof. It is cut exactly at the edges of the roof, so
// that the rain still falls close by the windows. With no such car near, the game draws its
// weather itself.
public class WeatherOverCars extends DimensionSpecialEffects.OverworldEffects {
    private static final ResourceLocation RAIN = new ResourceLocation("textures/environment/rain.png");
    private static final ResourceLocation SNOW = new ResourceLocation("textures/environment/snow.png");

    // how far round the camera the game hangs its sheets, in blocks
    private static final int REACH_FANCY = 10;
    private static final int REACH_FAST = 5;

    // the sheets are kept this far off the outside of a car, in blocks
    private static final double CLEAR = 0.03d;
    // Shader packs make the rain slant and sway: they move the sheets after they are drawn, by
    // most of a block at the height of a car's room. While one is in use the sheets are kept
    // this much further off, so that they do not sway in through the walls.
    private static final double CLEAR_FOR_SHADERS = 1.0d;

    // the line a car's body leans about is this high over the track (see TrainCarRenderer)
    private static final double LEAN_LINE = 9.0d / 16.0d;

    // A place that is kept dry by a car: everything under one of its covers (see the covers in
    // TrainCar). It is a rectangle on the map that lies the way the car does, round (x, z), and
    // reaches from `from` to `to` along the way (forwardX, forwardZ) and `half` to either side.
    // The weather over it ends at the height `top` over (x, z), and where the car stands on a slope
    // `slope` higher for each block along that way.
    private record DryPlace(double x, double z, double forwardX, double forwardZ, double from, double to, double half, double top, double slope) {
        double topAt(double atX, double atZ) {
            return top + slope * ((atX - x) * forwardX + (atZ - z) * forwardZ);
        }

        // Which part of the line from a to b is in this place: from which share of the way along
        // it to which. Null: none of it.
        double[] partOf(double ax, double az, double bx, double bz) {
            double[] part = {0.0d, 1.0d};
            double alongA = (ax - x) * forwardX + (az - z) * forwardZ;
            double alongB = (bx - x) * forwardX + (bz - z) * forwardZ;
            if (!clip(part, alongA, alongB, from, to)) return null;

            double acrossA = (ax - x) * forwardZ - (az - z) * forwardX;
            double acrossB = (bx - x) * forwardZ - (bz - z) * forwardX;
            return clip(part, acrossA, acrossB, -half, half) ? part : null;
        }

        // cuts `part` down to where a value that goes evenly from a to b is between least and most
        private static boolean clip(double[] part, double a, double b, double least, double most) {
            double change = b - a;
            if (Math.abs(change) < 1.0e-9d) return a > least && a < most;

            double enters = (least - a) / change;
            double leaves = (most - a) / change;
            part[0] = Math.max(part[0], Math.min(enters, leaves));
            part[1] = Math.min(part[1], Math.max(enters, leaves));
            return part[0] < part[1];
        }
    }

    private static List<DryPlace> dryPlaces(ClientLevel level, float partialTick, double camX, double camY, double camZ, int reach, boolean shaders) {
        List<DryPlace> places = new ArrayList<>();
        AABB around = new AABB(camX, camY, camZ, camX, camY, camZ).inflate(reach + 4.0d);
        double clear = CLEAR + (shaders ? CLEAR_FOR_SHADERS : 0.0d);

        for (TrainCar car : level.getEntitiesOfClass(TrainCar.class, around)) {
            if (car.getCoversNow().isEmpty()) continue;

            // (where the car is drawn in this frame, between its last tick and this one)
            Vec3 at = car.getPosition(partialTick);
            double yaw = Math.toRadians(Mth.lerp(partialTick, car.yRotO, car.getYRot()));
            double lean = Math.abs(Math.sin(Math.toRadians(car.getLean(partialTick))));
            double pitch = Math.toRadians(-Mth.lerp(partialTick, car.xRotO, car.getXRot())), sin = Math.sin(pitch), cos = Math.cos(pitch);

            for (TrainCar.Cover cover : car.getCoversNow()) {
                // (a car that leans has its roof a little to one side)
                double aside = Math.max(0.0d, cover.height() - LEAN_LINE) * lean;
                // (and one that is tilted, a little to the back or the front)
                double back = cover.height() * sin;
                places.add(new DryPlace(at.x, at.z, -Math.sin(yaw), Math.cos(yaw),
                        cover.from() * cos - back - clear, cover.to() * cos - back + clear, cover.halfWidth() + clear + aside,
                        at.y + cover.height() / cos, sin / cos));
            }
        }
        return places;
    }

    // ---- the drawing ------------------------------------------------------------------------

    // Returns whether the weather has been drawn: if not, the game draws it.
    @Override
    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture, double camX, double camY, double camZ) {
        float strength = level.getRainLevel(partialTick);
        if (strength <= 0.0f) return false;

        int reach = Minecraft.useFancyGraphics() ? REACH_FANCY : REACH_FAST;
        boolean shaders = ShaderPack.inUse();
        List<DryPlace> places = dryPlaces(level, partialTick, camX, camY, camZ, reach, shaders);
        if (places.isEmpty()) return false;
        // (a shader pack that cannot be told: better its own rain, in the cars too, than wrong rain)
        if (shaders && !ShaderPack.beginWeather()) return false;

        lightTexture.turnOnLightLayer();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(Minecraft.useShaderTransparency() || (shaders && ShaderPack.weatherWritesDepth()));
        RenderSystem.setShader(GameRenderer::getParticleShader);

        // (rain and snow are both about only where two biomes meet)
        drawSheets(level, Biome.Precipitation.RAIN, places, strength, reach, ticks, partialTick, camX, camY, camZ);
        drawSheets(level, Biome.Precipitation.SNOW, places, strength, reach, ticks, partialTick, camX, camY, camZ);

        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        lightTexture.turnOffLightLayer();
        return true;
    }

    // All the sheets of one kind. The numbers are the game's own.
    private static void drawSheets(ClientLevel level, Biome.Precipitation kind, List<DryPlace> places, float strength, int reach,
                                   int ticks, float partialTick, double camX, double camY, double camZ) {
        boolean rain = kind == Biome.Precipitation.RAIN;
        int blockX = Mth.floor(camX), blockY = Mth.floor(camY), blockZ = Mth.floor(camZ);
        BufferBuilder builder = null;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int z = blockZ - reach; z <= blockZ + reach; z++) {
            for (int x = blockX - reach; x <= blockX + reach; x++) {
                // (there is no sheet in the column the camera is in)
                double offX = x - blockX, offZ = z - blockZ;
                double off = Math.sqrt(offX * offX + offZ * offZ);
                if (off == 0.0d) continue;

                Biome biome = level.getBiome(pos.set(x, camY, z)).value();
                if (!biome.hasPrecipitation()) continue;

                int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                int bottom = Math.max(blockY - reach, ground);
                int top = Math.max(blockY + reach, ground);
                if (bottom == top || biome.getPrecipitationAt(pos.set(x, bottom, z)) != kind) continue;

                RandomSource random = RandomSource.create((long) (x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761));
                double fromCamX = x + 0.5d - camX, fromCamZ = z + 0.5d - camZ;
                float distance = (float) Math.sqrt(fromCamX * fromCamX + fromCamZ * fromCamZ) / reach;
                int light = LevelRenderer.getLightColor(level, pos.set(x, Math.max(ground, blockY), z));

                Sheet sheet;
                if (rain) {
                    int fall = ticks + x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761 & 31;
                    float down = -((float) fall + partialTick) / 32.0f * (3.0f + random.nextFloat());
                    float alpha = ((1.0f - distance * distance) * 0.5f + 0.5f) * strength;
                    sheet = new Sheet(0.0f, down, alpha, light & 0xFFFF, light >> 16 & 0xFFFF);
                } else {
                    float time = ticks + partialTick;
                    float fall = -((ticks & 511) + partialTick) / 512.0f;
                    float drift = (float) (random.nextDouble() + (double) time * 0.01d * (double) ((float) random.nextGaussian()));
                    float down = (float) (random.nextDouble() + (double) (time * (float) random.nextGaussian()) * 0.001d);
                    float alpha = ((1.0f - distance * distance) * 0.3f + 0.5f) * strength;
                    int sky = light >> 16 & 0xFFFF, block = light & 0xFFFF;
                    sheet = new Sheet(drift, fall + down, alpha, (block * 3 + 240) / 4, (sky * 3 + 240) / 4);
                }

                if (builder == null) {
                    RenderSystem.setShaderTexture(0, rain ? RAIN : SNOW);
                    builder = Tesselator.getInstance().getBuilder();
                    builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                }

                // a sheet is a block wide, and stands square to the line from the camera to it
                double halfX = -offZ / off * 0.5d, halfZ = offX / off * 0.5d;
                hang(builder, sheet, places, x + 0.5d - halfX, z + 0.5d - halfZ, x + 0.5d + halfX, z + 0.5d + halfZ, bottom, top, camX, camY, camZ);
            }
        }
        if (builder != null) Tesselator.getInstance().end();
    }

    // how a sheet is painted: where on the picture of the rain it begins, how clear it is, and
    // the light it is in
    private record Sheet(float across, float down, float alpha, int blockLight, int skyLight) {}

    // Hangs the sheet of one column, from (ax, az) to (bx, bz) on the map. Over a dry place it
    // ends on the cover there; the rest of it goes on down to the ground.
    private static void hang(BufferBuilder builder, Sheet sheet, List<DryPlace> places, double ax, double az, double bx, double bz,
                             int bottom, int top, double camX, double camY, double camZ) {
        // where along the sheet something begins or ends
        List<double[]> parts = null;
        List<Double> cuts = null;
        for (DryPlace place : places) {
            double[] part = place.partOf(ax, az, bx, bz);
            if (part == null) continue;
            if (parts == null) {
                parts = new ArrayList<>();
                cuts = new ArrayList<>(List.of(0.0d, 1.0d));
            }
            parts.add(new double[]{part[0], part[1], place.topAt(ax, az), place.topAt(bx, bz)});
            cuts.add(part[0]);
            cuts.add(part[1]);
        }

        List<Double> edges = cuts == null ? List.of(0.0d, 1.0d) : cuts;
        if (cuts != null) cuts.sort(null);

        for (int i = 0; i + 1 < edges.size(); i++) {
            double from = edges.get(i), to = edges.get(i + 1);
            if (to - from < 1.0e-6d) continue;

            // (how far down this strip reaches, at its two edges)
            double ends0 = bottom, ends1 = bottom;
            if (parts != null) {
                double middle = (from + to) / 2.0d;
                for (double[] part : parts) {
                    if (middle <= part[0] || middle >= part[1]) continue;
                    ends0 = Math.max(ends0, Mth.lerp(from, part[2], part[3]));
                    ends1 = Math.max(ends1, Mth.lerp(to, part[2], part[3]));
                }
            }
            if (Math.max(ends0, ends1) >= top) continue;

            // (the picture runs on from one strip of the sheet to the next, as if it were whole)
            float upperV = bottom * 0.25f + sheet.down();
            float lowerV0 = (float) (bottom + top - ends0) * 0.25f + sheet.down(), lowerV1 = (float) (bottom + top - ends1) * 0.25f + sheet.down();
            double x0 = Mth.lerp(from, ax, bx) - camX, z0 = Mth.lerp(from, az, bz) - camZ;
            double x1 = Mth.lerp(to, ax, bx) - camX, z1 = Mth.lerp(to, az, bz) - camZ;
            float u0 = (float) from + sheet.across(), u1 = (float) to + sheet.across();

            corner(builder, sheet, x0, top - camY, z0, u0, upperV);
            corner(builder, sheet, x1, top - camY, z1, u1, upperV);
            corner(builder, sheet, x1, ends1 - camY, z1, u1, lowerV1);
            corner(builder, sheet, x0, ends0 - camY, z0, u0, lowerV0);
        }
    }

    private static void corner(BufferBuilder builder, Sheet sheet, double x, double y, double z, float u, float v) {
        builder.vertex(x, y, z).uv(u, v).color(1.0f, 1.0f, 1.0f, sheet.alpha()).uv2(sheet.blockLight(), sheet.skyLight()).endVertex();
    }

    // ---- shader packs -----------------------------------------------------------------------

    // The mod that runs shader packs (Oculus, which goes by the name of Iris inside). AshenRail
    // does not need it, so it is only looked up by name, and asked if it is there.
    //
    // A shader pack paints rain with a program of its own, which Oculus puts in place when it is
    // told that the weather is being drawn. It tells itself so just after the place where this
    // class draws, so it has to be told from here. (It ends the weather by itself.)
    private static final class ShaderPack {
        private static Object iris, rainSnow;
        private static Method packInUse, pipelineManager, pipeline, setPhase, writesDepth;

        static {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                iris = api.getMethod("getInstance").invoke(null);
                packInUse = api.getMethod("isShaderPackInUse");

                Class<?> phase = Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPhase");
                Class<?> drawing = Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPipeline");
                rainSnow = phase.getField("RAIN_SNOW").get(null);
                writesDepth = drawing.getMethod("shouldWriteRainAndSnowToDepthBuffer");
                pipelineManager = Class.forName("net.irisshaders.iris.Iris").getMethod("getPipelineManager");
                pipeline = pipelineManager.getReturnType().getMethod("getPipelineNullable");
                setPhase = drawing.getMethod("setPhase", phase);
            } catch (ReflectiveOperationException | LinkageError notThere) {
                // no such mod, or one that is made differently inside: then setPhase stays null
            }
        }

        private static boolean inUse() {
            try {
                return packInUse != null && (boolean) packInUse.invoke(iris);
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }

        // returns whether it could be told
        private static boolean beginWeather() {
            try {
                Object now = setPhase == null ? null : pipeline.invoke(pipelineManager.invoke(null));
                if (now == null) return false;
                setPhase.invoke(now, rainSnow);
                return true;
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }

        // some packs want the rain in the depth buffer
        private static boolean weatherWritesDepth() {
            try {
                return (boolean) writesDepth.invoke(pipeline.invoke(pipelineManager.invoke(null)));
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }
    }
}
