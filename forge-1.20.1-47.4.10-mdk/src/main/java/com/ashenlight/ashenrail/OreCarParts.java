package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the ore car.
//
// THIS FILE IS WRITTEN BY model_tools/RollingStockBuilder.java, which starts from the model
// drawn in Blockbench (kept in model_tools/blockbench) and changes it. Change the shape
// there and run it again, because anything edited here is overwritten. How the model
// moves is in OreCarModel.java, which the tool never touches.
public class OreCarParts {
	public static final int AXLE_COUNT = 4;

	// in blocks
	public static final double WHEEL_RADIUS = 0.1875d;

	// how far each bogie's pin is from the middle of the car, in blocks
	public static final double BOGIE_OFFSET = 0.6875d;

	// where the axles are: this far from the middle of the car toward its front, in blocks
	public static final double[] AXLE_OFFSETS = {0.96875d, 0.40625d, -0.40625d, -0.96875d};

	// how much lower the floor of the tub is than it was drawn in Blockbench, in blocks
	public static final double FLOOR_DROP = 0.25d;

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition bogie_front = partdefinition.addOrReplaceChild("bogie_front", CubeListBuilder.create()
				.texOffs(100, 225).addBox(-8.0F, -2.5F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(164, 180).addBox(-8.7F, -3.5F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(0, 225).addBox(-9.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(164, 180).addBox(7.7F, -3.5F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(0, 225).addBox(7.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(226, 180).addBox(-9.5F, -1.5F, 3.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(226, 180).addBox(7.5F, -1.5F, 3.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(226, 180).addBox(-9.5F, -1.5F, -6.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(226, 180).addBox(7.5F, -1.5F, -6.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 18.0F, 11.0F));

		PartDefinition wheelandaxle = bogie_front.addOrReplaceChild("wheelandaxle", CubeListBuilder.create().texOffs(96, 134).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 4.5F));

		PartDefinition wheel = wheelandaxle.addOrReplaceChild("wheel", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r1 = wheel.addOrReplaceChild("wheel_r1", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r2 = wheel.addOrReplaceChild("wheel_r2", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r3 = wheel.addOrReplaceChild("wheel_r3", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel2 = wheelandaxle.addOrReplaceChild("wheel2", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r4 = wheel2.addOrReplaceChild("wheel_r4", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r5 = wheel2.addOrReplaceChild("wheel_r5", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r6 = wheel2.addOrReplaceChild("wheel_r6", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheelandaxle2 = bogie_front.addOrReplaceChild("wheelandaxle2", CubeListBuilder.create().texOffs(112, 32).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -4.5F));

		PartDefinition wheel3 = wheelandaxle2.addOrReplaceChild("wheel3", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r7 = wheel3.addOrReplaceChild("wheel_r7", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r8 = wheel3.addOrReplaceChild("wheel_r8", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r9 = wheel3.addOrReplaceChild("wheel_r9", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel4 = wheelandaxle2.addOrReplaceChild("wheel4", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r10 = wheel4.addOrReplaceChild("wheel_r10", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r11 = wheel4.addOrReplaceChild("wheel_r11", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r12 = wheel4.addOrReplaceChild("wheel_r12", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(100, 225).addBox(-8.0F, -2.5F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(164, 180).addBox(-8.7F, -3.5F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(0, 225).addBox(-9.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(164, 180).addBox(7.7F, -3.5F, -8.0F, 1.0F, 6.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(0, 225).addBox(7.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(226, 180).addBox(-9.5F, -1.5F, 3.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(226, 180).addBox(7.5F, -1.5F, 3.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(226, 180).addBox(-9.5F, -1.5F, -6.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(226, 180).addBox(7.5F, -1.5F, -6.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 18.0F, -11.0F));

		PartDefinition wheelandaxle3 = bogie_rear.addOrReplaceChild("wheelandaxle3", CubeListBuilder.create().texOffs(96, 134).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 4.5F));

		PartDefinition wheel5 = wheelandaxle3.addOrReplaceChild("wheel5", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r13 = wheel5.addOrReplaceChild("wheel_r13", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r14 = wheel5.addOrReplaceChild("wheel_r14", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r15 = wheel5.addOrReplaceChild("wheel_r15", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel6 = wheelandaxle3.addOrReplaceChild("wheel6", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r16 = wheel6.addOrReplaceChild("wheel_r16", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r17 = wheel6.addOrReplaceChild("wheel_r17", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r18 = wheel6.addOrReplaceChild("wheel_r18", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheelandaxle4 = bogie_rear.addOrReplaceChild("wheelandaxle4", CubeListBuilder.create().texOffs(112, 32).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -4.5F));

		PartDefinition wheel7 = wheelandaxle4.addOrReplaceChild("wheel7", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r19 = wheel7.addOrReplaceChild("wheel_r19", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r20 = wheel7.addOrReplaceChild("wheel_r20", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r21 = wheel7.addOrReplaceChild("wheel_r21", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel8 = wheelandaxle4.addOrReplaceChild("wheel8", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(206, 180).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r22 = wheel8.addOrReplaceChild("wheel_r22", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(211, 180).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r23 = wheel8.addOrReplaceChild("wheel_r23", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(216, 180).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r24 = wheel8.addOrReplaceChild("wheel_r24", CubeListBuilder.create()
				.texOffs(9, 225).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(16, 225).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(199, 180).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(221, 180).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(112, 0).addBox(-6.0F, 10.0F, -7.0F, 12.0F, 2.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(82, 93).addBox(8.2F, -7.0F, -20.0F, 1.0F, 1.0F, 40.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-8.0F, 9.0F, -20.0F, 16.0F, 1.0F, 40.0F, new CubeDeformation(0.02F))
				.texOffs(36, 134).addBox(-7.0F, -7.0F, -20.0F, 14.0F, 12.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(66, 134).addBox(-7.0F, -7.0F, 19.0F, 14.0F, 12.0F, 1.0F, new CubeDeformation(-0.02F))
				.texOffs(112, 36).addBox(-9.0F, -7.0F, -20.0F, 18.0F, 1.0F, 1.0F, new CubeDeformation(0.01F))
				.texOffs(112, 38).addBox(-9.0F, -7.0F, 19.0F, 18.0F, 1.0F, 1.0F, new CubeDeformation(0.01F))
				.texOffs(0, 93).addBox(-9.2F, -7.0F, -20.0F, 1.0F, 1.0F, 40.0F, new CubeDeformation(0.0F))
				.texOffs(0, 180).addBox(-8.0F, 5.0F, -20.0F, 1.0F, 4.0F, 40.0F, new CubeDeformation(0.0F))
				.texOffs(0, 180).addBox(7.0F, 5.0F, -20.0F, 1.0F, 4.0F, 40.0F, new CubeDeformation(0.0F))
				.texOffs(23, 225).addBox(-7.0F, 5.0F, -20.0F, 14.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(23, 225).addBox(-7.0F, 5.0F, 19.0F, 14.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(54, 225).addBox(6.0F, 5.0F, 19.0F, 2.0F, 4.0F, 1.0F, new CubeDeformation(0.02F))
				.texOffs(61, 225).addBox(6.0F, 5.0F, -20.0F, 2.0F, 4.0F, 1.0F, new CubeDeformation(0.02F))
				.texOffs(68, 225).addBox(-8.0F, 5.0F, 19.0F, 2.0F, 4.0F, 1.0F, new CubeDeformation(0.02F))
				.texOffs(75, 225).addBox(-8.0F, 5.0F, -20.0F, 2.0F, 4.0F, 1.0F, new CubeDeformation(0.02F)),
				PartPose.offset(0.0F, 4.0F, 0.0F));

		PartDefinition cube_r61 = wholebody.addOrReplaceChild("cube_r61", CubeListBuilder.create()
				.texOffs(164, 101).addBox(-1.0F, -7.0F, -1.0F, 2.0F, 12.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(164, 88).addBox(-1.0F, -7.0F, -40.0F, 2.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(7.0F, 0.2F, 20.0F, 0.0F, 0.0F, 0.0873F));

		PartDefinition cube_r62 = wholebody.addOrReplaceChild("cube_r62", CubeListBuilder.create()
				.texOffs(164, 114).addBox(-1.0F, -7.0F, -1.0F, 2.0F, 12.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(0, 162).addBox(-1.0F, -7.0F, -40.0F, 2.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(-7.0F, 0.2F, 20.0F, 0.0F, 0.0F, -0.0873F));

		PartDefinition cube_r63 = wholebody.addOrReplaceChild("cube_r63", CubeListBuilder.create().texOffs(82, 41).addBox(-1.0F, -12.0F, -20.0F, 1.0F, 12.0F, 40.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(-7.0F, 5.0F, 0.0F, 0.0F, 0.0F, -0.0873F));

		PartDefinition cube_r64 = wholebody.addOrReplaceChild("cube_r64", CubeListBuilder.create().texOffs(0, 41).addBox(0.0F, -12.0F, -20.0F, 1.0F, 12.0F, 40.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(7.0F, 5.0F, 0.0F, 0.0F, 0.0F, 0.0873F));

		PartDefinition underside = partdefinition.addOrReplaceChild("underside", CubeListBuilder.create()
				.texOffs(83, 180).addBox(-2.0F, 2.0F, -18.0F, 4.0F, 2.0F, 36.0F, new CubeDeformation(-0.02F))
				.texOffs(237, 180).addBox(-3.0F, 2.0F, -20.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(-0.02F))
				.texOffs(237, 180).addBox(-3.0F, 2.0F, 17.0F, 6.0F, 3.0F, 3.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 12.0F, 0.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(163, 225).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(137, 225).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(172, 225).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(82, 225).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(177, 225).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 20.0F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(184, 225).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(150, 225).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(193, 225).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(91, 225).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(198, 225).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -20.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}
}
