package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the tank car.
//
// THIS FILE IS WRITTEN BY model_tools/FreightCarBuilder.java - change the shape there and
// run it again, because anything edited here is overwritten. How the model moves is in
// FreightCarModel.java, which the tool never touches.
public class TankCarParts {
	public static final int AXLE_COUNT = 4;

	// in blocks
	public static final double WHEEL_RADIUS = 0.2667d;

	// how far each bogie's pin is from the middle of the car, in blocks
	public static final double BOGIE_OFFSET = 1.25d;

	// where the axles are: this far from the middle of the car toward its front, in blocks
	public static final double[] AXLE_OFFSETS = {1.625d, 0.875d, -0.875d, -1.625d};

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition bogie_front = partdefinition.addOrReplaceChild("bogie_front", CubeListBuilder.create()
				.texOffs(0, 77).addBox(-5.0F, -2.7322F, -9.0F, 10.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
				.texOffs(148, 77).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(95, 113).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(95, 113).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(183, 77).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(102, 113).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(102, 113).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, 20.0F));

		PartDefinition axle1 = bogie_front.addOrReplaceChild("axle1", CubeListBuilder.create()
				.texOffs(109, 113).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle1_wheels1 = axle1.addOrReplaceChild("axle1_wheels1", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle1_wheels2 = axle1.addOrReplaceChild("axle1_wheels2", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle1_wheels3 = axle1.addOrReplaceChild("axle1_wheels3", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle1_wheels4 = axle1.addOrReplaceChild("axle1_wheels4", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle2 = bogie_front.addOrReplaceChild("axle2", CubeListBuilder.create()
				.texOffs(109, 113).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle2_wheels1 = axle2.addOrReplaceChild("axle2_wheels1", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle2_wheels2 = axle2.addOrReplaceChild("axle2_wheels2", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle2_wheels3 = axle2.addOrReplaceChild("axle2_wheels3", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle2_wheels4 = axle2.addOrReplaceChild("axle2_wheels4", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(0, 77).addBox(-5.0F, -2.7322F, -9.0F, 10.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
				.texOffs(148, 77).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(95, 113).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(95, 113).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(183, 77).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(102, 113).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(102, 113).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, -20.0F));

		PartDefinition axle3 = bogie_rear.addOrReplaceChild("axle3", CubeListBuilder.create()
				.texOffs(109, 113).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle3_wheels1 = axle3.addOrReplaceChild("axle3_wheels1", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle3_wheels2 = axle3.addOrReplaceChild("axle3_wheels2", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle3_wheels3 = axle3.addOrReplaceChild("axle3_wheels3", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle3_wheels4 = axle3.addOrReplaceChild("axle3_wheels4", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle4 = bogie_rear.addOrReplaceChild("axle4", CubeListBuilder.create()
				.texOffs(109, 113).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle4_wheels1 = axle4.addOrReplaceChild("axle4_wheels1", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(44, 101).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle4_wheels2 = axle4.addOrReplaceChild("axle4_wheels2", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(51, 101).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle4_wheels3 = axle4.addOrReplaceChild("axle4_wheels3", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(58, 101).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle4_wheels4 = axle4.addOrReplaceChild("axle4_wheels4", CubeListBuilder.create()
				.texOffs(500, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(0, 101).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(354, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(65, 101).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition underframe = partdefinition.addOrReplaceChild("underframe", CubeListBuilder.create()
				.texOffs(0, 113).addBox(-3.0F, -10.0F, -32.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(0, 113).addBox(-3.0F, -10.0F, 30.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(57, 77).addBox(-12.0F, -13.0F, -31.0F, 24.0F, 2.0F, 21.0F, new CubeDeformation(0.0F))
				.texOffs(72, 101).addBox(-11.0F, -15.0F, -17.0F, 22.0F, 2.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(237, 101).addBox(-11.0F, -17.0F, -16.0F, 22.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(462, 101).addBox(-11.0F, -19.0F, -15.0F, 22.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(368, 101).addBox(-10.0F, -16.0F, -26.0F, 20.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(146, 113).addBox(-12.0F, -13.0F, -32.0F, 24.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(190, 101).addBox(-12.0F, -11.0F, -30.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(201, 101).addBox(11.0F, -11.0F, -30.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(57, 77).addBox(-12.0F, -13.0F, 10.0F, 24.0F, 2.0F, 21.0F, new CubeDeformation(0.0F))
				.texOffs(131, 101).addBox(-11.0F, -15.0F, 10.0F, 22.0F, 2.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(292, 101).addBox(-11.0F, -17.0F, 11.0F, 22.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(26, 113).addBox(-11.0F, -19.0F, 12.0F, 22.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(415, 101).addBox(-10.0F, -16.0F, 23.0F, 20.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(210, 113).addBox(-12.0F, -13.0F, 31.0F, 24.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(190, 101).addBox(-12.0F, -11.0F, 26.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(201, 101).addBox(11.0F, -11.0F, 26.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(467, 77).addBox(-3.0F, -38.0F, -5.0F, 6.0F, 3.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(11, 101).addBox(-4.0F, -38.0F, -4.0F, 8.0F, 3.0F, 8.0F, new CubeDeformation(0.01F))
				.texOffs(347, 101).addBox(-2.0F, -39.0F, -3.0F, 4.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(212, 101).addBox(-3.0F, -13.0F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(86, 113).addBox(-1.0F, -11.0F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition tank1 = wholebody.addOrReplaceChild("tank1", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-4.5F, -11.0F, -27.0F, 9.0F, 22.0F, 54.0F, new CubeDeformation(0.0962F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition tank2 = wholebody.addOrReplaceChild("tank2", CubeListBuilder.create()
				.texOffs(127, 0).addBox(-4.5F, -11.0F, -27.0F, 9.0F, 22.0F, 54.0F, new CubeDeformation(0.1162F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition tank3 = wholebody.addOrReplaceChild("tank3", CubeListBuilder.create()
				.texOffs(254, 0).addBox(-4.5F, -11.0F, -27.0F, 9.0F, 22.0F, 54.0F, new CubeDeformation(0.1362F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition tank4 = wholebody.addOrReplaceChild("tank4", CubeListBuilder.create()
				.texOffs(381, 0).addBox(-4.5F, -11.0F, -27.0F, 9.0F, 22.0F, 54.0F, new CubeDeformation(0.1562F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition band_rear1 = wholebody.addOrReplaceChild("band_rear1", CubeListBuilder.create()
				.texOffs(274, 113).addBox(-4.5F, 10.205F, -8.0F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(297, 113).addBox(-4.5F, -11.205F, -8.0F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition band_rear2 = wholebody.addOrReplaceChild("band_rear2", CubeListBuilder.create()
				.texOffs(320, 113).addBox(-4.5F, 10.205F, -7.98F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(343, 113).addBox(-4.5F, -11.205F, -7.98F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition band_rear3 = wholebody.addOrReplaceChild("band_rear3", CubeListBuilder.create()
				.texOffs(366, 113).addBox(-4.5F, 10.205F, -7.96F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(389, 113).addBox(-4.5F, -11.205F, -7.96F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition band_rear4 = wholebody.addOrReplaceChild("band_rear4", CubeListBuilder.create()
				.texOffs(412, 113).addBox(-4.5F, 10.205F, -7.94F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(435, 113).addBox(-4.5F, -11.205F, -7.94F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_rear1_1 = wholebody.addOrReplaceChild("head_rear1_1", CubeListBuilder.create()
				.texOffs(218, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0355F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_rear1_2 = wholebody.addOrReplaceChild("head_rear1_2", CubeListBuilder.create()
				.texOffs(235, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0555F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_rear1_3 = wholebody.addOrReplaceChild("head_rear1_3", CubeListBuilder.create()
				.texOffs(252, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0755F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_rear1_4 = wholebody.addOrReplaceChild("head_rear1_4", CubeListBuilder.create()
				.texOffs(269, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0955F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_rear2_1 = wholebody.addOrReplaceChild("head_rear2_1", CubeListBuilder.create()
				.texOffs(363, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0251F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_rear2_2 = wholebody.addOrReplaceChild("head_rear2_2", CubeListBuilder.create()
				.texOffs(376, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0051F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_rear2_3 = wholebody.addOrReplaceChild("head_rear2_3", CubeListBuilder.create()
				.texOffs(389, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0149F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_rear2_4 = wholebody.addOrReplaceChild("head_rear2_4", CubeListBuilder.create()
				.texOffs(402, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0349F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition band_front1 = wholebody.addOrReplaceChild("band_front1", CubeListBuilder.create()
				.texOffs(274, 113).addBox(-4.5F, 10.205F, 6.0F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(297, 113).addBox(-4.5F, -11.205F, 6.0F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition band_front2 = wholebody.addOrReplaceChild("band_front2", CubeListBuilder.create()
				.texOffs(320, 113).addBox(-4.5F, 10.205F, 6.02F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(343, 113).addBox(-4.5F, -11.205F, 6.02F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition band_front3 = wholebody.addOrReplaceChild("band_front3", CubeListBuilder.create()
				.texOffs(366, 113).addBox(-4.5F, 10.205F, 6.04F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(389, 113).addBox(-4.5F, -11.205F, 6.04F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition band_front4 = wholebody.addOrReplaceChild("band_front4", CubeListBuilder.create()
				.texOffs(412, 113).addBox(-4.5F, 10.205F, 6.06F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F))
				.texOffs(435, 113).addBox(-4.5F, -11.205F, 6.06F, 9.0F, 1.0F, 2.0F, new CubeDeformation(0.2412F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_front1_1 = wholebody.addOrReplaceChild("head_front1_1", CubeListBuilder.create()
				.texOffs(286, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0355F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_front1_2 = wholebody.addOrReplaceChild("head_front1_2", CubeListBuilder.create()
				.texOffs(303, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0555F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_front1_3 = wholebody.addOrReplaceChild("head_front1_3", CubeListBuilder.create()
				.texOffs(320, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0755F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_front1_4 = wholebody.addOrReplaceChild("head_front1_4", CubeListBuilder.create()
				.texOffs(337, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0955F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_front2_1 = wholebody.addOrReplaceChild("head_front2_1", CubeListBuilder.create()
				.texOffs(415, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0251F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_front2_2 = wholebody.addOrReplaceChild("head_front2_2", CubeListBuilder.create()
				.texOffs(428, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0051F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_front2_3 = wholebody.addOrReplaceChild("head_front2_3", CubeListBuilder.create()
				.texOffs(441, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0149F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_front2_4 = wholebody.addOrReplaceChild("head_front2_4", CubeListBuilder.create()
				.texOffs(454, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0349F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(458, 113).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(197, 113).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(467, 113).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(17, 113).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(472, 113).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -32.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(479, 113).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(261, 113).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(488, 113).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(77, 113).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(493, 113).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 32.0F));

		return LayerDefinition.create(meshdefinition, 512, 256);
	}
}
