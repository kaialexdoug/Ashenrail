package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.DieselLocomotive;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

// How the diesel locomotive moves and glows. The boxes themselves are in
// DieselLocomotiveParts, which is written by model_tools/DieselLocoBuilder.java.
public class DieselLocomotiveModel<T extends Entity> extends EntityModel<T> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "diesel_locomotive"), "main");

	// how dark a lamp that is off is drawn (1 = as bright as the rest of the locomotive)
	private static final float UNLIT_LAMPS = 0.4f;
	// the second fan is this far round from the first (radians), so the two never look like one
	private static final float FAN_APART = 0.7f;

	private final ModelPart bogieFront;
	private final ModelPart bogieRear;
	private final ModelPart[] axles = new ModelPart[DieselLocomotiveParts.AXLE_COUNT];
	private final ModelPart underframe;
	private final ModelPart couplerfront;
	private final ModelPart couplerback;
	private final ModelPart wholebody;
	// the blades of the fans on the roof
	private final ModelPart[] fans = new ModelPart[DieselLocomotiveParts.FAN_COUNT];
	// the two headlights of each end: over the windscreen, and on the end wall of the hood
	private final ModelPart lightsFront;
	private final ModelPart lightsRear;
	// what is inside the cab, which is drawn lit while its light is on (see InteriorLights)
	private final ModelPart inside;
	private final ModelPart glow;
	private final ModelPart lightsInside;

	// The headlights of the end facing the way the locomotive is set to drive are lit, and the
	// other end's are dark - while the locomotive is switched on. Switched off, all are dark.
	// (It has no red lamps. The item is drawn with the lamps of one that is switched on.)
	private boolean drivingBackwards = false;
	private boolean powered = true;
	// (the item is drawn with the light in its cab off)
	private boolean interiorLit = false;

	public DieselLocomotiveModel(ModelPart root) {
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
		for (int i = 0; i < this.fans.length; i++) {
			this.fans[i] = this.wholebody.getChild("fan" + (i + 1));
		}
		this.lightsFront = this.wholebody.getChild("lights_front");
		this.lightsRear = this.wholebody.getChild("lights_rear");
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

		// the fans turn while the engine runs (the locomotive keeps count of how far)
		float turned = (trainCar instanceof DieselLocomotive diesel) ? diesel.getFanTurn(partialTicks) : 0.0f;
		for (int i = 0; i < this.fans.length; i++) {
			this.fans[i].yRot = turned + i * FAN_APART;
		}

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
		// without what is inside the cab.
		ModelPart[] lamps = {this.lightsFront, this.lightsRear};
		for (ModelPart lamp : lamps) lamp.skipDraw = true;
		InteriorLights.hide(this.inside, this.glow, this.lightsInside);
		this.wholebody.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		for (ModelPart lamp : lamps) lamp.skipDraw = false;

		// the inside of the cab, lit or not
		InteriorLights.draw(poseStack, vertexConsumer, this.wholebody, this.inside, this.glow, this.lightsInside, this.interiorLit,
				packedLight, packedOverlay, red, green, blue, alpha);

		// the leading end's headlights are on, the trailing end's off
		renderLights(poseStack, vertexConsumer, this.lightsFront, this.powered && !this.drivingBackwards, packedLight, packedOverlay, red, green, blue, alpha);
		renderLights(poseStack, vertexConsumer, this.lightsRear, this.powered && this.drivingBackwards, packedLight, packedOverlay, red, green, blue, alpha);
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
