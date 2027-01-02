package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

// How the electric locomotive moves and glows, with two cabs or with one. The boxes themselves are in
// ElectricLocomotiveParts and SingleCabElectricLocomotiveParts, which are written by
// model_tools/ElectricLocoBuilder.java. (The parts of both have the same names.)
public class ElectricLocomotiveModel<T extends Entity> extends EntityModel<T> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "electric_locomotive"), "main");
	public static final ModelLayerLocation SINGLE_CAB = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "single_cab_electric_locomotive"), "main");

	public static final double WHEEL_RADIUS = ElectricLocomotiveParts.WHEEL_RADIUS;

	// how dark a lamp that is off is drawn (1 = as bright as the rest of the locomotive)
	private static final float UNLIT_LAMPS = 0.4f;

	private final ModelPart bogieFront;
	private final ModelPart bogieRear;
	private final ModelPart[] axles = new ModelPart[ElectricLocomotiveParts.AXLE_COUNT];
	private final ModelPart underframe;
	private final ModelPart couplerfront;
	private final ModelPart couplerback;
	private final ModelPart wholebody;
	// the white lamps of each end: the headlight's bulb and the two marker lamps (and at the rear of
	// one with a single cab, two headlights)
	private final ModelPart lightsFront;
	private final ModelPart lightsRear;
	// the two small red tail lamps of each end
	private final ModelPart tailFront;
	private final ModelPart tailRear;
	// what is inside the two cabs, which is drawn lit while their lights are on (see
	// InteriorLights)
	private final ModelPart inside;
	private final ModelPart glow;
	private final ModelPart lightsInside;

	// The end facing the way the locomotive is set to drive shows its white lamps, and the
	// other end its red ones - while the locomotive is switched on. Switched off, it is dark.
	// (The item is drawn with the lamps of a locomotive that is switched on.)
	private boolean drivingBackwards = false;
	private boolean powered = true;
	// (the item is drawn with the lights in its cabs off)
	private boolean interiorLit = false;

	public ElectricLocomotiveModel(ModelPart root) {
		this.bogieFront = root.getChild("bogie_front");
		this.bogieRear = root.getChild("bogie_rear");
		// the first half of the axles are under the front bogie, the rest under the rear one
		for (int i = 0; i < this.axles.length; i++) {
			ModelPart bogie = (i < this.axles.length / 2) ? this.bogieFront : this.bogieRear;
			this.axles[i] = bogie.getChild("axle" + (i + 1));
		}
		this.underframe = root.getChild("underframe");
		this.couplerfront = root.getChild("couplerfront");
		this.couplerback = root.getChild("couplerback");
		this.wholebody = root.getChild("wholebody");
		this.lightsFront = this.wholebody.getChild("lights_front");
		this.lightsRear = this.wholebody.getChild("lights_rear");
		this.tailFront = this.wholebody.getChild("tail_front");
		this.tailRear = this.wholebody.getChild("tail_rear");
		this.inside = this.wholebody.getChild("inside");
		this.glow = this.wholebody.getChild("glow");
		this.lightsInside = this.wholebody.getChild("lights_inside");
	}

	@Override
	public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		// the renderer passes partialTicks in the ageInTicks slot
		float partialTicks = ageInTicks;
		TrainCar trainCar = (TrainCar) entity;

		float rotation = Mth.lerp(partialTicks, (float) trainCar.getPrevWheelRotation(), (float) trainCar.getWheelRotation());
		for (ModelPart axle : this.axles) {
			axle.xRot = rotation;
		}

		// Each bogie points along the track under it. The body is already turned the way the
		// locomotive as a whole points, so a bogie only needs the difference.
		this.bogieFront.yRot = trainCar.getBogieTurn(0, partialTicks) * Mth.DEG_TO_RAD;
		this.bogieRear.yRot = trainCar.getBogieTurn(1, partialTicks) * Mth.DEG_TO_RAD;

		// the body leans outward in curves, and sways back upright after them
		TrainCarRenderer.leanBody(this.wholebody, trainCar, partialTicks);

		// each coupler turns toward the coupler it holds
		TrainCarRenderer.poseCoupler(this.couplerfront, trainCar, true, partialTicks);
		TrainCarRenderer.poseCoupler(this.couplerback, trainCar, false, partialTicks);

		this.drivingBackwards = trainCar.isReversed();
		this.powered = trainCar.isPowered();
		this.interiorLit = trainCar.areInteriorLightsOn();
	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		this.bogieFront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.bogieRear.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.underframe.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.couplerfront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.couplerback.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);

		// Draw the body without its lamps (skipDraw only suppresses a part's own cubes), and
		// without what is inside the cabs.
		ModelPart[] lamps = {this.lightsFront, this.lightsRear, this.tailFront, this.tailRear};
		for (ModelPart lamp : lamps) lamp.skipDraw = true;
		InteriorLights.hide(this.inside, this.glow, this.lightsInside);
		this.wholebody.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		for (ModelPart lamp : lamps) lamp.skipDraw = false;

		// the inside of the cabs, lit or not
		InteriorLights.draw(poseStack, vertexConsumer, this.wholebody, this.inside, this.glow, this.lightsInside, this.interiorLit,
				packedLight, packedOverlay, red, green, blue, alpha);

		// the leading end: white lamps on, red ones off. the trailing end: the other way round.
		renderLights(poseStack, vertexConsumer, this.lightsFront, this.powered && !this.drivingBackwards, packedLight, packedOverlay, red, green, blue, alpha);
		renderLights(poseStack, vertexConsumer, this.tailFront, this.powered && this.drivingBackwards, packedLight, packedOverlay, red, green, blue, alpha);
		renderLights(poseStack, vertexConsumer, this.lightsRear, this.powered && this.drivingBackwards, packedLight, packedOverlay, red, green, blue, alpha);
		renderLights(poseStack, vertexConsumer, this.tailRear, this.powered && !this.drivingBackwards, packedLight, packedOverlay, red, green, blue, alpha);
	}

	// Draws one group of lamps on its own, re-applying the body's transform. Lit lamps ignore
	// the light around them and are drawn at full brightness, so they glow in the dark. Lamps
	// that are off are drawn darker than they are painted.
	private void renderLights(PoseStack poseStack, VertexConsumer vertexConsumer, ModelPart lights, boolean lit, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		poseStack.pushPose();
		this.wholebody.translateAndRotate(poseStack);

		if (lit) {
			lights.render(poseStack, vertexConsumer, LightTexture.FULL_BRIGHT, packedOverlay, red, green, blue, alpha);
		} else {
			lights.render(poseStack, vertexConsumer, packedLight, packedOverlay, red * UNLIT_LAMPS, green * UNLIT_LAMPS, blue * UNLIT_LAMPS, alpha);
		}

		poseStack.popPose();
	}
}
