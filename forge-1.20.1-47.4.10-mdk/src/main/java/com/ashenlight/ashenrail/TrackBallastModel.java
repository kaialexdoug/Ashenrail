package com.ashenlight.ashenrail;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.IDynamicBakedModel;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.client.model.geometry.IGeometryBakingContext;
import net.minecraftforge.client.model.geometry.IGeometryLoader;
import net.minecraftforge.client.model.geometry.IUnbakedGeometry;
import net.minecraftforge.client.model.lighting.QuadLighter;
import net.minecraftforge.client.model.pipeline.QuadBakingVertexConsumer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

// What the ballast under a block of track looks like (see TrackBallast): a mound of broken stone, one block deep, with a flat top that is
// wider than the sleepers and sides that slope down into the blocks beside it. Where the ballast does not go
// on, its end slopes down too.
//
// It is a model like any other (models/block/track_ballast_*.json, one for each way a track runs), only its
// shape is worked out here: the game's own models cannot slope and run diagonally at once. A block of track
// with ballast is drawn with it (see the blockstates, made by model_tools/TrackModelBuilder.js), and a curve
// bends that of straight track, as it does the track itself (see TrackCurveModel).
public class TrackBallastModel implements IUnbakedGeometry<TrackBallastModel> {
    // In blocks, from the ground the track lies on and from the middle of the track. The top is above the
    // ground, and below the tops of the sleepers, by half a pixel each.
    private static final double TOP = 0.5d / 16.0d, BOTTOM = -1.0d;
    private static final double TOP_WIDTH = TrackBallast.TOP_WIDTH / 16.0d, SPREAD = TrackBallast.SPREAD / 16.0d;
    private static final double BOTTOM_WIDTH = TOP_WIDTH + SPREAD;
    // how far down a slope it is from the top to the bottom
    private static final double SLOPE = Math.sqrt(SPREAD * SPREAD + (TOP - BOTTOM) * (TOP - BOTTOM));

    // Ballast that runs another way is a hair higher, so that two do not flicker where they cross. (Those of
    // curves are higher again: see TrackCurveModel.)
    private static final double HAIR = 0.001d;

    // for each way a track can run: whether its ballast goes on past end A, and past end B
    static final ModelProperty<boolean[][]> GOES_ON = new ModelProperty<>();

    private final TrackShape shape;
    private final double length;

    private TrackBallastModel(TrackShape shape) {
        this.shape = shape;
        this.length = shape.isDiagonal() ? Math.sqrt(2.0d) : 1.0d;
    }

    public static class Loader implements IGeometryLoader<TrackBallastModel> {
        @Override
        public TrackBallastModel read(JsonObject json, JsonDeserializationContext context) {
            return new TrackBallastModel(TrackShape.byName(GsonHelper.getAsString(json, "axis")));
        }
    }

    // (see TrackCurveModel, which is the model of a track)
    static boolean[][] goesOn(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        boolean[][] goesOn = new boolean[TrackShape.values().length][2];
        for (TrackShape shape : TrackBlock.shapes(state)) {
            for (int end = 0; end < 2; end++) {
                BlockState next = level.getBlockState(shape.offset(pos, end == 0 ? -1 : 1));
                goesOn[shape.ordinal()][end] = TrackBlock.runs(next, shape) && TrackBallast.isOn(next);
            }
        }
        return goesOn;
    }

    public static boolean isBallast(BakedQuad quad) {
        return quad.getSprite().contents().name().getPath().startsWith("block/track_ballast");
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides, ResourceLocation name) {
        TextureAtlasSprite sprite = sprites.apply(context.getMaterial("ballast"));
        return new Baked(this.shape, sprite, this.bed(sprite), this.end(sprite, false), this.end(sprite, true));
    }

    // ---- the shape -------------------------------------------------------------------------

    // a corner of a face, and the place on the texture it shows, in blocks
    private record Corner(Vec3 at, double u, double v) {
        Corner blend(Corner other, double amount) {
            return new Corner(this.at.lerp(other.at, amount), this.u + (other.u - this.u) * amount, this.v + (other.v - this.v) * amount);
        }
    }

