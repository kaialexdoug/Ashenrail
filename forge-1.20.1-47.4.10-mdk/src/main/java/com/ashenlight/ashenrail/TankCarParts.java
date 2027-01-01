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
				.texOffs(92, 77).addBox(-5.0F, -2.7322F, -9.0F, 10.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
				.texOffs(240, 77).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(95, 114).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(95, 114).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(275, 77).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(102, 114).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(102, 114).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, 20.0F));

		PartDefinition axle1 = bogie_front.addOrReplaceChild("axle1", CubeListBuilder.create()
				.texOffs(109, 114).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle1_wheels1 = axle1.addOrReplaceChild("axle1_wheels1", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle1_wheels2 = axle1.addOrReplaceChild("axle1_wheels2", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle1_wheels3 = axle1.addOrReplaceChild("axle1_wheels3", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle1_wheels4 = axle1.addOrReplaceChild("axle1_wheels4", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle2 = bogie_front.addOrReplaceChild("axle2", CubeListBuilder.create()
				.texOffs(109, 114).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle2_wheels1 = axle2.addOrReplaceChild("axle2_wheels1", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle2_wheels2 = axle2.addOrReplaceChild("axle2_wheels2", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle2_wheels3 = axle2.addOrReplaceChild("axle2_wheels3", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle2_wheels4 = axle2.addOrReplaceChild("axle2_wheels4", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(92, 77).addBox(-5.0F, -2.7322F, -9.0F, 10.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
				.texOffs(240, 77).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(95, 114).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(95, 114).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(275, 77).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(102, 114).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(102, 114).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, -20.0F));

		PartDefinition axle3 = bogie_rear.addOrReplaceChild("axle3", CubeListBuilder.create()
				.texOffs(109, 114).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle3_wheels1 = axle3.addOrReplaceChild("axle3_wheels1", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle3_wheels2 = axle3.addOrReplaceChild("axle3_wheels2", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle3_wheels3 = axle3.addOrReplaceChild("axle3_wheels3", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle3_wheels4 = axle3.addOrReplaceChild("axle3_wheels4", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle4 = bogie_rear.addOrReplaceChild("axle4", CubeListBuilder.create()
				.texOffs(109, 114).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle4_wheels1 = axle4.addOrReplaceChild("axle4_wheels1", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(33, 102).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle4_wheels2 = axle4.addOrReplaceChild("axle4_wheels2", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(40, 102).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle4_wheels3 = axle4.addOrReplaceChild("axle4_wheels3", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(47, 102).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle4_wheels4 = axle4.addOrReplaceChild("axle4_wheels4", CubeListBuilder.create()
				.texOffs(472, 77).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 77).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(378, 77).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 102).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition underframe = partdefinition.addOrReplaceChild("underframe", CubeListBuilder.create()
				.texOffs(0, 114).addBox(-3.0F, -10.0F, -32.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(0, 114).addBox(-3.0F, -10.0F, 30.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(149, 77).addBox(-12.0F, -13.0F, -31.0F, 24.0F, 2.0F, 21.0F, new CubeDeformation(0.0F))
				.texOffs(61, 102).addBox(-11.0F, -15.0F, -17.0F, 22.0F, 2.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(226, 102).addBox(-11.0F, -17.0F, -16.0F, 22.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(451, 102).addBox(-11.0F, -19.0F, -15.0F, 22.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(357, 102).addBox(-10.0F, -16.0F, -26.0F, 20.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(146, 114).addBox(-12.0F, -13.0F, -32.0F, 24.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(179, 102).addBox(-12.0F, -11.0F, -30.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(190, 102).addBox(11.0F, -11.0F, -30.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(149, 77).addBox(-12.0F, -13.0F, 10.0F, 24.0F, 2.0F, 21.0F, new CubeDeformation(0.0F))
				.texOffs(120, 102).addBox(-11.0F, -15.0F, 10.0F, 22.0F, 2.0F, 7.0F, new CubeDeformation(0.0F))
				.texOffs(281, 102).addBox(-11.0F, -17.0F, 11.0F, 22.0F, 2.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(26, 114).addBox(-11.0F, -19.0F, 12.0F, 22.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(404, 102).addBox(-10.0F, -16.0F, 23.0F, 20.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(210, 114).addBox(-12.0F, -13.0F, 31.0F, 24.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(179, 102).addBox(-12.0F, -11.0F, 26.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(190, 102).addBox(11.0F, -11.0F, 26.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(439, 77).addBox(-3.0F, -38.0F, -5.0F, 6.0F, 3.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(0, 102).addBox(-4.0F, -38.0F, -4.0F, 8.0F, 3.0F, 8.0F, new CubeDeformation(0.01F))
				.texOffs(336, 102).addBox(-2.0F, -39.0F, -3.0F, 4.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(201, 102).addBox(-3.0F, -13.0F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(86, 114).addBox(-1.0F, -11.0F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(0.0F)),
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
				.texOffs(0, 77).addBox(-4.5F, -11.0F, -8.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.4462F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition band_rear2 = wholebody.addOrReplaceChild("band_rear2", CubeListBuilder.create()
				.texOffs(23, 77).addBox(-4.5F, -11.0F, -8.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.4662F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition band_rear3 = wholebody.addOrReplaceChild("band_rear3", CubeListBuilder.create()
				.texOffs(46, 77).addBox(-4.5F, -11.0F, -8.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.4862F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition band_rear4 = wholebody.addOrReplaceChild("band_rear4", CubeListBuilder.create()
				.texOffs(69, 77).addBox(-4.5F, -11.0F, -8.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.5062F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_rear1_1 = wholebody.addOrReplaceChild("head_rear1_1", CubeListBuilder.create()
				.texOffs(310, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0355F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_rear1_2 = wholebody.addOrReplaceChild("head_rear1_2", CubeListBuilder.create()
				.texOffs(327, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0555F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_rear1_3 = wholebody.addOrReplaceChild("head_rear1_3", CubeListBuilder.create()
				.texOffs(344, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0755F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_rear1_4 = wholebody.addOrReplaceChild("head_rear1_4", CubeListBuilder.create()
				.texOffs(361, 77).addBox(-3.5F, -8.5F, -28.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0955F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_rear2_1 = wholebody.addOrReplaceChild("head_rear2_1", CubeListBuilder.create()
				.texOffs(387, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0251F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_rear2_2 = wholebody.addOrReplaceChild("head_rear2_2", CubeListBuilder.create()
				.texOffs(400, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0051F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_rear2_3 = wholebody.addOrReplaceChild("head_rear2_3", CubeListBuilder.create()
				.texOffs(413, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0149F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_rear2_4 = wholebody.addOrReplaceChild("head_rear2_4", CubeListBuilder.create()
				.texOffs(426, 77).addBox(-2.5F, -6.0F, -29.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0349F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition band_front1 = wholebody.addOrReplaceChild("band_front1", CubeListBuilder.create()
				.texOffs(0, 77).addBox(-4.5F, -11.0F, 6.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.4462F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition band_front2 = wholebody.addOrReplaceChild("band_front2", CubeListBuilder.create()
				.texOffs(23, 77).addBox(-4.5F, -11.0F, 6.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.4662F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition band_front3 = wholebody.addOrReplaceChild("band_front3", CubeListBuilder.create()
				.texOffs(46, 77).addBox(-4.5F, -11.0F, 6.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.4862F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition band_front4 = wholebody.addOrReplaceChild("band_front4", CubeListBuilder.create()
				.texOffs(69, 77).addBox(-4.5F, -11.0F, 6.0F, 9.0F, 22.0F, 2.0F, new CubeDeformation(0.5062F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_front1_1 = wholebody.addOrReplaceChild("head_front1_1", CubeListBuilder.create()
				.texOffs(310, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0355F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_front1_2 = wholebody.addOrReplaceChild("head_front1_2", CubeListBuilder.create()
				.texOffs(327, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0555F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_front1_3 = wholebody.addOrReplaceChild("head_front1_3", CubeListBuilder.create()
				.texOffs(344, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0755F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_front1_4 = wholebody.addOrReplaceChild("head_front1_4", CubeListBuilder.create()
				.texOffs(361, 77).addBox(-3.5F, -8.5F, 27.0F, 7.0F, 17.0F, 1.0F, new CubeDeformation(0.0955F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition head_front2_1 = wholebody.addOrReplaceChild("head_front2_1", CubeListBuilder.create()
				.texOffs(387, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0251F)),
				PartPose.offset(0.0F, -24.0F, 0.0F));

		PartDefinition head_front2_2 = wholebody.addOrReplaceChild("head_front2_2", CubeListBuilder.create()
				.texOffs(400, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(-0.0051F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition head_front2_3 = wholebody.addOrReplaceChild("head_front2_3", CubeListBuilder.create()
				.texOffs(413, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0149F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 1.5708F));

		PartDefinition head_front2_4 = wholebody.addOrReplaceChild("head_front2_4", CubeListBuilder.create()
				.texOffs(426, 77).addBox(-2.5F, -6.0F, 28.0F, 5.0F, 12.0F, 1.0F, new CubeDeformation(0.0349F)),
				PartPose.offsetAndRotation(0.0F, -24.0F, 0.0F, 0.0F, 0.0F, 2.3562F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(274, 114).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(197, 114).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(283, 114).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(17, 114).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(288, 114).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -32.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(295, 114).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(261, 114).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(304, 114).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(77, 114).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(309, 114).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 32.0F));

		return LayerDefinition.create(meshdefinition, 512, 256);
	}
}
