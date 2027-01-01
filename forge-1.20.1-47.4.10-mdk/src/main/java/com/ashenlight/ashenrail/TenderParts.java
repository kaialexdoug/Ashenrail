package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the tender.
//
// THIS FILE IS WRITTEN BY model_tools/RollingStockBuilder.java, which starts from the model
// drawn in Blockbench (kept in model_tools/blockbench) and changes it. Change the shape
// there and run it again, because anything edited here is overwritten. How the model
// moves is in TenderModel.java, which the tool never touches.
public class TenderParts {
	public static final int AXLE_COUNT = 4;

	// in blocks
	public static final double WHEEL_RADIUS = 0.1875d;

	// how far each bogie's pin is from the middle of the tender, in blocks
	public static final double BOGIE_OFFSET = 0.65625d;

	// where the axles are: this far from the middle of the tender toward its front, in blocks
	public static final double[] AXLE_OFFSETS = {0.875d, 0.4375d, -0.4375d, -0.875d};

	// The coal bunker, in pixels: half as wide as it is, from where to where along the tender
	// (toward its nose), and how high its floor and its brim are above the foot of the track.
	public static final float BUNKER_HALF_WIDTH = 7.0f;
	public static final float BUNKER_BACK = 4.0f;
	public static final float BUNKER_FRONT = 17.0f;
	public static final float BUNKER_FLOOR = 15.0f;
	public static final float BUNKER_BRIM = 29.8f;