    // A place in the block: so far along the track from its end A, so far to its left, and so high.
    private Vec3 place(double along, double across, double y) {
        Vec3 way = this.shape.direction();
        double from = along - this.length / 2.0d;
        return new Vec3(0.5d + way.x * from + way.z * across, y + this.shape.ordinal() * HAIR, 0.5d + way.z * from - way.x * across);
    }

    // A corner of a level face. The texture lies on those the way the world does, whichever way the track
    // runs: so where two lie over each other they show the same stones.
    private Corner level(double along, double across, double y) {
        Vec3 at = this.place(along, across, y);
        return new Corner(at, at.x, at.z);
    }

    private List<BakedQuad> bed(TextureAtlasSprite sprite) {
        List<BakedQuad> quads = new ArrayList<>();
        double l = this.length;

        face(quads, sprite, true, this.level(0, -TOP_WIDTH, TOP), this.level(0, TOP_WIDTH, TOP), this.level(l, TOP_WIDTH, TOP), this.level(l, -TOP_WIDTH, TOP));
        face(quads, sprite, false, this.level(0, -BOTTOM_WIDTH, BOTTOM), this.level(0, BOTTOM_WIDTH, BOTTOM), this.level(l, BOTTOM_WIDTH, BOTTOM), this.level(l, -BOTTOM_WIDTH, BOTTOM));
        for (int side = -1; side <= 1; side += 2) {
            face(quads, sprite, true,
                    new Corner(this.place(0, side * TOP_WIDTH, TOP), 0, 0), new Corner(this.place(l, side * TOP_WIDTH, TOP), l, 0),
                    new Corner(this.place(l, side * BOTTOM_WIDTH, BOTTOM), l, SLOPE), new Corner(this.place(0, side * BOTTOM_WIDTH, BOTTOM), 0, SLOPE));
        }
        return quads;
    }

