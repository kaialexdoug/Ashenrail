package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.IQuadTransformer;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.lighting.QuadLighter;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// Draws a curved piece of track.
//
// There is no separate curved model. The ordinary straight track model is laid end to end
// along the curve, and every corner of it is moved to where it would be if the block had been
// bent to follow the rails. So whatever the track model looks like, curves match it: a curve is
// the track it was laid with, bent - its sleepers, its third rail, and its lamps lit when it is
// live.
//
// A curve is drawn a hair higher than track blocks are, and its sleepers a hair lower: see
// HAIR.
public class TrackCurveRenderer implements BlockEntityRenderer<TrackCurveBlockEntity> {
    // the long faces of the rails are cut into this many slices per block, so that a rail
    // bends smoothly instead of turning a corner once per block
    private static final int SLICES_PER_BLOCK = 3;

    // numbers stored for each corner: position, texture position, brightness, normal
    private static final int STRIDE = 9;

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

    // The bent model, worked out once per curve. Positions are relative to the anchor block.
    private static final class Mesh {
        final float[] corners;   // STRIDE numbers per corner, four corners per face
        final int[] faceSegment; // which stretch of the curve each face belongs to, for lighting
        final int[] faceGlow;    // the light each face has of its own (a lit lamp's), or 0
        final BlockPos[] lightPos;

        Mesh(float[] corners, int[] faceSegment, int[] faceGlow, BlockPos[] lightPos) {
            this.corners = corners;
            this.faceSegment = faceSegment;
            this.faceGlow = faceGlow;
            this.lightPos = lightPos;
        }
    }

