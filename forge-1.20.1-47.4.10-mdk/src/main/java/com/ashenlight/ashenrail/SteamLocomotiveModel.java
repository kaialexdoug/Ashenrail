package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

// How the steam locomotive moves and glows. The boxes themselves are in SteamLocomotiveParts,
// which is written by model_tools/RollingStockBuilder.java from the model drawn in Blockbench.
public class SteamLocomotiveModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "steamlocomotivemodel"), "main");

	public static final double WHEEL_RADIUS = 0.3125d; // radius of the big wheels in minecraft blocks.

	// how far the rods' pins are from the middle of the big wheels, in pixels
	private static final double PISTON_RADIUS = 3.1716d;

	// The locomotive rides on two bogies. The front one is the single axle with small wheels,
	// the rear one the two axles with big wheels that the rods join.
	private final ModelPart bogieFront;
	private final ModelPart bogieRear;
	private final ModelPart wheelandaxle;
	private final ModelPart wheelandaxle2;
	private final ModelPart wheelandaxle3;
	private final ModelPart pistonleft;
	private final ModelPart pistonright;
	private final ModelPart underside;
	private final ModelPart couplerfront;
	private final ModelPart couplerback;
	private final ModelPart wholebody;
	private final ModelPart headlight;
	private final ModelPart headlightbulb;
	// the pictures of the fire in the firebox, on the front wall of the cab. one of them is drawn
	// at a time, over the dark arch that is painted there, while the fire is lit.
	private final ModelPart firebox;
	private final ModelPart[] firePictures = new ModelPart[SteamLocomotiveParts.FIRE_PICTURES];
	// for how many ticks each is seen
	private static final int FIRE_PICTURE_TICKS = 2;

	// The headlight is lit while the fire is. (The item is drawn with it lit.)
	private boolean headlightOn = true;
	// which picture of the fire is seen, or -1 while it is out. (The item is drawn with it out.)
	private int firePicture = -1;
	// how dark it is drawn while it is off (1 = as bright as the rest of the locomotive)
	private static final float UNLIT_LAMP = 0.4f;

	public SteamLocomotiveModel(ModelPart root) {
		this.bogieFront = root.getChild("bogie_front");
		this.wheelandaxle3 = this.bogieFront.getChild("wheelandaxle3");
		this.bogieRear = root.getChild("bogie_rear");
		this.wheelandaxle = this.bogieRear.getChild("wheelandaxle");
		this.wheelandaxle2 = this.bogieRear.getChild("wheelandaxle2");
		this.pistonleft = this.bogieRear.getChild("pistonleft");
		this.pistonright = this.bogieRear.getChild("pistonright");
		this.underside = root.getChild("underside");
		this.couplerfront = this.underside.getChild("couplerfront");
		this.couplerback = this.underside.getChild("couplerback");
		this.wholebody = root.getChild("wholebody");
		this.headlight = this.wholebody.getChild("headlight");
		this.headlightbulb = this.headlight.getChild("headlightbulb");
		this.firebox = this.wholebody.getChild("firebox");
		for (int i = 0; i < this.firePictures.length; i++) this.firePictures[i] = this.firebox.getChild("fire" + i);
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		float partialTicks = ageInTicks;
		TrainCar trainCar = (TrainCar) entity;

		double rotation = Mth.lerp(
				partialTicks,
				(float) trainCar.getPrevWheelRotation(),
				(float) trainCar.getWheelRotation()
		);

		this.wheelandaxle.xRot = (float) rotation;
		this.wheelandaxle2.xRot = (float) rotation;
		// the front wheels are smaller, so they turn faster to cover the same ground
		this.wheelandaxle3.xRot = (float) (rotation * SteamLocomotiveParts.FRONT_WHEEL_TURNS);

		// the rods go round with the big wheels. they belong to the rear bogie, so their
		// position is counted from its pivot.
		double pistonZOffset = PISTON_RADIUS * Math.sin(rotation);
		double pistonYOffset = PISTON_RADIUS * Math.cos(rotation);

		this.pistonleft.z = SteamLocomotiveParts.ROD_Z + (float) pistonZOffset;
		this.pistonleft.y = SteamLocomotiveParts.ROD_Y + (float) pistonYOffset;

		this.pistonright.z = SteamLocomotiveParts.ROD_Z + (float) pistonZOffset;
		this.pistonright.y = SteamLocomotiveParts.ROD_Y + (float) pistonYOffset;

		// Each bogie points along the track under it. The body is already turned the way the
		// locomotive as a whole points, so a bogie only needs the difference.
		this.bogieFront.yRot = trainCar.getBogieTurn(0, partialTicks) * Mth.DEG_TO_RAD;
		this.bogieRear.yRot = trainCar.getBogieTurn(1, partialTicks) * Mth.DEG_TO_RAD;

		// the body leans outward in curves, and sways back upright after them
		TrainCarRenderer.leanBody(this.wholebody, trainCar, partialTicks);

		// each coupler turns toward the coupler it holds
		TrainCarRenderer.poseCoupler(this.couplerfront, trainCar, true, partialTicks);
		TrainCarRenderer.poseCoupler(this.couplerback, trainCar, false, partialTicks);

		this.headlightOn = trainCar instanceof SteamLocomotive locomotive && locomotive.isFireLit();
		this.firePicture = this.headlightOn ? trainCar.tickCount / FIRE_PICTURE_TICKS % this.firePictures.length : -1;
	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		bogieFront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		bogieRear.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		underside.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);

		// Draw the body without the bulb (skipDraw only suppresses the bulb's own cubes), and
		// without the fire.
		headlightbulb.skipDraw = true;
		firebox.visible = false;
		wholebody.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		headlightbulb.skipDraw = false;
		firebox.visible = true;

		// the fire, at full brightness: it glows in the dark
		if (this.firePicture >= 0) {
			poseStack.pushPose();
			wholebody.translateAndRotate(poseStack);
			firebox.translateAndRotate(poseStack);
			this.firePictures[this.firePicture].render(poseStack, vertexConsumer, LightTexture.FULL_BRIGHT, packedOverlay, red, green, blue, alpha);
			poseStack.popPose();
		}

		// Draw the bulb on its own, re-applying its ancestors' transforms: at full brightness
		// while it is lit, so that it glows in the dark, and darker than it is painted while
		// it is off.
		poseStack.pushPose();
		wholebody.translateAndRotate(poseStack);
		headlight.translateAndRotate(poseStack);
		if (this.headlightOn) {
			headlightbulb.render(poseStack, vertexConsumer, LightTexture.FULL_BRIGHT, packedOverlay, red, green, blue, alpha);
		} else {
			headlightbulb.render(poseStack, vertexConsumer, packedLight, packedOverlay, red * UNLIT_LAMP, green * UNLIT_LAMP, blue * UNLIT_LAMP, alpha);
		}
		poseStack.popPose();
	}
}