    // one end of the mound: it slopes down as the sides do, and is rounded at its two corners
    private List<BakedQuad> end(TextureAtlasSprite sprite, boolean atB) {
        List<BakedQuad> quads = new ArrayList<>();
        double from = atB ? this.length : 0.0d, out = atB ? 1.0d : -1.0d;
        int pieces = 2;

        face(quads, sprite, true,
                new Corner(this.place(from, -TOP_WIDTH, TOP), 0, 0), new Corner(this.place(from, TOP_WIDTH, TOP), 2 * TOP_WIDTH, 0),
                new Corner(this.place(from + out * SPREAD, TOP_WIDTH, BOTTOM), 2 * TOP_WIDTH, SLOPE), new Corner(this.place(from + out * SPREAD, -TOP_WIDTH, BOTTOM), 0, SLOPE));

        List<Corner> under = new ArrayList<>();
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i <= pieces; i++) {
                // (round from the one side to the other)
                double turn = Math.PI / 2.0d * (side < 0 ? i : pieces - i) / pieces;
                double along = from + out * SPREAD * Math.sin(turn), across = side * (TOP_WIDTH + SPREAD * Math.cos(turn));
                under.add(this.level(along, across, BOTTOM));
                if (i == 0) continue;

                double width = SPREAD * Math.PI / 2.0d / pieces;
                Corner last = under.get(under.size() - 2), next = under.get(under.size() - 1);
                face(quads, sprite, true, new Corner(this.place(from, side * TOP_WIDTH, TOP), width / 2.0d, 0),
                        new Corner(last.at, 0, SLOPE), new Corner(next.at, width, SLOPE));
            }
        }
        face(quads, sprite, false, under.toArray(new Corner[0]));
        return quads;
    }

    // ---- making the faces ------------------------------------------------------------------

    // Adds a flat face with any number of corners, that is seen from above or from below. It is cut up
    // where the texture starts again, which is every block.
    private static void face(List<BakedQuad> quads, TextureAtlasSprite sprite, boolean fromAbove, Corner... corners) {
        Vec3 normal = corners[1].at.subtract(corners[0].at).cross(corners[2].at.subtract(corners[0].at)).normalize();
        List<Corner> whole = new ArrayList<>(List.of(corners));
        if (normal.y > 0.0d != fromAbove) {
            java.util.Collections.reverse(whole);
            normal = normal.scale(-1.0d);
        }

        int[] u = range(whole, true), v = range(whole, false);
        for (int i = u[0]; i < u[1]; i++) {
            for (int j = v[0]; j < v[1]; j++) {
                double left = i, top = j;
                List<Corner> piece = cut(cut(cut(cut(whole, c -> c.u - left), c -> left + 1.0d - c.u), c -> c.v - top), c -> top + 1.0d - c.v);
                for (int k = 1; k + 1 < piece.size(); k += 2) {
                    quads.add(quad(sprite, normal, i, j, piece.get(0), piece.get(k), piece.get(k + 1), piece.get(Math.min(k + 2, piece.size() - 1))));
                }
            }
        }
    }

    private static int[] range(List<Corner> corners, boolean across) {
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (Corner corner : corners) {
            min = Math.min(min, across ? corner.u : corner.v);
            max = Math.max(max, across ? corner.u : corner.v);
        }
        return new int[] {(int) Math.floor(min + 1.0e-6d), (int) Math.ceil(max - 1.0e-6d)};
    }

    // the part of a face where `inside` is not below zero
    private static List<Corner> cut(List<Corner> corners, Function<Corner, Double> inside) {
        List<Corner> kept = new ArrayList<>();
        for (int i = 0; i < corners.size(); i++) {
            Corner here = corners.get(i), next = corners.get((i + 1) % corners.size());
            double a = inside.apply(here), b = inside.apply(next);
            if (a >= 0.0d) kept.add(here);
            if (a > 0.0d && b < 0.0d || a < 0.0d && b > 0.0d) kept.add(here.blend(next, a / (a - b)));
        }
        return kept;
    }

    private static BakedQuad quad(TextureAtlasSprite sprite, Vec3 normal, int left, int top, Corner... corners) {
        // The game shades a face by the nearest of the six directions, which is not enough for a slope: its
        // own shade goes into its color instead. (For the same reason it is not given the soft shadows.)
        float x = (float) normal.x, y = (float) normal.y, z = (float) normal.z;
        float shade = QuadLighter.calculateShade(x, y, z, false);

        QuadBakingVertexConsumer.Buffered baker = new QuadBakingVertexConsumer.Buffered();
        baker.setSprite(sprite);
        baker.setDirection(y > 0.0f ? Direction.UP : Direction.DOWN);
        baker.setShade(false);
        baker.setHasAmbientOcclusion(false);
        for (Corner corner : corners) {
            baker.vertex(corner.at.x, corner.at.y, corner.at.z).color(shade, shade, shade, 1.0f)
                    .uv(sprite.getU((corner.u - left) * 16.0d), sprite.getV((corner.v - top) * 16.0d))
                    .uv2(0).normal(x, y, z).endVertex();
        }
        return baker.getQuad();
    }

    // ---- the finished model ----------------------------------------------------------------

    private record Baked(TrackShape shape, TextureAtlasSprite sprite, List<BakedQuad> bed, List<BakedQuad> endA, List<BakedQuad> endB) implements IDynamicBakedModel {
        // An end that runs on into the ballast of the next block is not seen, and is left out.
        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType renderType) {
            if (side != null) return List.of();

            boolean[][] goesOn = data.get(GOES_ON);
            List<BakedQuad> quads = new ArrayList<>(this.bed);
            if (goesOn == null || !goesOn[this.shape.ordinal()][0]) quads.addAll(this.endA);
            if (goesOn == null || !goesOn[this.shape.ordinal()][1]) quads.addAll(this.endB);
            return quads;
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return this.sprite;
        }

        @Override
        public ItemOverrides getOverrides() {
            return ItemOverrides.EMPTY;
        }
    }
}
