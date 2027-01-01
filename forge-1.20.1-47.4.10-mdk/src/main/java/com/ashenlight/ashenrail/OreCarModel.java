package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

// How the ore car moves, and the tender, which has the same bogies (see TenderModel). The boxes
// themselves are in OreCarParts, which is written by model_tools/RollingStockBuilder.java from the
// model drawn in Blockbench.
public class OreCarModel<T extends Entity> extends EntityModel<T> {
	// This layer location should be baked with EntityRendererProvider.Context in the entity renderer and passed into this model's constructor
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("modid", "orecar"), "main");

	public static final double WHEEL_RADIUS = OreCarParts.WHEEL_RADIUS;

	private final ModelPart bogieFront;
	private final ModelPart bogieRear;
	private final ModelPart[] axles = new ModelPart[OreCarParts.AXLE_COUNT];
	protected final ModelPart wholebody;
	private final ModelPart underside;
	private final ModelPart couplerfront;
	private final ModelPart couplerback;

	public OreCarModel(ModelPart root) {
		this.bogieFront = root.getChild("bogie_front");
		this.bogieRear = root.getChild("bogie_rear");
		// the first half of the axles are under the front bogie, the rest under the rear one.
		// they are called wheelandaxle, wheelandaxle2, wheelandaxle3 and so on.
		for (int i = 0; i < this.axles.length; i++) {
			ModelPart bogie = (i < this.axles.length / 2) ? this.bogieFront : this.bogieRear;
			this.axles[i] = bogie.getChild("wheelandaxle" + (i == 0 ? "" : String.valueOf(i + 1)));
		}
		this.wholebody = root.getChild("wholebody");
		this.underside = root.getChild("underside");
		this.couplerfront = root.getChild("couplerfront");
		this.couplerback = root.getChild("couplerback");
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

		for (ModelPart axle : this.axles) {
			axle.xRot = (float) rotation;
		}

		// Each bogie points along the track under it. The body is already turned the way the
		// car as a whole points, so a bogie only needs the difference.
		this.bogieFront.yRot = trainCar.getBogieTurn(0, partialTicks) * Mth.DEG_TO_RAD;
		this.bogieRear.yRot = trainCar.getBogieTurn(1, partialTicks) * Mth.DEG_TO_RAD;

		// the body leans outward in curves, and sways back upright after them
		TrainCarRenderer.leanBody(this.wholebody, trainCar, partialTicks);

		// each coupler turns toward the coupler it holds
		TrainCarRenderer.poseCoupler(this.couplerfront, trainCar, true, partialTicks);
		TrainCarRenderer.poseCoupler(this.couplerback, trainCar, false, partialTicks);
	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		bogieFront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		bogieRear.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		wholebody.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		underside.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		couplerfront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		couplerback.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}