	// The chute: half as wide inside as it is, how far its floor is above its hinge, and how
	// far it reaches from there.
	public static final float CHUTE_HALF_WIDTH = 2.1f;
	public static final float CHUTE_FLOOR = 0.05f;
	public static final float CHUTE_LONG = 5.6f;

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition bogie_front = partdefinition.addOrReplaceChild("bogie_front", CubeListBuilder.create()
				.texOffs(200, 107).addBox(-8.0F, -2.5F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(217, 49).addBox(-8.7F, -3.5F, -7.0F, 1.0F, 6.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(92, 107).addBox(-9.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(217, 49).addBox(7.7F, -3.5F, -7.0F, 1.0F, 6.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(92, 107).addBox(7.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(50, 107).addBox(-9.5F, -1.5F, 2.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(50, 107).addBox(7.5F, -1.5F, 2.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(50, 107).addBox(-9.5F, -1.5F, -5.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(50, 107).addBox(7.5F, -1.5F, -5.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 18.0F, 10.5F));

		PartDefinition wheelandaxle = bogie_front.addOrReplaceChild("wheelandaxle", CubeListBuilder.create().texOffs(0, 115).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 3.5F));

		PartDefinition wheel = wheelandaxle.addOrReplaceChild("wheel", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r1 = wheel.addOrReplaceChild("wheel_r1", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r2 = wheel.addOrReplaceChild("wheel_r2", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r3 = wheel.addOrReplaceChild("wheel_r3", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel2 = wheelandaxle.addOrReplaceChild("wheel2", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r4 = wheel2.addOrReplaceChild("wheel_r4", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r5 = wheel2.addOrReplaceChild("wheel_r5", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r6 = wheel2.addOrReplaceChild("wheel_r6", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheelandaxle2 = bogie_front.addOrReplaceChild("wheelandaxle2", CubeListBuilder.create().texOffs(0, 115).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -3.5F));

		PartDefinition wheel3 = wheelandaxle2.addOrReplaceChild("wheel3", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r7 = wheel3.addOrReplaceChild("wheel_r7", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r8 = wheel3.addOrReplaceChild("wheel_r8", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r9 = wheel3.addOrReplaceChild("wheel_r9", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel4 = wheelandaxle2.addOrReplaceChild("wheel4", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r10 = wheel4.addOrReplaceChild("wheel_r10", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r11 = wheel4.addOrReplaceChild("wheel_r11", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r12 = wheel4.addOrReplaceChild("wheel_r12", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create()
				.texOffs(200, 107).addBox(-8.0F, -2.5F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(217, 49).addBox(-8.7F, -3.5F, -7.0F, 1.0F, 6.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(92, 107).addBox(-9.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(217, 49).addBox(7.7F, -3.5F, -7.0F, 1.0F, 6.0F, 14.0F, new CubeDeformation(0.0F))
				.texOffs(92, 107).addBox(7.5F, -2.5F, -1.0F, 2.0F, 3.0F, 2.0F, new CubeDeformation(-0.02F))
				.texOffs(50, 107).addBox(-9.5F, -1.5F, 2.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(50, 107).addBox(7.5F, -1.5F, 2.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(50, 107).addBox(-9.5F, -1.5F, -5.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(50, 107).addBox(7.5F, -1.5F, -5.0F, 2.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 18.0F, -10.5F));

		PartDefinition wheelandaxle3 = bogie_rear.addOrReplaceChild("wheelandaxle3", CubeListBuilder.create().texOffs(0, 115).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 3.5F));

		PartDefinition wheel5 = wheelandaxle3.addOrReplaceChild("wheel5", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r13 = wheel5.addOrReplaceChild("wheel_r13", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r14 = wheel5.addOrReplaceChild("wheel_r14", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r15 = wheel5.addOrReplaceChild("wheel_r15", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel6 = wheelandaxle3.addOrReplaceChild("wheel6", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r16 = wheel6.addOrReplaceChild("wheel_r16", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r17 = wheel6.addOrReplaceChild("wheel_r17", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r18 = wheel6.addOrReplaceChild("wheel_r18", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheelandaxle4 = bogie_rear.addOrReplaceChild("wheelandaxle4", CubeListBuilder.create().texOffs(0, 115).addBox(-8.0F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, -3.5F));

		PartDefinition wheel7 = wheelandaxle4.addOrReplaceChild("wheel7", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r19 = wheel7.addOrReplaceChild("wheel_r19", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r20 = wheel7.addOrReplaceChild("wheel_r20", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r21 = wheel7.addOrReplaceChild("wheel_r21", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wheel8 = wheelandaxle4.addOrReplaceChild("wheel8", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(233, 87).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel_r22 = wheel8.addOrReplaceChild("wheel_r22", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(238, 87).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition wheel_r23 = wheel8.addOrReplaceChild("wheel_r23", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(243, 87).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel_r24 = wheel8.addOrReplaceChild("wheel_r24", CubeListBuilder.create()
				.texOffs(101, 107).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(108, 107).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(117, 87).addBox(-0.85F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(248, 87).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create()
				.texOffs(150, 0).addBox(-8.0F, 0.0F, -18.0F, 16.0F, 1.0F, 36.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-8.0F, -12.0F, -18.0F, 1.0F, 12.0F, 36.0F, new CubeDeformation(0.0F))
				.texOffs(75, 0).addBox(7.0F, -12.0F, -18.0F, 1.0F, 12.0F, 36.0F, new CubeDeformation(0.0F))
				.texOffs(33, 87).addBox(-7.0F, -12.0F, -18.0F, 14.0F, 12.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(64, 87).addBox(-7.0F, -12.0F, 17.0F, 4.0F, 12.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(75, 87).addBox(3.0F, -12.0F, 17.0F, 4.0F, 12.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(115, 107).addBox(-3.0F, -12.0F, 17.0F, 6.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(81, 115).addBox(-3.0F, -2.0F, 17.0F, 6.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(86, 87).addBox(-7.0F, -11.0F, 3.0F, 14.0F, 11.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(146, 49).addBox(-7.0F, -12.0F, -17.0F, 14.0F, 1.0F, 21.0F, new CubeDeformation(0.0F))
				.texOffs(0, 107).addBox(-3.0F, -13.0F, -11.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.0F))
				.texOffs(130, 107).addBox(-2.0F, -14.0F, -10.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(-0.2F))
				.texOffs(0, 87).addBox(-7.95F, -15.0F, 2.5F, 1.0F, 4.0F, 15.0F, new CubeDeformation(-0.2F))
				.texOffs(0, 87).addBox(6.95F, -15.0F, 2.5F, 1.0F, 4.0F, 15.0F, new CubeDeformation(-0.2F))
				.texOffs(147, 107).addBox(-8.0F, -15.0F, 17.0F, 16.0F, 4.0F, 1.0F, new CubeDeformation(-0.2F))
				.texOffs(147, 107).addBox(-8.0F, -15.0F, 3.0F, 16.0F, 4.0F, 1.0F, new CubeDeformation(-0.3F)),
				PartPose.offset(0.0F, 9.0F, 0.0F));

		PartDefinition slope_r1 = wholebody.addOrReplaceChild("slope_r1", CubeListBuilder.create().texOffs(124, 87).addBox(-7.95F, -0.4F, -5.6F, 1.0F, 4.0F, 6.0F, new CubeDeformation(-0.4F)), PartPose.offsetAndRotation(0.0F, -14.8F, 2.7F, 0.6435F, 0.0F, 0.0F));

		PartDefinition slope_r2 = wholebody.addOrReplaceChild("slope_r2", CubeListBuilder.create().texOffs(124, 87).addBox(6.95F, -0.4F, -5.6F, 1.0F, 4.0F, 6.0F, new CubeDeformation(-0.4F)), PartPose.offsetAndRotation(0.0F, -14.8F, 2.7F, 0.6435F, 0.0F, 0.0F));

		PartDefinition chute_r1 = wholebody.addOrReplaceChild("chute_r1", CubeListBuilder.create()
				.texOffs(25, 107).addBox(-3.0F, 0.0F, -0.4F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.05F))
				.texOffs(218, 87).addBox(-3.0F, -2.0F, -0.35F, 1.0F, 2.0F, 6.0F, new CubeDeformation(-0.1F))
				.texOffs(218, 87).addBox(2.0F, -2.0F, -0.35F, 1.0F, 2.0F, 6.0F, new CubeDeformation(-0.1F)),
				PartPose.offsetAndRotation(0.0F, -2.4F, 16.75F, -0.3491F, 0.0F, 0.0F));

		PartDefinition underside = partdefinition.addOrReplaceChild("underside", CubeListBuilder.create()
				.texOffs(0, 49).addBox(-7.0F, -4.0F, -17.0F, 2.0F, 3.0F, 34.0F, new CubeDeformation(0.0F))
				.texOffs(73, 49).addBox(5.0F, -4.0F, -17.0F, 2.0F, 3.0F, 34.0F, new CubeDeformation(0.0F))
				.texOffs(158, 87).addBox(-5.0F, -4.0F, -12.0F, 10.0F, 6.0F, 3.0F, new CubeDeformation(-0.02F))
				.texOffs(139, 87).addBox(-3.0F, -4.0F, -17.0F, 6.0F, 7.0F, 3.0F, new CubeDeformation(-0.02F))
				.texOffs(158, 87).addBox(-5.0F, -4.0F, 9.0F, 10.0F, 6.0F, 3.0F, new CubeDeformation(-0.02F))
				.texOffs(139, 87).addBox(-3.0F, -4.0F, 14.0F, 6.0F, 7.0F, 3.0F, new CubeDeformation(-0.02F)),
				PartPose.offset(0.0F, 14.0F, 0.0F));

		PartDefinition buffersfront = partdefinition.addOrReplaceChild("buffersfront", CubeListBuilder.create()
				.texOffs(185, 87).addBox(-7.0F, -4.0F, 17.0F, 14.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(138, 115).addBox(4.0F, -2.0F, 20.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(37, 115).addBox(-6.0F, -3.0F, 21.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(143, 115).addBox(-5.0F, -2.0F, 20.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(61, 107).addBox(-7.0F, -4.0F, 19.0F, 14.0F, 5.0F, 1.0F, new CubeDeformation(0.02F))
				.texOffs(46, 115).addBox(3.0F, -3.0F, 21.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 14.0F, 0.0F));

		PartDefinition buffersback = partdefinition.addOrReplaceChild("buffersback", CubeListBuilder.create()
				.texOffs(185, 87).addBox(-7.0F, -4.0F, 17.0F, 14.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(138, 115).addBox(4.0F, -2.0F, 20.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(37, 115).addBox(-6.0F, -3.0F, 21.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(143, 115).addBox(-5.0F, -2.0F, 20.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(61, 107).addBox(-7.0F, -4.0F, 19.0F, 14.0F, 5.0F, 1.0F, new CubeDeformation(0.02F))
				.texOffs(46, 115).addBox(3.0F, -3.0F, 21.0F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 14.0F, 0.0F, 0.0F, 3.1416F, 0.0F));

		PartDefinition couplerfront = partdefinition.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(96, 115).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(55, 115).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(105, 115).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(182, 107).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(110, 115).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, 18.0F));

		PartDefinition couplerback = partdefinition.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(117, 115).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(68, 115).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(126, 115).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(191, 107).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(131, 115).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 15.0F, -18.0F));

		return LayerDefinition.create(meshdefinition, 256, 256);
	}
}
