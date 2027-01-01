package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.Tender;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.function.Function;

// How the tender moves, and the coal in it. The boxes themselves are in TenderParts, which is
// written by model_tools/RollingStockBuilder.java. It has the same bogies as the ore car, and
// so moves the way that does; the buffers at its ends are parts of their own.
//
// The coal is not in the boxes, because there can be nine different heights of it, and because
// it is drawn with the picture of the game's own block of coal: one pixel of that for every
// pixel of the tender.
public class TenderModel<T extends Entity> extends OreCarModel<T> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "tender"), "main");

	private static final ResourceLocation COAL = new ResourceLocation("block/coal_block");
	// (the pieces in the chute are seen from close by: they have the picture of a piece of coal)
	private static final ResourceLocation PIECE = new ResourceLocation("item/coal");

	// The pieces of coal on the coal in the chute: {from x, from z, to x, to z, how far it stands
	// out, and the place in the picture, across and down}, in pixels, z from the chute's hinge.
	private static final float[][] PIECES = {
			{-1.9f, 0.3f, -0.4f, 1.8f, 0.7f, 5, 4},
			{0.1f, 0.1f, 1.8f, 1.3f, 1.0f, 8, 5},
			{-1.1f, 2.0f, 0.6f, 3.4f, 1.1f, 7, 7},
			{0.8f, 1.6f, 2.0f, 3.0f, 0.5f, 4, 7},
			{-2.0f, 2.3f, -1.3f, 3.7f, 0.5f, 9, 7},
			{-1.8f, 3.9f, -0.2f, 5.1f, 0.8f, 5, 8},
			{0.0f, 3.6f, 1.9f, 4.9f, 0.6f, 7, 4},
	};

	// How high the coal reaches, in pixels above the foot of the track: the lowest layer, and
	// how much higher each one after it is. The ninth is just under the brim.
	private static final float LOWEST_LAYER = TenderParts.BUNKER_FLOOR + 2.0f;
	private static final float LAYER_STEP = 1.5f;

	// the coal is heaped up a little in the middle, in two steps of a pixel: {from x, from z, to x, to z}
	private static final float[][] HEAP = {
			{-5.0f, 6.0f, 5.0f, 15.0f},
			{-3.0f, 8.0f, 2.0f, 12.0f},
	};

	// The chute hangs from the foot of its opening. Open, it slopes down out of it, as it is made;
	// closed, it stands upright in it, and its floor is the lid.
	private static final float CHUTE_CLOSED = Mth.HALF_PI;

	private final ModelPart chute;
	// how far it is open, 0 to 1. (The item is drawn with it open.)
	private float chuteSwing = 1.0f;

	private final ModelPart buffersfront;
	private final ModelPart buffersback;

	public TenderModel(ModelPart root) {
		super(root);
		this.chute = this.wholebody.getChild("chute_r1");
		this.buffersfront = root.getChild("buffersfront");
		this.buffersback = root.getChild("buffersback");
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
		if (!(entity instanceof Tender tender)) return;

		// (the renderer hands over how far the game is between two ticks here, not the car's age)
		this.chuteSwing = tender.getChuteSwing(ageInTicks);
		this.chute.xRot = Mth.lerp(this.chuteSwing, CHUTE_CLOSED, this.chute.getInitialPose().xRot);
	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		super.renderToBuffer(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		buffersfront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		buffersback.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}

	// Draws the coal, `layer` (1 to 9) layers of it, where the body of the tender is now: after
	// renderToBuffer, with the pose that was called with.
	public void renderCoal(PoseStack poseStack, MultiBufferSource buffers, int packedLight, int packedOverlay, int layer) {
		Function<ResourceLocation, TextureAtlasSprite> atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
		TextureAtlasSprite sprite = atlas.apply(COAL);
		VertexConsumer consumer = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

		poseStack.pushPose();
		this.wholebody.translateAndRotate(poseStack);
		// (from here on: x across, heights above the foot of the track, z toward the nose, all in
		// pixels - the body's own numbers count down from its pivot)
		float pivot = 24.0f - this.wholebody.getInitialPose().y;
		Coal coal = new Coal(poseStack.last(), consumer, sprite, packedLight, packedOverlay, pivot);

		float half = TenderParts.BUNKER_HALF_WIDTH, back = TenderParts.BUNKER_BACK, front = TenderParts.BUNKER_FRONT;
		float height = LOWEST_LAYER + (layer - 1) * LAYER_STEP;
		coal.top(-half, back, half, front, height);
		for (int step = 0; step < HEAP.length; step++) {
			coal.block(HEAP[step][0], HEAP[step][1], HEAP[step][2], HEAP[step][3], height + step, height + step + 1.0f);
		}

		// what is seen of it through the opening at the front, and the coal lying in the chute
		coal.front(-half, half, TenderParts.BUNKER_FLOOR, height, front - 0.05f);
		if (this.chuteSwing > 0.0f) {
			// (measured from the chute's hinge. The coal slides back in as the chute folds up.)
			float reach = (TenderParts.CHUTE_LONG - 0.6f) * this.chuteSwing, slid = (1.0f - this.chuteSwing) * TenderParts.CHUTE_LONG;
			float bed = TenderParts.CHUTE_FLOOR + 0.4f;
			this.chute.translateAndRotate(poseStack);
			new Coal(poseStack.last(), consumer, sprite, packedLight, packedOverlay, 0.0f)
					.top(-TenderParts.CHUTE_HALF_WIDTH, 0.0f, TenderParts.CHUTE_HALF_WIDTH, reach, bed);

			Coal pieces = new Coal(poseStack.last(), consumer, atlas.apply(PIECE), packedLight, packedOverlay, 0.0f);
			for (float[] piece : PIECES) {
				if (piece[1] < slid - 1.0f) continue;   // (back in the bunker)
				pieces.piece(piece[0], piece[1] - slid, piece[2], piece[3] - slid, bed - 0.1f, bed + piece[4], piece[5], piece[6]);
			}
		}

		poseStack.popPose();
	}

	// puts down sides of coal, each with the piece of the picture that belongs to its place
	private record Coal(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite, int light, int overlay, float pivot) {
		private void corner(float x, float h, float z, float u, float v, float nx, float up, float nz) {
			this.consumer.vertex(this.pose.pose(), x / 16.0f, (this.pivot - h) / 16.0f, z / 16.0f)
					.color(255, 255, 255, 255)
					.uv(this.sprite.getU(u), this.sprite.getV(v))
					.overlayCoords(this.overlay)
					.uv2(this.light)
					.normal(this.pose.normal(), nx, -up, nz)
					.endVertex();
		}

		// (the bunker is 14 pixels wide and reaches from 4 to 17, and the chute from 0 to 6: both fit
		// into the 16 of the picture, going round it)
		private static float acrossPicture(float x) {
			return x + 8.0f;
		}

		private static float alongPicture(float z) {
			return z < 2.0f ? z + 2.0f : z - 2.0f;
		}

		void top(float x0, float z0, float x1, float z1, float h) {
			corner(x0, h, z0, acrossPicture(x0), alongPicture(z0), 0, 1, 0);
			corner(x0, h, z1, acrossPicture(x0), alongPicture(z1), 0, 1, 0);
			corner(x1, h, z1, acrossPicture(x1), alongPicture(z1), 0, 1, 0);
			corner(x1, h, z0, acrossPicture(x1), alongPicture(z0), 0, 1, 0);
		}

		// a step of the heap: its top and its four sides
		void block(float x0, float z0, float x1, float z1, float h0, float h1) {
			top(x0, z0, x1, z1, h1);
			for (int end = 0; end < 2; end++) {
				float z = end == 0 ? z0 : z1, nz = end == 0 ? -1 : 1;
				corner(x0, h0, z, acrossPicture(x0), 1, 0, 0, nz);
				corner(x0, h1, z, acrossPicture(x0), 0, 0, 0, nz);
				corner(x1, h1, z, acrossPicture(x1), 0, 0, 0, nz);
				corner(x1, h0, z, acrossPicture(x1), 1, 0, 0, nz);

				float x = end == 0 ? x0 : x1, nx = end == 0 ? -1 : 1;
				corner(x, h0, z0, alongPicture(z0), 1, nx, 0, 0);
				corner(x, h1, z0, alongPicture(z0), 0, nx, 0, 0);
				corner(x, h1, z1, alongPicture(z1), 0, nx, 0, 0);
				corner(x, h0, z1, alongPicture(z1), 1, nx, 0, 0);
			}
		}

		// a small piece that lies on the rest, with the part of the picture from (u, v) on: its top,
		// and its four sides with the edges of that part
		void piece(float x0, float z0, float x1, float z1, float h0, float h1, float u, float v) {
			float wide = x1 - x0, deep = z1 - z0, tall = h1 - h0;
			corner(x0, h1, z0, u, v, 0, 1, 0);
			corner(x0, h1, z1, u, v + deep, 0, 1, 0);
			corner(x1, h1, z1, u + wide, v + deep, 0, 1, 0);
			corner(x1, h1, z0, u + wide, v, 0, 1, 0);
			for (int end = 0; end < 2; end++) {
				float z = end == 0 ? z0 : z1, nz = end == 0 ? -1 : 1, down = end == 0 ? v : v + 1;
				corner(x0, h0, z, u, down + tall, 0, 0, nz);
				corner(x0, h1, z, u, down, 0, 0, nz);
				corner(x1, h1, z, u + wide, down, 0, 0, nz);
				corner(x1, h0, z, u + wide, down + tall, 0, 0, nz);

				float x = end == 0 ? x0 : x1, nx = end == 0 ? -1 : 1, across = end == 0 ? u : u + 1;
				corner(x, h0, z0, across, v + tall, nx, 0, 0);
				corner(x, h1, z0, across, v, nx, 0, 0);
				corner(x, h1, z1, across + deep, v, nx, 0, 0);
				corner(x, h0, z1, across + deep, v + tall, nx, 0, 0);
			}
		}

		// an upright side that faces the nose
		void front(float x0, float x1, float h0, float h1, float z) {
			corner(x0, h0, z, acrossPicture(x0), h1 - h0, 0, 0, 1);
			corner(x0, h1, z, acrossPicture(x0), 0, 0, 0, 1);
			corner(x1, h1, z, acrossPicture(x1), 0, 0, 0, 1);
			corner(x1, h0, z, acrossPicture(x1), h1 - h0, 0, 0, 1);
		}

	}
}
