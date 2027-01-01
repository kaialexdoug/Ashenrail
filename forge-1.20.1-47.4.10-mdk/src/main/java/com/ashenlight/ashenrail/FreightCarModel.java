package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

// How the box car and the tank car move. They move the same way, and have the same parts: the
// boxes themselves are in BoxCarParts and TankCarParts, which are written by
// model_tools/FreightCarBuilder.java.
public class FreightCarModel<T extends Entity> extends EntityModel<T> {
	public static final ModelLayerLocation BOX_CAR = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "box_car"), "main");
	public static final ModelLayerLocation TANK_CAR = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "tank_car"), "main");

	private final ModelPart bogieFront;
	private final ModelPart bogieRear;
	private final ModelPart[] axles = new ModelPart[BoxCarParts.AXLE_COUNT];
	private final ModelPart underframe;
	private final ModelPart couplerfront;
	private final ModelPart couplerback;
	private final ModelPart wholebody;

	public FreightCarModel(ModelPart root) {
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
		this.bogieFront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.bogieRear.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.underframe.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.couplerfront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.couplerback.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.wholebody.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
	}
}