    public TrackCurveRenderer(BlockEntityRendererProvider.Context context) {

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
    // with, which the block that draws it remembers, along with whether a curve of powered
    // track is live, and whether it lies on ballast (see TrackFillerBlock).
    private static BlockState straightTrack(TrackCurveBlockEntity blockEntity) {
        BlockState filler = blockEntity.getBlockState();
        TrackMaterial material = filler.getOptionalValue(TrackFillerBlock.MATERIAL).orElse(TrackMaterial.OAK);
        boolean electrified = filler.getOptionalValue(TrackFillerBlock.ELECTRIFIED).orElse(false);

        BlockState track = AshenRail.trackBlock(material, electrified).defaultBlockState().setValue(TrackBlock.SHAPE, TrackShape.Z);
        if (electrified) track = track.setValue(PoweredTrackBlock.POWERED, filler.getValue(TrackFillerBlock.POWERED));
        return track.setValue(TrackBlock.BALLAST, filler.getOptionalValue(TrackFillerBlock.BALLAST).orElse(false));
    }

    private static Mesh build(TrackCurveBlockEntity blockEntity, TrackEdge edge, BlockState track) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(track);
        RandomSource random = RandomSource.create(42L);

        List<BakedQuad> quads = new ArrayList<>(model.getQuads(track, null, random, ModelData.EMPTY, null));
        for (Direction side : Direction.values()) {
            quads.addAll(model.getQuads(track, side, random, ModelData.EMPTY, null));
        }

        // cut the model's faces up ready for bending
        List<Corner[]> faces = new ArrayList<>();
        List<Integer> faceEnd = new ArrayList<>();
        List<Boolean> faceShaded = new ArrayList<>();
        List<Boolean> faceSleeper = new ArrayList<>();
        List<Integer> faceGlows = new ArrayList<>();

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
            // ends of the block: those are for the two ends of the curve, below.)
            boolean end = maxZ < 0.001f || minZ > 0.999f;
            boolean underside = quad.getDirection() == Direction.DOWN && maxY < 0.001f;
            if ((end || underside) && !ballast) continue;

            // slice the face across the direction of travel, so it can follow the bend
            int slices = end ? 1 : Math.max(1, (int) Math.ceil((maxZ - minZ) * SLICES_PER_BLOCK - 0.001f));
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

                faces.add(piece);
                faceEnd.add(!end ? 0 : maxZ < 0.001f ? -1 : 1);
                // (the shade of ballast is in its color, for the way the model runs: here it is
                // worked out again)
                faceShaded.add(quad.isShade() || ballast);
                // (the sleepers are the part of a track drawn with the game's own textures)
                faceSleeper.add(!quad.getSprite().contents().name().getNamespace().equals(AshenRail.MODID));
                // (a face that glows has its light written into it when the model is made)
                faceGlows.add(quad.getVertices()[IQuadTransformer.UV2]);
            }
        }

        // one copy of the model per block of curve, stretched a little to fit exactly
        int segments = Math.max(1, (int) Math.round(edge.length));
        double segmentLength = edge.length / segments;
        BlockPos origin = blockEntity.getBlockPos();
        double lift = (BLOCK_HEIGHTS + blockEntity.getLayer()) * HAIR;

        float[] out = new float[faces.size() * segments * 4 * STRIDE];
        int[] faceSegment = new int[faces.size() * segments];
        int[] faceGlow = new int[faces.size() * segments];
        BlockPos[] lightPos = new BlockPos[segments];

        int cursor = 0;
        int face = 0;

        for (int segment = 0; segment < segments; segment++) {
            Vec3 middle = edge.positionAt((segment + 0.5d) * segmentLength);
            lightPos[segment] = BlockPos.containing(middle.x, middle.y + 0.1d, middle.z);

            for (int i = 0; i < faces.size(); i++) {
                // (an end of the ballast, and not the end of the curve)
                if (faceEnd.get(i) < 0 && segment > 0 || faceEnd.get(i) > 0 && segment < segments - 1) continue;

                double raised = faceSleeper.get(i) ? -lift : lift;
                faceGlow[face] = faceGlows.get(i);
                faceSegment[face++] = segment;

                for (Corner corner : faces.get(i)) {
                    double distance = (segment + corner.z) * segmentLength;
                    // (past the ends of the curve: straight on)
                    double within = Mth.clamp(distance, 0.0d, edge.length);
                    Vec3 along = edge.tangentAt(within);
                    Vec3 centre = edge.positionAt(within).add(along.scale(distance - within));

                    // "east" for a track heading south; turns with the track
                    double sideX = along.z;
                    double sideZ = -along.x;
                    double side = corner.x - 0.5d;

                    out[cursor++] = (float) (centre.x + sideX * side - origin.getX());
                    out[cursor++] = (float) (centre.y + corner.y + raised - origin.getY());
                    out[cursor++] = (float) (centre.z + sideZ * side - origin.getZ());
                    out[cursor++] = corner.u;
                    out[cursor++] = corner.v;

                    // which way the face points once it has been turned to follow the track
                    // (a baked normal is three signed bytes)
                    float facesX = (byte) corner.normal / 127.0f, facesZ = (byte) (corner.normal >> 16) / 127.0f;
                    float normalX = (float) (sideX * facesX + along.x * facesZ);
                    float normalY = (byte) (corner.normal >> 8) / 127.0f;
                    float normalZ = (float) (sideZ * facesX + along.z * facesZ);

                    // the same side-dependent shading every block gets
                    out[cursor++] = faceShaded.get(i) ? QuadLighter.calculateShade(normalX, normalY, normalZ, false) : 1.0f;
                    out[cursor++] = normalX;
                    out[cursor++] = normalY;
                    out[cursor++] = normalZ;
                }
            }
        }

        return new Mesh(Arrays.copyOf(out, cursor), Arrays.copyOf(faceSegment, face), faceGlow, lightPos);
    }

    @Override
    public void render(TrackCurveBlockEntity blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        TrackEdge edge = blockEntity.getEdge();
        Level level = blockEntity.getLevel();
        if (edge == null || level == null) return;

        // The bent model is kept, one for each look the curve has had: a curve of powered
        // track has two, with its lamps off and with them on.
        BlockState track = straightTrack(blockEntity);
        if (!(blockEntity.clientMesh instanceof Map)) {
            blockEntity.clientMesh = new IdentityHashMap<BlockState, Mesh>();
        }
        @SuppressWarnings("unchecked")
        Map<BlockState, Mesh> meshes = (Map<BlockState, Mesh>) blockEntity.clientMesh;
        Mesh mesh = meshes.computeIfAbsent(track, state -> build(blockEntity, edge, state));

        // each block's worth of track is lit by the light where it actually is
        int[] light = new int[mesh.lightPos.length];
        for (int i = 0; i < light.length; i++) {
            light[i] = LevelRenderer.getLightColor(level, mesh.lightPos[i]);
        }

        // the same way ordinary track blocks are drawn, so the two look identical
        VertexConsumer consumer = buffer.getBuffer(RenderType.solid());
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        float[] corners = mesh.corners;
        for (int face = 0; face < mesh.faceSegment.length; face++) {
            int faceLight = light[mesh.faceSegment[face]];

            // a face that glows is never darker than its own light (block light and sky light,
            // each in half of the number)
            int glow = mesh.faceGlow[face];
            if (glow != 0) {
                faceLight = Math.max(faceLight & 0xFFFF, glow & 0xFFFF) | (Math.max(faceLight >>> 16, glow >>> 16) << 16);
            }

            for (int corner = 0; corner < 4; corner++) {
                int at = (face * 4 + corner) * STRIDE;
                float shade = corners[at + 5];

                consumer.vertex(pose, corners[at], corners[at + 1], corners[at + 2])
                        .color(shade, shade, shade, 1.0f)
                        .uv(corners[at + 3], corners[at + 4])
                        .uv2(faceLight)
                        .normal(normal, corners[at + 6], corners[at + 7], corners[at + 8])
                        .endVertex();
            }
        }
    }

    // The curve reaches well beyond the block this renderer is attached to, so it has to keep
    // being drawn when that one block is off screen or hidden.
    @Override
    public boolean shouldRenderOffScreen(TrackCurveBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }
}
