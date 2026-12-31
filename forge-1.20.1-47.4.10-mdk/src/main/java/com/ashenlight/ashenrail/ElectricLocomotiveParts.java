package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the electric locomotive.
//
// THIS FILE IS WRITTEN BY model_tools/ElectricLocoBuilder.java - change the shape there and
// run it again, because anything edited here is overwritten. How the model moves and
// glows is in ElectricLocomotiveModel.java, which the tool never touches.
public class ElectricLocomotiveParts {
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
				.texOffs(319, 81).addBox(-5.0F, -2.7322F, -11.0F, 10.0F, 5.0F, 22.0F, new CubeDeformation(0.0F))
				.texOffs(384, 81).addBox(-9.0F, -1.0F, -8.0F, 1.0F, 2.0F, 16.0F, new CubeDeformation(-0.02F))
				.texOffs(384, 81).addBox(8.0F, -1.0F, -8.0F, 1.0F, 2.0F, 16.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 16.7322F, 18.0F));

		PartDefinition axle1 = bogie_front.addOrReplaceChild("axle1", CubeListBuilder.create()
				.texOffs(320, 134).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle1_wheels1 = axle1.addOrReplaceChild("axle1_wheels1", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle1_wheels2 = axle1.addOrReplaceChild("axle1_wheels2", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle1_wheels3 = axle1.addOrReplaceChild("axle1_wheels3", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle1_wheels4 = axle1.addOrReplaceChild("axle1_wheels4", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle2 = bogie_front.addOrReplaceChild("axle2", CubeListBuilder.create()
				.texOffs(320, 134).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle2_wheels1 = axle2.addOrReplaceChild("axle2_wheels1", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle2_wheels2 = axle2.addOrReplaceChild("axle2_wheels2", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle2_wheels3 = axle2.addOrReplaceChild("axle2_wheels3", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle2_wheels4 = axle2.addOrReplaceChild("axle2_wheels4", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(319, 81).addBox(-5.0F, -2.7322F, -11.0F, 10.0F, 5.0F, 22.0F, new CubeDeformation(0.0F))
				.texOffs(384, 81).addBox(-9.0F, -1.0F, -8.0F, 1.0F, 2.0F, 16.0F, new CubeDeformation(-0.02F))
				.texOffs(384, 81).addBox(8.0F, -1.0F, -8.0F, 1.0F, 2.0F, 16.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 16.7322F, -18.0F));

		PartDefinition axle3 = bogie_rear.addOrReplaceChild("axle3", CubeListBuilder.create()
				.texOffs(320, 134).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle3_wheels1 = axle3.addOrReplaceChild("axle3_wheels1", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle3_wheels2 = axle3.addOrReplaceChild("axle3_wheels2", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle3_wheels3 = axle3.addOrReplaceChild("axle3_wheels3", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle3_wheels4 = axle3.addOrReplaceChild("axle3_wheels4", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle4 = bogie_rear.addOrReplaceChild("axle4", CubeListBuilder.create()
				.texOffs(320, 134).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle4_wheels1 = axle4.addOrReplaceChild("axle4_wheels1", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(121, 134).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle4_wheels2 = axle4.addOrReplaceChild("axle4_wheels2", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(128, 134).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle4_wheels3 = axle4.addOrReplaceChild("axle4_wheels3", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(135, 134).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle4_wheels4 = axle4.addOrReplaceChild("axle4_wheels4", CubeListBuilder.create()
				.texOffs(99, 134).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 134).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(468, 81).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(142, 134).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition underframe = partdefinition.addOrReplaceChild("underframe", CubeListBuilder.create()
				.texOffs(419, 81).addBox(-7.0F, -11.0F, -5.0F, 14.0F, 6.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(251, 134).addBox(-3.0F, -10.0F, -32.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(251, 134).addBox(-3.0F, -10.0F, 30.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(161, 0).addBox(-11.0F, -14.0F, -30.0F, 22.0F, 3.0F, 60.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-11.0F, -36.0F, -29.0F, 22.0F, 22.0F, 58.0F, new CubeDeformation(0.0F))
				.texOffs(0, 81).addBox(-10.0F, -38.0F, -25.0F, 20.0F, 2.0F, 50.0F, new CubeDeformation(0.0F))
				.texOffs(234, 81).addBox(-5.0F, -40.0F, -16.0F, 10.0F, 2.0F, 32.0F, new CubeDeformation(0.0F))
				.texOffs(141, 81).addBox(-11.0F, -36.0F, -12.0F, 22.0F, 22.0F, 24.0F, new CubeDeformation(0.0F))
				.texOffs(326, 0).addBox(-11.5F, -24.0F, -28.5F, 1.0F, 3.0F, 57.0F, new CubeDeformation(0.0F))
				.texOffs(326, 0).addBox(10.5F, -24.0F, -28.5F, 1.0F, 3.0F, 57.0F, new CubeDeformation(0.0F))
				.texOffs(357, 134).addBox(-11.5F, -24.0F, -29.5F, 23.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(208, 134).addBox(-10.0F, -14.0F, -31.0F, 20.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 134).addBox(-7.5F, -12.5F, -32.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(406, 134).addBox(-8.5F, -13.5F, -33.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 134).addBox(6.5F, -12.5F, -32.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(406, 134).addBox(5.5F, -13.5F, -33.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(277, 134).addBox(-9.0F, -23.0F, -29.0F, 18.0F, 2.0F, 3.0F, new CubeDeformation(-0.02F))
				.texOffs(428, 134).addBox(-1.0F, -16.0F, -17.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(149, 134).addBox(-3.0F, -18.0F, -19.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(174, 134).addBox(-2.0F, -40.0F, -26.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(357, 134).addBox(-11.5F, -24.0F, 28.5F, 23.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(208, 134).addBox(-10.0F, -14.0F, 30.0F, 20.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 134).addBox(-7.5F, -12.5F, 31.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(406, 134).addBox(-8.5F, -13.5F, 32.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(477, 134).addBox(6.5F, -12.5F, 31.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(406, 134).addBox(5.5F, -13.5F, 32.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(277, 134).addBox(-9.0F, -23.0F, 26.0F, 18.0F, 2.0F, 3.0F, new CubeDeformation(-0.02F))
				.texOffs(428, 134).addBox(-1.0F, -16.0F, 15.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(149, 134).addBox(-3.0F, -18.0F, 13.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(191, 134).addBox(-2.0F, -40.0F, 22.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition windscreen_rear = wholebody.addOrReplaceChild("windscreen_rear", CubeListBuilder.create()
				.texOffs(0, 134).addBox(-11.0F, -13.0F, 0.0F, 22.0F, 13.0F, 1.0F, new CubeDeformation(0.05F))
				.texOffs(94, 134).addBox(-0.5F, -13.0F, 0.0F, 1.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, -29.0F, -0.3948F, 0.0F, 0.0F));

		PartDefinition lights_rear = wholebody.addOrReplaceChild("lights_rear", CubeListBuilder.create()
				.texOffs(458, 134).addBox(-1.0F, -39.0F, -26.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(465, 134).addBox(-8.0F, -18.0F, -30.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(465, 134).addBox(6.0F, -18.0F, -30.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition tail_rear = wholebody.addOrReplaceChild("tail_rear", CubeListBuilder.create()
				.texOffs(472, 134).addBox(-9.0F, -18.0F, -30.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(472, 134).addBox(8.0F, -18.0F, -30.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition windscreen_front = wholebody.addOrReplaceChild("windscreen_front", CubeListBuilder.create()
				.texOffs(47, 134).addBox(-11.0F, -13.0F, -1.0F, 22.0F, 13.0F, 1.0F, new CubeDeformation(0.05F))
				.texOffs(94, 134).addBox(-0.5F, -13.0F, -1.0F, 1.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 29.0F, 0.3948F, 0.0F, 0.0F));

		PartDefinition lights_front = wholebody.addOrReplaceChild("lights_front", CubeListBuilder.create()
				.texOffs(458, 134).addBox(-1.0F, -39.0F, 25.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(465, 134).addBox(-8.0F, -18.0F, 29.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(465, 134).addBox(6.0F, -18.0F, 29.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition tail_front = wholebody.addOrReplaceChild("tail_front", CubeListBuilder.create()
				.texOffs(472, 134).addBox(-9.0F, -18.0F, 29.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(472, 134).addBox(8.0F, -18.0F, 29.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(437, 134).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(415, 134).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(446, 134).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(268, 134).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(451, 134).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -32.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(437, 134).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(415, 134).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(446, 134).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(268, 134).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(451, 134).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 32.0F));

		return LayerDefinition.create(meshdefinition, 512, 256);
	}
}
