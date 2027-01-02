package com.ashenlight.ashenrail;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.IQuadTransformer;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import net.minecraftforge.client.model.lighting.QuadLighter;

import java.util.ArrayList;
import java.util.List;

// Draws a curved piece of track.
//
// There is no separate curved model. The ordinary straight track model is laid end to end
// along the curve, and every corner of it is moved to where it would be if the block had been
// bent to follow the rails. So whatever the track model looks like, curves match it: a curve is
// the track it was laid with, bent - its sleepers, its third rail, and its lamps lit when it is
// live.
//
// A curve is drawn by the blocks it runs over, each of them a block's length of it: its own blocks,
// and those of track that it crosses (see TrackCurveBlockEntity.stretchesAt). This is the model of both,
// with that added to what they look like themselves. So to the game a curve is blocks like any others,
// which it works out once and not for every picture.
//
// A curve is drawn a hair higher than track blocks are, and its sleepers a hair lower: see
// HAIR.
public class TrackCurveModel extends BakedModelWrapper<BakedModel> {
    // the long faces of the rails are cut into this many slices per block, so that a rail
    // bends smoothly instead of turning a corner once per block
    private static final int SLICES_PER_BLOCK = 3;

    // Track runs over track: a curve over the line it branches from at a junction, and tracks
    // that cross. Two faces at the very same height flicker, because the game cannot tell which
    // of them is in front. So every kind of track that can run over another is drawn at a height
    // of its own, a hair apart - a thousandth of a block, a sixtieth of a pixel of the texture:
    // its rails that much higher, and its sleepers that much lower (a sleeper drawn higher would
    // show through the foot of a rail that runs over it).
    //
    // Track blocks have the first heights: straight track none, diagonal track one hair, and a
    // track laid across another in its block two or three (their models are made that way, by
    // model_tools/TrackModelBuilder.js). A curve has the next above those for each layer it is
    // on, and curves that run over each other are on different layers (see TrackLinker).
    private static final double HAIR = 0.001d;
    private static final int BLOCK_HEIGHTS = 3;

    private static final ModelProperty<List<TrackCurveBlockEntity.Stretch>> STRETCHES = new ModelProperty<>();
    private static final ModelProperty<BlockPos> AT = new ModelProperty<>();

    public TrackCurveModel(BakedModel own) {
        super(own);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        List<TrackCurveBlockEntity.Stretch> stretches = TrackCurveBlockEntity.stretchesAt(pos);
        boolean ballast = state.getBlock() instanceof TrackBlock && TrackBallast.isOn(state);
        if (stretches.isEmpty() && !ballast) return data;

        ModelData.Builder more = data.derive();
        if (!stretches.isEmpty()) more.with(STRETCHES, stretches).with(AT, pos.immutable());
        // (the game does not ask the ballast itself, which is a part of the model of a track)
        if (ballast) more.with(TrackBallastModel.GOES_ON, TrackBallastModel.goesOn(level, pos, state));
        return more.build();
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType renderType) {
        List<BakedQuad> own = super.getQuads(state, side, random, data, renderType);
        List<TrackCurveBlockEntity.Stretch> stretches = data.get(STRETCHES);
        if (stretches == null || side != null || renderType != null && renderType != RenderType.solid()) return own;

        List<BakedQuad> quads = new ArrayList<>(own);
        for (TrackCurveBlockEntity.Stretch stretch : stretches) bend(stretch, data.get(AT), quads);
        return quads;
    }

    // one corner of a face of the straight model, in block units
    private record Corner(float x, float y, float z, float u, float v, int normal) {
        Corner blend(Corner other, float amount) {
            return new Corner(
                    x + (other.x - x) * amount,
                    y + (other.y - y) * amount,
                    z + (other.z - z) * amount,
                    u + (other.u - u) * amount,
                    v + (other.v - v) * amount,
                    normal
            );
        }
    }

    private static Corner[] readCorners(BakedQuad quad) {
        // a baked face is four corners of eight numbers each: x y z, colour, u v, light, normal
        int[] data = quad.getVertices();
        int size = data.length / 4;

        Corner[] corners = new Corner[4];
        for (int i = 0; i < 4; i++) {
            int at = i * size;
            corners[i] = new Corner(
                    Float.intBitsToFloat(data[at]),
                    Float.intBitsToFloat(data[at + 1]),
                    Float.intBitsToFloat(data[at + 2]),
                    Float.intBitsToFloat(data[at + 4]),
                    Float.intBitsToFloat(data[at + 5]),
                    data[at + IQuadTransformer.NORMAL]
            );
        }
        return corners;
    }

    // The straight track a curve is a bent copy of, running north-south: the track it was laid
    // with, whether it is live, if that is powered track, and the ballast it lies on.
    private static BlockState straightTrack(TrackCurveBlockEntity curve) {
        BlockState filler = curve.getBlockState();
        BlockState track = AshenRail.trackBlock(curve.getMaterial(), curve.isElectrified()).defaultBlockState()
                .setValue(TrackBlock.SHAPE, TrackShape.Z)
                .setValue(TrackBlock.BALLAST, filler.getOptionalValue(TrackFillerBlock.BALLAST).orElse(BallastKind.NONE));
        return track.hasProperty(PoweredTrackBlock.POWERED)
                ? track.setValue(PoweredTrackBlock.POWERED, filler.getOptionalValue(TrackFillerBlock.POWERED).orElse(false)) : track;
    }

