package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the diesel locomotive.
//
// THIS FILE IS WRITTEN BY model_tools/DieselLocoBuilder.java - change the shape there and
// run it again, because anything edited here is overwritten. How the model moves and
// glows is in DieselLocomotiveModel.java, which the tool never touches.
public class DieselLocomotiveParts {
	public static final int AXLE_COUNT = 4;
	public static final int FAN_COUNT = 2;

	// in blocks
	public static final double WHEEL_RADIUS = 0.2667d;

	// how far each bogie's pin is from the middle of the locomotive, in blocks
	public static final double BOGIE_OFFSET = 1.125d;

	// where the axles are: this far from the middle of the locomotive toward its nose, in blocks
	public static final double[] AXLE_OFFSETS = {1.5d, 0.75d, -0.75d, -1.5d};

	// where the driver sits: this far ahead of the middle of the locomotive, and this high
	// above the bottom of the track block, in blocks
	public static final double SEAT_OFFSET = 0.9375d;
	public static final double SEAT_HEIGHT = 0.4d;

	// where the top of the exhaust is, measured the same way
	public static final double EXHAUST_OFFSET = 0.1875d;
	public static final double EXHAUST_HEIGHT = 2.5d;

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition bogie_front = partdefinition.addOrReplaceChild("bogie_front", CubeListBuilder.create()
				.texOffs(142, 64).addBox(-5.0F, -2.7322F, -11.0F, 10.0F, 5.0F, 22.0F, new CubeDeformation(0.0F))
				.texOffs(207, 64).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(417, 100).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(417, 100).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(242, 64).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(424, 100).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(424, 100).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, 18.0F));

		PartDefinition axle1 = bogie_front.addOrReplaceChild("axle1", CubeListBuilder.create()
				.texOffs(431, 100).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle1_wheels1 = axle1.addOrReplaceChild("axle1_wheels1", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle1_wheels2 = axle1.addOrReplaceChild("axle1_wheels2", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle1_wheels3 = axle1.addOrReplaceChild("axle1_wheels3", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle1_wheels4 = axle1.addOrReplaceChild("axle1_wheels4", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle2 = bogie_front.addOrReplaceChild("axle2", CubeListBuilder.create()
				.texOffs(431, 100).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle2_wheels1 = axle2.addOrReplaceChild("axle2_wheels1", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle2_wheels2 = axle2.addOrReplaceChild("axle2_wheels2", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle2_wheels3 = axle2.addOrReplaceChild("axle2_wheels3", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle2_wheels4 = axle2.addOrReplaceChild("axle2_wheels4", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(142, 64).addBox(-5.0F, -2.7322F, -11.0F, 10.0F, 5.0F, 22.0F, new CubeDeformation(0.0F))
				.texOffs(207, 64).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(417, 100).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(417, 100).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(242, 64).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(424, 100).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(424, 100).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, -18.0F));

		PartDefinition axle3 = bogie_rear.addOrReplaceChild("axle3", CubeListBuilder.create()
				.texOffs(431, 100).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle3_wheels1 = axle3.addOrReplaceChild("axle3_wheels1", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle3_wheels2 = axle3.addOrReplaceChild("axle3_wheels2", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle3_wheels3 = axle3.addOrReplaceChild("axle3_wheels3", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle3_wheels4 = axle3.addOrReplaceChild("axle3_wheels4", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle4 = bogie_rear.addOrReplaceChild("axle4", CubeListBuilder.create()
				.texOffs(431, 100).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle4_wheels1 = axle4.addOrReplaceChild("axle4_wheels1", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 100).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle4_wheels2 = axle4.addOrReplaceChild("axle4_wheels2", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 100).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle4_wheels3 = axle4.addOrReplaceChild("axle4_wheels3", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(149, 100).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle4_wheels4 = axle4.addOrReplaceChild("axle4_wheels4", CubeListBuilder.create()
				.texOffs(55, 100).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(66, 100).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(460, 64).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(156, 100).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition underframe = partdefinition.addOrReplaceChild("underframe", CubeListBuilder.create()
				.texOffs(277, 64).addBox(-8.0F, -11.0F, -6.0F, 16.0F, 6.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(382, 100).addBox(-3.0F, -10.0F, -32.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(382, 100).addBox(-3.0F, -10.0F, 30.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-12.0F, -14.0F, -30.0F, 24.0F, 3.0F, 60.0F, new CubeDeformation(0.0F))
				.texOffs(169, 0).addBox(-8.0F, -36.0F, -29.0F, 16.0F, 22.0F, 40.0F, new CubeDeformation(0.0F))
				.texOffs(0, 64).addBox(-11.0F, -36.0F, 11.0F, 22.0F, 22.0F, 13.0F, new CubeDeformation(0.0F))
				.texOffs(77, 100).addBox(-0.5F, -35.0F, 23.0F, 1.0F, 10.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(0, 100).addBox(-11.0F, -23.0F, 24.0F, 22.0F, 9.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(282, 0).addBox(-7.0F, -37.0F, -28.0F, 14.0F, 1.0F, 39.0F, new CubeDeformation(0.0F))
				.texOffs(389, 0).addBox(-5.0F, -38.0F, -27.0F, 10.0F, 1.0F, 39.0F, new CubeDeformation(0.0F))
				.texOffs(334, 64).addBox(-10.0F, -37.0F, 11.0F, 20.0F, 1.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(82, 100).addBox(-8.0F, -38.0F, 12.0F, 16.0F, 1.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(266, 100).addBox(-2.0F, -40.0F, 1.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(163, 100).addBox(-4.0F, -39.0F, -25.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(163, 100).addBox(-4.0F, -39.0F, -15.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(308, 100).addBox(-12.0F, -14.0F, -31.0F, 24.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(105, 115).addBox(-7.5F, -12.5F, -32.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 100).addBox(-8.5F, -13.5F, -33.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(105, 115).addBox(6.5F, -12.5F, -32.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 100).addBox(5.5F, -13.5F, -33.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(308, 100).addBox(-12.0F, -14.0F, 30.0F, 24.0F, 5.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(105, 115).addBox(-7.5F, -12.5F, 31.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 100).addBox(-8.5F, -13.5F, 32.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(105, 115).addBox(6.5F, -12.5F, 31.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 100).addBox(5.5F, -13.5F, 32.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(359, 100).addBox(-4.0F, -39.0F, 23.0F, 8.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition fan1 = wholebody.addOrReplaceChild("fan1", CubeListBuilder.create()
				.texOffs(283, 100).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 0.0F, 6.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -38.5F, -21.0F));

		PartDefinition fan2 = wholebody.addOrReplaceChild("fan2", CubeListBuilder.create()
				.texOffs(283, 100).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 0.0F, 6.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -38.5F, -11.0F));

		PartDefinition inside = wholebody.addOrReplaceChild("inside", CubeListBuilder.create()
				.texOffs(221, 100).addBox(-9.0F, -23.0F, 20.0F, 18.0F, 3.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(0, 115).addBox(-4.0F, -25.0F, 22.0F, 8.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(19, 115).addBox(5.0F, -25.0F, 21.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(24, 115).addBox(-6.0F, -25.0F, 21.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(468, 100).addBox(-1.0F, -16.0F, 14.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(196, 100).addBox(-3.0F, -18.0F, 12.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition glow = wholebody.addOrReplaceChild("glow", CubeListBuilder.create()
				.texOffs(71, 64).addBox(-11.0F, -36.0F, 11.0F, 22.0F, 22.0F, 13.0F, new CubeDeformation(-0.25F))
				.texOffs(403, 64).addBox(-11.0F, -23.0F, 23.0F, 22.0F, 9.0F, 6.0F, new CubeDeformation(-0.3F))
				.texOffs(77, 100).addBox(-0.5F, -35.0F, 22.88F, 1.0F, 10.0F, 1.0F, new CubeDeformation(0.03F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition lights_inside = wholebody.addOrReplaceChild("lights_inside", CubeListBuilder.create()
				.texOffs(29, 115).addBox(-2.0F, -36.0F, 19.0F, 4.0F, 1.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition lights_front = wholebody.addOrReplaceChild("lights_front", CubeListBuilder.create()
				.texOffs(84, 115).addBox(-3.0F, -38.5F, 25.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(91, 115).addBox(-8.0F, -19.0F, 29.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(84, 115).addBox(1.0F, -38.5F, 25.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(91, 115).addBox(6.0F, -19.0F, 29.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition lights_rear = wholebody.addOrReplaceChild("lights_rear", CubeListBuilder.create()
				.texOffs(98, 115).addBox(-1.0F, -28.0F, -30.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(98, 115).addBox(-1.0F, -31.0F, -30.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(42, 115).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(486, 100).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(51, 115).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(399, 100).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(56, 115).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -32.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(63, 115).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(499, 100).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(72, 115).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(408, 100).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(77, 115).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 32.0F));

		return LayerDefinition.create(meshdefinition, 512, 256);
	}
}
