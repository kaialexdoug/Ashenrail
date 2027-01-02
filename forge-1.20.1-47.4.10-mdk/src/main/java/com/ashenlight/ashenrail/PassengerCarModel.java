package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

// How the passenger cars move, and how they are lit inside: the iron one and the wooden ones, which have the
// same moving parts. The boxes themselves are in IronPassengerCarParts and WoodenPassengerCarParts, which are
// written by model_tools/PassengerCarBuilder.java.
public class PassengerCarModel<T extends Entity> extends EntityModel<T> {
	public static final ModelLayerLocation IRON = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "iron_passenger_car"), "main");
	public static final ModelLayerLocation WOODEN = new ModelLayerLocation(new ResourceLocation(AshenRail.MODID, "wooden_passenger_car"), "main");

	private final ModelPart bogieFront;
	private final ModelPart bogieRear;
	private final ModelPart[] axles = new ModelPart[IronPassengerCarParts.AXLE_COUNT];
	private final ModelPart underframe;
	private final ModelPart couplerfront;
	private final ModelPart couplerback;
	private final ModelPart wholebody;
	// what is inside the car, which is drawn lit while its lights are on (see InteriorLights)
	private final ModelPart inside;
	private final ModelPart glow;
	private final ModelPart lightsInside;

	// (the item is drawn with its lights off)
	private boolean interiorLit = false;

	public PassengerCarModel(ModelPart root) {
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
		// car as a whole points, so a bogie only needs the difference.
		this.bogieFront.yRot = trainCar.getBogieTurn(0, partialTicks) * Mth.DEG_TO_RAD;
		this.bogieRear.yRot = trainCar.getBogieTurn(1, partialTicks) * Mth.DEG_TO_RAD;

		// the body leans outward in curves, and sways back upright after them
		TrainCarRenderer.leanBody(this.wholebody, trainCar, partialTicks);

		// each coupler turns toward the coupler it holds
		TrainCarRenderer.poseCoupler(this.couplerfront, trainCar, true, partialTicks);
		TrainCarRenderer.poseCoupler(this.couplerback, trainCar, false, partialTicks);

		this.interiorLit = trainCar.areInteriorLightsOn();
	}

	@Override
	public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		this.bogieFront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.bogieRear.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.underframe.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.couplerfront.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		this.couplerback.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);

		// the body without what is inside it, and then that, lit or not
		InteriorLights.hide(this.inside, this.glow, this.lightsInside);
		this.wholebody.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
		InteriorLights.draw(poseStack, vertexConsumer, this.wholebody, this.inside, this.glow, this.lightsInside, this.interiorLit,
				packedLight, packedOverlay, red, green, blue, alpha);
	}
}