    // Adds a block's length of a curve: one copy of the model, stretched a little so that they fit exactly.
    // `origin`: the block that draws it.
    private static void bend(TrackCurveBlockEntity.Stretch stretch, BlockPos origin, List<BakedQuad> out) {
        BlockState track = straightTrack(stretch.curve());
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(track);
        RandomSource random = RandomSource.create(42L);

        List<BakedQuad> quads = new ArrayList<>(model.getQuads(track, null, random, ModelData.EMPTY, null));
        for (Direction side : Direction.values()) {
            quads.addAll(model.getQuads(track, side, random, ModelData.EMPTY, null));
        }

        double lift = (BLOCK_HEIGHTS + stretch.curve().getLayer()) * HAIR;

        for (BakedQuad quad : quads) {
            Corner[] corners = readCorners(quad);
            boolean ballast = TrackBallastModel.isBallast(quad);

            float minZ = Float.MAX_VALUE, maxZ = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (Corner corner : corners) {
                minZ = Math.min(minZ, corner.z);
                maxZ = Math.max(maxZ, corner.z);
                maxY = Math.max(maxY, corner.y);
            }

            // The flat ends of the rails would sit hidden inside the next copy of the model,
            // and the underside lies on the ground. (The ends of its ballast slope down past the
            // ends of the block: those are for the two ends of the curve.)
            boolean start = maxZ < 0.001f, end = minZ > 0.999f;
            boolean underside = quad.getDirection() == Direction.DOWN && maxY < 0.001f;
            if (ballast ? start && stretch.number() > 0 || end && stretch.number() < stretch.of() - 1 : start || end || underside) continue;

            // (the sleepers are the part of a track drawn with the game's own textures)
            boolean sleeper = !quad.getSprite().contents().name().getNamespace().equals(AshenRail.MODID);
            // (the shade of ballast is in its color, for the way the model runs: here it is
            // worked out again)
            boolean shaded = quad.isShade() || ballast;

            // slice the face across the direction of travel, so it can follow the bend
            int slices = start || end ? 1 : Math.max(1, (int) Math.ceil((maxZ - minZ) * SLICES_PER_BLOCK - 0.001f));
            boolean alongFirstEdge = Math.abs(corners[1].z - corners[0].z) > Math.abs(corners[2].z - corners[1].z);

            for (int slice = 0; slice < slices; slice++) {
                float from = (float) slice / slices;
                float to = (float) (slice + 1) / slices;

                Corner[] piece = alongFirstEdge
                        ? new Corner[]{
                                corners[0].blend(corners[1], from), corners[0].blend(corners[1], to),
                                corners[3].blend(corners[2], to), corners[3].blend(corners[2], from)}
                        : new Corner[]{
                                corners[0].blend(corners[3], from), corners[1].blend(corners[2], from),
                                corners[1].blend(corners[2], to), corners[0].blend(corners[3], to)};
                out.add(bent(stretch, origin, quad, piece, sleeper ? -lift : lift, shaded));
            }
        }
    }

    // a face of the straight model, with its corners moved to where they are on the curve
    private static BakedQuad bent(TrackCurveBlockEntity.Stretch stretch, BlockPos origin, BakedQuad quad, Corner[] corners, double raised, boolean shaded) {
        // (the texture and the light of its own that a lit lamp has stay as they are)
        int[] data = quad.getVertices().clone();
        int size = data.length / 4;
        TrackEdge edge = stretch.edge();
        Vec3 facing = Vec3.ZERO;

        for (int i = 0; i < 4; i++) {
            Corner corner = corners[i];
            double distance = (stretch.number() + corner.z) * edge.length / stretch.of();
            // (past the ends of the curve: straight on)
            double within = Mth.clamp(distance, 0.0d, edge.length);
            Vec3 along = edge.tangentAt(within);
            Vec3 centre = edge.positionAt(within).add(along.scale(distance - within));

            // "east" for a track heading south; turns with the track, and stays level. And
            // up from the track, which leans back where it climbs.
            double level = along.horizontalDistance();
            Vec3 aside = new Vec3(along.z / level, 0.0d, -along.x / level);
            Vec3 up = along.cross(aside);
            Vec3 at = centre.add(aside.scale(corner.x - 0.5d)).add(up.scale(corner.y + raised));

            // which way the face points once it has been turned to follow the track
            // (a baked normal is three signed bytes)
            Vec3 normal = aside.scale((byte) corner.normal / 127.0d)
                    .add(up.scale((byte) (corner.normal >> 8) / 127.0d))
                    .add(along.scale((byte) (corner.normal >> 16) / 127.0d));
            facing = facing.add(normal);

            // The same side-dependent shading every block gets, only for the way it really points: the game
            // would go by the nearest of the six directions, so it is in the color instead.
            int shade = !shaded ? 255 : Math.round(255.0f * QuadLighter.calculateShade((float) normal.x, (float) normal.y, (float) normal.z, false));

            data[i * size] = Float.floatToRawIntBits((float) (at.x - origin.getX()));
            data[i * size + 1] = Float.floatToRawIntBits((float) (at.y - origin.getY()));
            data[i * size + 2] = Float.floatToRawIntBits((float) (at.z - origin.getZ()));
            data[i * size + IQuadTransformer.COLOR] = 0xFF000000 | shade << 16 | shade << 8 | shade;
            data[i * size + 4] = Float.floatToRawIntBits(corner.u);
            data[i * size + 5] = Float.floatToRawIntBits(corner.v);
            data[i * size + IQuadTransformer.NORMAL] = signedByte(normal.x) | signedByte(normal.y) << 8 | signedByte(normal.z) << 16;
        }
        return new BakedQuad(data, -1, Direction.getNearest(facing.x, facing.y, facing.z), quad.getSprite(), false, false);
    }

    private static int signedByte(double part) {
        return (int) Math.round(Mth.clamp(part, -1.0d, 1.0d) * 127.0d) & 0xFF;
    }
}
