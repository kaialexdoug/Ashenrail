package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the box car.
//
// THIS FILE IS WRITTEN BY model_tools/FreightCarBuilder.java - change the shape there and
// run it again, because anything edited here is overwritten. How the model moves is in
// FreightCarModel.java, which the tool never touches.
public class BoxCarParts {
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
				.texOffs(129, 152).addBox(-5.0F, -2.7322F, -9.0F, 10.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
				.texOffs(196, 152).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(71, 216).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(71, 216).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(231, 152).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(78, 216).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(78, 216).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, 20.0F));

		PartDefinition axle1 = bogie_front.addOrReplaceChild("axle1", CubeListBuilder.create()
				.texOffs(85, 216).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle1_wheels1 = axle1.addOrReplaceChild("axle1_wheels1", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle1_wheels2 = axle1.addOrReplaceChild("axle1_wheels2", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle1_wheels3 = axle1.addOrReplaceChild("axle1_wheels3", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle1_wheels4 = axle1.addOrReplaceChild("axle1_wheels4", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle2 = bogie_front.addOrReplaceChild("axle2", CubeListBuilder.create()
				.texOffs(85, 216).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle2_wheels1 = axle2.addOrReplaceChild("axle2_wheels1", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle2_wheels2 = axle2.addOrReplaceChild("axle2_wheels2", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle2_wheels3 = axle2.addOrReplaceChild("axle2_wheels3", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle2_wheels4 = axle2.addOrReplaceChild("axle2_wheels4", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(129, 152).addBox(-5.0F, -2.7322F, -9.0F, 10.0F, 5.0F, 18.0F, new CubeDeformation(0.0F))
				.texOffs(196, 152).addBox(-9.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(71, 216).addBox(-10.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(71, 216).addBox(-10.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(231, 152).addBox(8.3F, -3.2322F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(78, 216).addBox(9.3F, -1.0F, -7.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(78, 216).addBox(9.3F, -1.0F, 5.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 16.7322F, -20.0F));

		PartDefinition axle3 = bogie_rear.addOrReplaceChild("axle3", CubeListBuilder.create()
				.texOffs(85, 216).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, 6.0F));

		PartDefinition axle3_wheels1 = axle3.addOrReplaceChild("axle3_wheels1", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle3_wheels2 = axle3.addOrReplaceChild("axle3_wheels2", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle3_wheels3 = axle3.addOrReplaceChild("axle3_wheels3", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle3_wheels4 = axle3.addOrReplaceChild("axle3_wheels4", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition axle4 = bogie_rear.addOrReplaceChild("axle4", CubeListBuilder.create()
				.texOffs(85, 216).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(-0.05F)),
				PartPose.offset(0.0F, 0.0F, -6.0F));

		PartDefinition axle4_wheels1 = axle4.addOrReplaceChild("axle4_wheels1", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(-7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2678F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(494, 152).addBox(7.9478F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition axle4_wheels2 = axle4.addOrReplaceChild("axle4_wheels2", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(-7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2778F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(501, 152).addBox(7.9678F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition axle4_wheels3 = axle4.addOrReplaceChild("axle4_wheels3", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(-7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2878F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(0, 216).addBox(7.9878F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition axle4_wheels4 = axle4.addOrReplaceChild("axle4_wheels4", CubeListBuilder.create()
				.texOffs(472, 152).addBox(-7.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(-5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(-8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(483, 152).addBox(5.5F, -4.0F, -1.5F, 2.0F, 8.0F, 3.0F, new CubeDeformation(0.2978F))
				.texOffs(406, 152).addBox(5.0822F, -5.0F, -2.0F, 0.0F, 10.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(7, 216).addBox(8.0078F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition underframe = partdefinition.addOrReplaceChild("underframe", CubeListBuilder.create()
				.texOffs(280, 152).addBox(-8.0F, -11.0F, -8.0F, 16.0F, 2.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(345, 152).addBox(-8.0F, -9.0F, -7.0F, 16.0F, 2.0F, 14.0F, new CubeDeformation(-0.02F))
				.texOffs(415, 152).addBox(-8.0F, -7.0F, -6.0F, 16.0F, 2.0F, 12.0F, new CubeDeformation(0.0F))
				.texOffs(36, 216).addBox(-3.0F, -10.0F, -32.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(36, 216).addBox(-3.0F, -10.0F, 30.0F, 6.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(169, 0).addBox(-12.0F, -13.0F, -31.0F, 24.0F, 2.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-11.0F, -37.0F, -31.0F, 22.0F, 24.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(342, 0).addBox(-12.0F, -15.0F, -31.0F, 1.0F, 2.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(0, 87).addBox(-12.0F, -37.0F, -31.0F, 1.0F, 2.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(381, 87).addBox(-12.0F, -38.0F, -31.0F, 2.0F, 1.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(127, 87).addBox(11.0F, -15.0F, -31.0F, 1.0F, 2.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(254, 87).addBox(11.0F, -37.0F, -31.0F, 1.0F, 2.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(0, 152).addBox(10.0F, -38.0F, -31.0F, 2.0F, 1.0F, 62.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -31.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -31.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -31.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -27.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -27.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -27.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -23.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -23.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -23.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -19.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -19.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -19.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -15.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -15.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -15.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -11.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -11.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -11.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -7.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -7.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -7.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, -3.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, -3.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, -3.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 1.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 1.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 1.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 5.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 5.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 5.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 9.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 9.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 9.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 13.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 13.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 13.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 17.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 17.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 17.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 21.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 21.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 21.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 25.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 25.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 25.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(266, 152).addBox(-12.0F, -35.0F, 29.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(273, 152).addBox(11.0F, -35.0F, 29.0F, 1.0F, 20.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(250, 216).addBox(-10.0F, -38.0F, 29.0F, 20.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(186, 152).addBox(-9.0F, -36.0F, -32.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(186, 152).addBox(-4.0F, -36.0F, -32.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(186, 152).addBox(3.0F, -36.0F, -32.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(186, 152).addBox(8.0F, -36.0F, -32.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(337, 216).addBox(-10.0F, -18.0F, -32.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(337, 216).addBox(-10.0F, -22.0F, -32.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(337, 216).addBox(-10.0F, -26.0F, -32.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(337, 216).addBox(-10.0F, -30.0F, -32.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(337, 216).addBox(-10.0F, -34.0F, -32.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(380, 216).addBox(-8.0F, -23.6F, -32.2F, 4.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
				.texOffs(380, 216).addBox(4.0F, -23.6F, -32.2F, 4.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
				.texOffs(122, 216).addBox(-12.0F, -13.0F, -32.0F, 24.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(14, 216).addBox(-12.0F, -11.0F, -30.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(25, 216).addBox(11.0F, -11.0F, -30.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(191, 152).addBox(-9.0F, -36.0F, 31.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(191, 152).addBox(-4.0F, -36.0F, 31.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(191, 152).addBox(3.0F, -36.0F, 31.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(191, 152).addBox(8.0F, -36.0F, 31.0F, 1.0F, 22.0F, 1.0F, new CubeDeformation(-0.15F))
				.texOffs(391, 216).addBox(-10.0F, -18.0F, 31.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(391, 216).addBox(-10.0F, -22.0F, 31.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(391, 216).addBox(-10.0F, -26.0F, 31.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(391, 216).addBox(-10.0F, -30.0F, 31.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(391, 216).addBox(-10.0F, -34.0F, 31.0F, 20.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(380, 216).addBox(-8.0F, -23.6F, 31.2F, 4.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
				.texOffs(380, 216).addBox(4.0F, -23.6F, 31.2F, 4.0F, 1.0F, 1.0F, new CubeDeformation(-0.1F))
				.texOffs(186, 216).addBox(-12.0F, -13.0F, 31.0F, 24.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(14, 216).addBox(-12.0F, -11.0F, 26.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F))
				.texOffs(25, 216).addBox(11.0F, -11.0F, 26.0F, 1.0F, 4.0F, 4.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 24.0F, 0.0F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(295, 216).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(173, 216).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(304, 216).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(53, 216).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(309, 216).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -32.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(316, 216).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(237, 216).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(325, 216).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(62, 216).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(330, 216).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 32.0F));

		return LayerDefinition.create(meshdefinition, 512, 256);
	}
}
