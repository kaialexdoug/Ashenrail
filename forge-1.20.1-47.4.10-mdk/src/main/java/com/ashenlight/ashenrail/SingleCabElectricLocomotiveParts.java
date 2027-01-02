package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the electric locomotive with one cab.
//
// THIS FILE IS WRITTEN BY model_tools/ElectricLocoBuilder.java - change the shape there and
// run it again, because anything edited here is overwritten. How the model moves and
// glows is in ElectricLocomotiveModel.java, which the tool never touches.
public class SingleCabElectricLocomotiveParts {
	public static final int AXLE_COUNT = 4;

	// in blocks
	public static final double WHEEL_RADIUS = 0.2667d;

	// how far each bogie's pin is from the middle of the locomotive, in blocks
	public static final double BOGIE_OFFSET = 1.125d;

	// where the axles are: this far from the middle of the locomotive toward its nose, in blocks
	public static final double[] AXLE_OFFSETS = {1.5d, 0.75d, -0.75d, -1.5d};

	// where the driver of each cab sits: this far from the middle of the locomotive, and this
	// high above the bottom of the track block, in blocks
	public static final double SEAT_OFFSET = 1.0d;
	public static final double SEAT_HEIGHT = 0.4d;

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition bogie_front = partdefinition.addOrReplaceChild("bogie_front", CubeListBuilder.create()
				.texOffs(424, 81).addBox(-5.0F, -2.7322F, -11.0F, 10.0F, 5.0F, 22.0F, new CubeDeformation(0.0F))
				.texOffs(0, 139).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(121, 162).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(121, 162).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(35, 139).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(128, 162).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(128, 162).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, 18.0F));

		PartDefinition axle1 = bogie_front.addOrReplaceChild("axle1", CubeListBuilder.create()
				.texOffs(135, 162).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle1_wheels1 = axle1.addOrReplaceChild("axle1_wheels1", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle1_wheels2 = axle1.addOrReplaceChild("axle1_wheels2", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle1_wheels3 = axle1.addOrReplaceChild("axle1_wheels3", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle1_wheels4 = axle1.addOrReplaceChild("axle1_wheels4", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle2 = bogie_front.addOrReplaceChild("axle2", CubeListBuilder.create()
				.texOffs(135, 162).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle2_wheels1 = axle2.addOrReplaceChild("axle2_wheels1", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle2_wheels2 = axle2.addOrReplaceChild("axle2_wheels2", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle2_wheels3 = axle2.addOrReplaceChild("axle2_wheels3", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle2_wheels4 = axle2.addOrReplaceChild("axle2_wheels4", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(424, 81).addBox(-5.0F, -2.7322F, -11.0F, 10.0F, 5.0F, 22.0F, new CubeDeformation(0.0F))
				.texOffs(0, 139).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(121, 162).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(121, 162).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(35, 139).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(128, 162).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(128, 162).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, -18.0F));

		PartDefinition axle3 = bogie_rear.addOrReplaceChild("axle3", CubeListBuilder.create()
				.texOffs(135, 162).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle3_wheels1 = axle3.addOrReplaceChild("axle3_wheels1", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle3_wheels2 = axle3.addOrReplaceChild("axle3_wheels2", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle3_wheels3 = axle3.addOrReplaceChild("axle3_wheels3", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle3_wheels4 = axle3.addOrReplaceChild("axle3_wheels4", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle4 = bogie_rear.addOrReplaceChild("axle4", CubeListBuilder.create()
				.texOffs(135, 162).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle4_wheels1 = axle4.addOrReplaceChild("axle4_wheels1", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(387, 139).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle4_wheels2 = axle4.addOrReplaceChild("axle4_wheels2", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(394, 139).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle4_wheels3 = axle4.addOrReplaceChild("axle4_wheels3", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(401, 139).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle4_wheels4 = axle4.addOrReplaceChild("axle4_wheels4", CubeListBuilder.create()
				.texOffs(365, 139).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(376, 139).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(187, 139).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(408, 139).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition underframe = partdefinition.addOrReplaceChild("underframe", CubeListBuilder.create()
				.texOffs(128, 139).addBox(-7.0F, -11.0F, -5.0F, 14.0F, 6.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(43, 162).addBox(-3.0F, -10.0F, -32.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(43, 162).addBox(-3.0F, -10.0F, 30.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(161, 0).addBox(-11.0F, -14.0F, -30.0F, 22.0F, 3.0F, 60.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-11.0F, -36.0F, -29.0F, 22.0F, 22.0F, 58.0F, new CubeDeformation(0.0F))
				.texOffs(0, 81).addBox(-10.0F, -38.0F, -30.0F, 20.0F, 2.0F, 55.0F, new CubeDeformation(0.0F))
				.texOffs(244, 81).addBox(-5.0F, -40.0F, -24.0F, 10.0F, 2.0F, 40.0F, new CubeDeformation(0.0F))
				.texOffs(151, 81).addBox(-11.0F, -36.0F, -12.0F, 22.0F, 22.0F, 24.0F, new CubeDeformation(0.0F))
				.texOffs(326, 0).addBox(-11.5F, -24.0F, -28.5F, 1.0F, 3.0F, 57.0F, new CubeDeformation(0.0F))
				.texOffs(326, 0).addBox(10.5F, -24.0F, -28.5F, 1.0F, 3.0F, 57.0F, new CubeDeformation(0.0F))
				.texOffs(0, 162).addBox(-10.0F, -14.0F, -31.0F, 20.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(423, 162).addBox(-7.5F, -12.5F, -32.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(172, 162).addBox(-8.5F, -13.5F, -33.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(423, 162).addBox(6.5F, -12.5F, -32.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(172, 162).addBox(5.5F, -13.5F, -33.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(70, 139).addBox(-4.5F, -34.0F, -29.5F, 9.0F, 20.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(194, 162).addBox(-11.5F, -24.0F, -29.5F, 7.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(177, 139).addBox(-6.0F, -32.0F, -31.0F, 1.0F, 15.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(428, 162).addBox(-6.0F, -19.0F, -30.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(428, 162).addBox(-6.0F, -31.0F, -30.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(415, 139).addBox(-6.0F, -40.0F, -31.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(211, 162).addBox(4.5F, -24.0F, -29.5F, 7.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(182, 139).addBox(5.0F, -32.0F, -31.0F, 1.0F, 15.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(428, 162).addBox(5.0F, -19.0F, -30.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(428, 162).addBox(5.0F, -31.0F, -30.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(432, 139).addBox(2.0F, -40.0F, -31.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(228, 162).addBox(-11.5F, -24.0F, 28.5F, 23.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(0, 162).addBox(-10.0F, -14.0F, 30.0F, 20.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(423, 162).addBox(-7.5F, -12.5F, 31.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(172, 162).addBox(-8.5F, -13.5F, 32.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(423, 162).addBox(6.5F, -12.5F, 31.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(172, 162).addBox(5.5F, -13.5F, 32.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(474, 139).addBox(-2.0F, -40.0F, 22.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition inside = wholebody.addOrReplaceChild("inside", CubeListBuilder.create()
				.texOffs(78, 162).addBox(-9.0F, -23.0F, 26.0F, 18.0F, 2.0F, 3.0F, new CubeDeformation(-0.02F))
				.texOffs(290, 162).addBox(-1.0F, -16.0F, 15.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(449, 139).addBox(-3.0F, -18.0F, 13.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(91, 139).addBox(-10.95F, -24.0F, 11.95F, 1.0F, 3.0F, 17.0F, new CubeDeformation(0.02F))
				.texOffs(91, 139).addBox(9.95F, -24.0F, 11.95F, 1.0F, 3.0F, 17.0F, new CubeDeformation(0.02F))
				.texOffs(299, 162).addBox(-10.0F, -24.0F, 28.0F, 20.0F, 3.0F, 1.0F, new CubeDeformation(0.03F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition glow = wholebody.addOrReplaceChild("glow", CubeListBuilder.create()
				.texOffs(345, 81).addBox(-11.0F, -36.0F, 12.0F, 22.0F, 22.0F, 17.0F, new CubeDeformation(-0.25F))
				.texOffs(296, 139).addBox(-11.0F, -35.5F, 12.0F, 22.0F, 0.0F, 12.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition glowscreen_front = glow.addOrReplaceChild("glowscreen_front", CubeListBuilder.create()
				.texOffs(251, 139).addBox(-11.0F, -13.0F, -0.3F, 22.0F, 13.0F, 0.0F, new CubeDeformation(0.0F))
				.texOffs(243, 139).addBox(-10.9F, -13.0F, -1.0F, 0.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(243, 139).addBox(10.9F, -13.0F, -1.0F, 0.0F, 13.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(246, 139).addBox(-0.5F, -13.0F, -1.12F, 1.0F, 12.0F, 1.0F, new CubeDeformation(0.02F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 29.0F, 0.3948F, 0.0F, 0.0F));

		PartDefinition lights_inside = wholebody.addOrReplaceChild("lights_inside", CubeListBuilder.create()
				.texOffs(398, 162).addBox(-2.0F, -36.0F, 20.0F, 4.0F, 1.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition lights_rear = wholebody.addOrReplaceChild("lights_rear", CubeListBuilder.create()
				.texOffs(363, 162).addBox(-5.0F, -39.0F, -31.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(363, 162).addBox(3.0F, -39.0F, -31.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition tail_rear = wholebody.addOrReplaceChild("tail_rear", CubeListBuilder.create()
				.texOffs(370, 162).addBox(-9.0F, -18.0F, -30.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(370, 162).addBox(7.0F, -18.0F, -30.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition windscreen_front = wholebody.addOrReplaceChild("windscreen_front", CubeListBuilder.create()
				.texOffs(196, 139).addBox(-11.0F, -13.0F, -1.0F, 22.0F, 13.0F, 1.0F, new CubeDeformation(0.05F))
				.texOffs(246, 139).addBox(-0.5F, -13.0F, -1.0F, 1.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 29.0F, 0.3948F, 0.0F, 0.0F));

		PartDefinition lights_front = wholebody.addOrReplaceChild("lights_front", CubeListBuilder.create()
				.texOffs(363, 162).addBox(-1.0F, -39.0F, 25.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(411, 162).addBox(-8.0F, -18.0F, 29.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(411, 162).addBox(6.0F, -18.0F, 29.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition tail_front = wholebody.addOrReplaceChild("tail_front", CubeListBuilder.create()
				.texOffs(418, 162).addBox(-9.0F, -18.0F, 29.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(418, 162).addBox(8.0F, -18.0F, 29.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(342, 162).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(181, 162).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(351, 162).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(60, 162).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(356, 162).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -32.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(377, 162).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(277, 162).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(386, 162).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(69, 162).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(391, 162).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 32.0F));

		return LayerDefinition.create(meshdefinition, 512, 256);
	}
}
