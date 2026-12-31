package com.ashenlight.ashenrail;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

// The boxes that make up the steam locomotive.
//
// THIS FILE IS WRITTEN BY model_tools/RollingStockBuilder.java, which starts from the model
// drawn in Blockbench (kept in model_tools/blockbench) and changes it. Change the shape
// there and run it again, because anything edited here is overwritten. How the model
// moves is in SteamLocomotiveModel.java, which the tool never touches.
public class SteamLocomotiveParts {
	// how far each bogie's pin is from the middle of the locomotive, in blocks. the front bogie
	// is the one axle with small wheels, the rear bogie the two axles joined by the rods.
	public static final double FRONT_BOGIE_OFFSET = 1.1875d;
	public static final double REAR_BOGIE_OFFSET = 0.4375d;

	// where the axles are: this far from the middle of the locomotive toward its nose, in blocks
	public static final double[] AXLE_OFFSETS = {1.1875d, 0.0d, -0.875d};

	// the small front wheels turn this many times faster than the big ones, to roll at the same speed
	public static final float FRONT_WHEEL_TURNS = 1.6095f;

	// where a rod is on the rear bogie while it is level with the axles, in pixels from the
	// bogie's pivot (down, and toward the front). the model class moves it round from there.
	public static final float ROD_Y = 0.0f;
	public static final float ROD_Z = 7.0f;

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();

		PartDefinition bogie_front = partdefinition.addOrReplaceChild("bogie_front", CubeListBuilder.create(), PartPose.offset(0.0F, 18.0F, 19.0F));

		PartDefinition wheelandaxle3 = bogie_front.addOrReplaceChild("wheelandaxle3", CubeListBuilder.create().texOffs(220, 50).addBox(-14.5F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(6.5F, 0.0F, 0.0F));

		PartDefinition wheel5 = wheelandaxle3.addOrReplaceChild("wheel5", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition disc5 = wheel5.addOrReplaceChild("disc5", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(193, 277).addBox(0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition disc5_r1 = disc5.addOrReplaceChild("disc5_r1", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(198, 277).addBox(0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition disc5_r2 = disc5.addOrReplaceChild("disc5_r2", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(203, 277).addBox(0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition disc5_r3 = disc5.addOrReplaceChild("disc5_r3", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(208, 277).addBox(0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition flanges5 = wheel5.addOrReplaceChild("flanges5", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(-0.85F, 0.0F, 0.0F));

		PartDefinition flange_r13 = flanges5.addOrReplaceChild("flange_r13", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition flange_r14 = flanges5.addOrReplaceChild("flange_r14", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flange_r15 = flanges5.addOrReplaceChild("flange_r15", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition wheel6 = wheelandaxle3.addOrReplaceChild("wheel6", CubeListBuilder.create(), PartPose.offset(-13.0F, 0.0F, 0.0F));

		PartDefinition disc6 = wheel6.addOrReplaceChild("disc6", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2426F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2476F))
				.texOffs(193, 277).addBox(-0.9226F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition disc6_r1 = disc6.addOrReplaceChild("disc6_r1", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2526F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2576F))
				.texOffs(198, 277).addBox(-0.9426F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition disc6_r2 = disc6.addOrReplaceChild("disc6_r2", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2626F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2676F))
				.texOffs(203, 277).addBox(-0.9626F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition disc6_r3 = disc6.addOrReplaceChild("disc6_r3", CubeListBuilder.create()
				.texOffs(213, 277).addBox(-0.5F, -2.7574F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2726F))
				.texOffs(220, 277).addBox(-0.5F, -0.2426F, -1.0F, 1.0F, 3.0F, 2.0F, new CubeDeformation(0.2776F))
				.texOffs(208, 277).addBox(-0.9826F, -2.5F, -1.0F, 0.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition flanges6 = wheel6.addOrReplaceChild("flanges6", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offset(0.85F, 0.0F, 0.0F));

		PartDefinition flange_r16 = flanges6.addOrReplaceChild("flange_r16", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition flange_r17 = flanges6.addOrReplaceChild("flange_r17", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flange_r18 = flanges6.addOrReplaceChild("flange_r18", CubeListBuilder.create().texOffs(186, 277).addBox(0.0F, -3.5F, -1.5F, 0.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition bogie_rear = partdefinition.addOrReplaceChild("bogie_rear", CubeListBuilder.create(), PartPose.offset(0.0F, 16.1716F, -7.0F));

		PartDefinition wheelandaxle = bogie_rear.addOrReplaceChild("wheelandaxle", CubeListBuilder.create().texOffs(216, 144).addBox(-14.5F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(6.5F, 0.0F, -7.0F));

		PartDefinition wheel2 = wheelandaxle.addOrReplaceChild("wheel2", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition innerrims2 = wheel2.addOrReplaceChild("innerrims2", CubeListBuilder.create()
				.texOffs(258, 245).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(236, 260).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition innerrim_r1 = innerrims2.addOrReplaceChild("innerrim_r1", CubeListBuilder.create()
				.texOffs(260, 250).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(224, 260).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition innerrim_r2 = innerrims2.addOrReplaceChild("innerrim_r2", CubeListBuilder.create()
				.texOffs(248, 260).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(212, 260).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition innerrim_r3 = innerrims2.addOrReplaceChild("innerrim_r3", CubeListBuilder.create()
				.texOffs(260, 237).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(200, 260).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flanges2 = wheel2.addOrReplaceChild("flanges2", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(-1.4F, 0.0F, 0.0F));

		PartDefinition flange_r1 = flanges2.addOrReplaceChild("flange_r1", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition flange_r2 = flanges2.addOrReplaceChild("flange_r2", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flange_r3 = flanges2.addOrReplaceChild("flange_r3", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition spokes2 = wheel2.addOrReplaceChild("spokes2", CubeListBuilder.create().texOffs(264, 36).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offset(0.5F, 0.0F, 0.0F));

		PartDefinition spoke_r1 = spokes2.addOrReplaceChild("spoke_r1", CubeListBuilder.create().texOffs(202, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r2 = spokes2.addOrReplaceChild("spoke_r2", CubeListBuilder.create().texOffs(198, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r3 = spokes2.addOrReplaceChild("spoke_r3", CubeListBuilder.create().texOffs(264, 136).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel = wheelandaxle.addOrReplaceChild("wheel", CubeListBuilder.create(), PartPose.offset(-13.0F, 0.0F, 0.0F));

		PartDefinition innerrims = wheel.addOrReplaceChild("innerrims", CubeListBuilder.create()
				.texOffs(200, 255).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(258, 51).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition innerrim_r4 = innerrims.addOrReplaceChild("innerrim_r4", CubeListBuilder.create()
				.texOffs(168, 258).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(144, 256).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition innerrim_r5 = innerrims.addOrReplaceChild("innerrim_r5", CubeListBuilder.create()
				.texOffs(156, 258).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(132, 256).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition innerrim_r6 = innerrims.addOrReplaceChild("innerrim_r6", CubeListBuilder.create()
				.texOffs(258, 56).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(256, 46).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flanges = wheel.addOrReplaceChild("flanges", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(1.4F, 0.0F, 0.0F));

		PartDefinition flange_r4 = flanges.addOrReplaceChild("flange_r4", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition flange_r5 = flanges.addOrReplaceChild("flange_r5", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flange_r6 = flanges.addOrReplaceChild("flange_r6", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition spokes = wheel.addOrReplaceChild("spokes", CubeListBuilder.create().texOffs(72, 83).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offset(-0.5F, 0.0F, 0.0F));

		PartDefinition spoke_r4 = spokes.addOrReplaceChild("spoke_r4", CubeListBuilder.create().texOffs(66, 217).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r5 = spokes.addOrReplaceChild("spoke_r5", CubeListBuilder.create().texOffs(72, 101).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r6 = spokes.addOrReplaceChild("spoke_r6", CubeListBuilder.create().texOffs(72, 92).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheelandaxle2 = bogie_rear.addOrReplaceChild("wheelandaxle2", CubeListBuilder.create().texOffs(218, 93).addBox(-14.5F, -1.0F, -1.0F, 16.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offset(6.5F, 0.0F, 7.0F));

		PartDefinition wheel3 = wheelandaxle2.addOrReplaceChild("wheel3", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition innerrims3 = wheel3.addOrReplaceChild("innerrims3", CubeListBuilder.create()
				.texOffs(260, 255).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(54, 261).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition innerrim_r7 = innerrims3.addOrReplaceChild("innerrim_r7", CubeListBuilder.create()
				.texOffs(90, 261).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(42, 261).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition innerrim_r8 = innerrims3.addOrReplaceChild("innerrim_r8", CubeListBuilder.create()
				.texOffs(78, 261).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(30, 261).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition innerrim_r9 = innerrims3.addOrReplaceChild("innerrim_r9", CubeListBuilder.create()
				.texOffs(66, 261).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(260, 260).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flanges3 = wheel3.addOrReplaceChild("flanges3", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(-1.4F, 0.0F, 0.0F));

		PartDefinition flange_r7 = flanges3.addOrReplaceChild("flange_r7", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition flange_r8 = flanges3.addOrReplaceChild("flange_r8", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flange_r9 = flanges3.addOrReplaceChild("flange_r9", CubeListBuilder.create().texOffs(70, 277).addBox(0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition spokes3 = wheel3.addOrReplaceChild("spokes3", CubeListBuilder.create().texOffs(206, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offset(0.5F, 0.0F, 0.0F));

		PartDefinition spoke_r7 = spokes3.addOrReplaceChild("spoke_r7", CubeListBuilder.create().texOffs(218, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r8 = spokes3.addOrReplaceChild("spoke_r8", CubeListBuilder.create().texOffs(214, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r9 = spokes3.addOrReplaceChild("spoke_r9", CubeListBuilder.create().texOffs(210, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition wheel4 = wheelandaxle2.addOrReplaceChild("wheel4", CubeListBuilder.create(), PartPose.offset(-13.0F, 0.0F, 0.0F));

		PartDefinition innerrims4 = wheel4.addOrReplaceChild("innerrims4", CubeListBuilder.create()
				.texOffs(102, 261).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(180, 261).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition innerrim_r10 = innerrims4.addOrReplaceChild("innerrim_r10", CubeListBuilder.create()
				.texOffs(262, 5).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(138, 261).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition innerrim_r11 = innerrims4.addOrReplaceChild("innerrim_r11", CubeListBuilder.create()
				.texOffs(262, 0).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(126, 261).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition innerrim_r12 = innerrims4.addOrReplaceChild("innerrim_r12", CubeListBuilder.create()
				.texOffs(0, 262).addBox(-1.0F, -4.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F))
				.texOffs(114, 261).addBox(-1.0F, 3.8284F, -2.0F, 2.0F, 1.0F, 4.0F, new CubeDeformation(-0.01F)),
				PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flanges4 = wheel4.addOrReplaceChild("flanges4", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offset(1.4F, 0.0F, 0.0F));

		PartDefinition flange_r10 = flanges4.addOrReplaceChild("flange_r10", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -1.5708F, 0.0F, 0.0F));

		PartDefinition flange_r11 = flanges4.addOrReplaceChild("flange_r11", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.7854F, 0.0F, 0.0F));

		PartDefinition flange_r12 = flanges4.addOrReplaceChild("flange_r12", CubeListBuilder.create().texOffs(70, 277).addBox(-0.3F, -6.0F, -2.5F, 0.0F, 12.0F, 5.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.7854F, 0.0F, 0.0F));

		PartDefinition spokes4 = wheel4.addOrReplaceChild("spokes4", CubeListBuilder.create().texOffs(222, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offset(-0.5F, 0.0F, 0.0F));

		PartDefinition spoke_r10 = spokes4.addOrReplaceChild("spoke_r10", CubeListBuilder.create().texOffs(234, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r11 = spokes4.addOrReplaceChild("spoke_r11", CubeListBuilder.create().texOffs(230, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.3562F, 0.0F, 0.0F));

		PartDefinition spoke_r12 = spokes4.addOrReplaceChild("spoke_r12", CubeListBuilder.create().texOffs(226, 265).addBox(-0.5F, -4.0F, -0.5F, 1.0F, 8.0F, 1.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.5708F, 0.0F, 0.0F));

		PartDefinition pistonleft = bogie_rear.addOrReplaceChild("pistonleft", CubeListBuilder.create()
				.texOffs(0, 277).addBox(-0.5F, -1.0F, -15.0F, 1.0F, 2.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(42, 255).addBox(-1.0F, -1.0F, -15.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.2F))
				.texOffs(50, 266).addBox(-1.0F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.2F)),
				PartPose.offset(-8.0F, -3.1716F, 7.0F));

		PartDefinition pistonright = bogie_rear.addOrReplaceChild("pistonright", CubeListBuilder.create()
				.texOffs(35, 277).addBox(-0.5F, -1.0F, -15.0F, 1.0F, 2.0F, 16.0F, new CubeDeformation(0.0F))
				.texOffs(68, 266).addBox(0.0F, -1.0F, -15.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.2F))
				.texOffs(74, 266).addBox(0.0F, -1.0F, -1.0F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.2F)),
				PartPose.offset(8.0F, -3.1716F, 7.0F));

		PartDefinition underside = partdefinition.addOrReplaceChild("underside", CubeListBuilder.create()
				.texOffs(0, 239).addBox(-3.0F, -4.0F, -52.0F, 6.0F, 4.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(53, 218).addBox(-1.0F, -7.0F, -51.0F, 2.0F, 6.0F, 4.0F, new CubeDeformation(0.0F))
				.texOffs(70, 216).addBox(-1.0F, -2.0F, -42.0F, 2.0F, 2.0F, 29.0F, new CubeDeformation(0.0F))
				.texOffs(216, 100).addBox(-1.0F, -6.0F, -42.0F, 2.0F, 2.0F, 29.0F, new CubeDeformation(0.0F))
				.texOffs(132, 238).addBox(-3.0F, -7.0F, -47.0F, 6.0F, 8.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(220, 32).addBox(-3.0F, -7.0F, -33.0F, 6.0F, 8.0F, 10.0F, new CubeDeformation(0.0F))
				.texOffs(218, 66).addBox(-3.0F, -7.0F, -15.0F, 6.0F, 8.0F, 10.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 17.0F, 28.0F));

		PartDefinition couplerfront = underside.addOrReplaceChild("couplerfront", CubeListBuilder.create()
				.texOffs(271, 277).addBox(-1.0F, -0.5F, -2.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(245, 277).addBox(-2.0F, -1.0F, 0.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(280, 277).addBox(-2.0F, -1.0F, 2.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(227, 277).addBox(1.0F, -1.0F, 2.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(285, 277).addBox(-1.0F, -1.0F, 4.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -2.0F, -4.0F));

		PartDefinition couplerback = underside.addOrReplaceChild("couplerback", CubeListBuilder.create()
				.texOffs(292, 277).addBox(-1.0F, -0.5F, 0.0F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(258, 277).addBox(-2.0F, -1.0F, -2.0F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(301, 277).addBox(1.0F, -1.0F, -3.0F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(236, 277).addBox(-2.0F, -1.0F, -5.0F, 1.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(306, 277).addBox(-1.0F, -1.0F, -5.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -2.0F, -52.0F));

		PartDefinition wholebody = partdefinition.addOrReplaceChild("wholebody", CubeListBuilder.create(), PartPose.offset(0.0F, 15.0F, -6.0F));

		PartDefinition body = wholebody.addOrReplaceChild("body", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-8.0F, -6.0F, -18.0F, 16.0F, 1.0F, 48.0F, new CubeDeformation(0.0F))
				.texOffs(218, 84).addBox(-7.0F, -5.0F, 29.0F, 14.0F, 7.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(0, 49).addBox(-4.0F, -8.0F, -1.0F, 8.0F, 4.0F, 30.0F, new CubeDeformation(0.0F))
				.texOffs(140, 277).addBox(6.5F, -5.0F, 21.0F, 3.0F, 4.0F, 8.0F, new CubeDeformation(0.0F))
				.texOffs(163, 277).addBox(-9.5F, -5.0F, 21.0F, 3.0F, 4.0F, 8.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition buffer = body.addOrReplaceChild("buffer", CubeListBuilder.create()
				.texOffs(72, 112).addBox(-0.5F, -0.5F, -1.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(212, 248).addBox(-10.5F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(72, 110).addBox(-9.5F, -0.5F, -1.5F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(164, 238).addBox(-11.5F, -2.5F, -2.5F, 14.0F, 5.0F, 1.0F, new CubeDeformation(0.02F))
				.texOffs(258, 96).addBox(-1.5F, -1.5F, -0.5F, 3.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(4.5F, -2.5F, 33.5F));

		PartDefinition cab = wholebody.addOrReplaceChild("cab", CubeListBuilder.create()
				.texOffs(148, 100).addBox(2.1514F, 6.5541F, 1.0F, 16.0F, 12.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(132, 216).addBox(4.1514F, -4.4459F, -17.0F, 12.0F, 1.0F, 21.0F, new CubeDeformation(0.0F))
				.texOffs(218, 97).addBox(3.1514F, -3.4459F, 1.0F, 14.0F, 2.0F, 1.0F, new CubeDeformation(0.0F))
				.texOffs(194, 238).addBox(3.1514F, -3.4459F, -15.0F, 14.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
				PartPose.offset(-10.1514F, -24.5541F, -3.0F));

		PartDefinition cabroofside_r1 = cab.addOrReplaceChild("cabroofside_r1", CubeListBuilder.create().texOffs(0, 217).addBox(1.0F, -1.0F, -17.0F, 5.0F, 1.0F, 21.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.6545F));

		PartDefinition cabroofside_r2 = cab.addOrReplaceChild("cabroofside_r2", CubeListBuilder.create().texOffs(198, 216).addBox(-6.0F, -1.0F, -17.0F, 5.0F, 1.0F, 21.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(20.3027F, 0.0F, 0.0F, 0.0F, 0.0F, 0.6545F));

		PartDefinition roofpillar_r1 = cab.addOrReplaceChild("roofpillar_r1", CubeListBuilder.create().texOffs(174, 263).addBox(4.0F, -6.0F, 0.0F, 2.0F, 9.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.1514F, 3.5541F, -9.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition roofpillar_r2 = cab.addOrReplaceChild("roofpillar_r2", CubeListBuilder.create().texOffs(168, 263).addBox(4.0F, -6.0F, 0.0F, 2.0F, 9.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(2.1514F, 3.5541F, 6.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition roofpillar_r3 = cab.addOrReplaceChild("roofpillar_r3", CubeListBuilder.create().texOffs(162, 263).addBox(4.0F, -6.0F, 0.0F, 2.0F, 9.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(17.1514F, 3.5541F, 6.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition roofpillar_r4 = cab.addOrReplaceChild("roofpillar_r4", CubeListBuilder.create().texOffs(192, 261).addBox(4.0F, -6.0F, 0.0F, 2.0F, 9.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(17.1514F, 3.5541F, -9.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition cabrear_r1 = cab.addOrReplaceChild("cabrear_r1", CubeListBuilder.create().texOffs(24, 255).addBox(4.0F, -9.0F, 0.0F, 2.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(21.1514F, 15.5541F, -14.0F, 0.0F, 3.1416F, 0.0F));

		PartDefinition cabrear_r2 = cab.addOrReplaceChild("cabrear_r2", CubeListBuilder.create().texOffs(140, 33).addBox(5.0F, -9.0F, 0.0F, 2.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(10.1514F, 15.5541F, -14.0F, 0.0F, 3.1416F, 0.0F));

		PartDefinition cabside_r1 = cab.addOrReplaceChild("cabside_r1", CubeListBuilder.create().texOffs(216, 131).addBox(-8.0F, -9.0F, 0.0F, 16.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(3.1514F, 15.5541F, -7.0F, 0.0F, -1.5708F, 0.0F));

		PartDefinition cabside_r2 = cab.addOrReplaceChild("cabside_r2", CubeListBuilder.create().texOffs(182, 100).addBox(-8.0F, -9.0F, 0.0F, 16.0F, 12.0F, 1.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(18.1514F, 15.5541F, -7.0F, 0.0F, -1.5708F, 0.0F));

		PartDefinition smokestack = wholebody.addOrReplaceChild("smokestack", CubeListBuilder.create()
				.texOffs(128, 33).addBox(-1.5F, -3.0F, -1.5F, 3.0F, 11.0F, 3.0F, new CubeDeformation(0.0F))
				.texOffs(194, 241).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -26.0F, 25.5F));

		PartDefinition headlight = wholebody.addOrReplaceChild("headlight", CubeListBuilder.create()
				.texOffs(146, 34).addBox(1.0F, -2.0F, 0.0F, 0.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(249, 98).addBox(-1.0F, -2.0F, 0.0F, 2.0F, 0.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(146, 32).addBox(-1.0F, -2.0F, 0.0F, 0.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -11.0F, 30.0F));

		PartDefinition headlightsurrounding = headlight.addOrReplaceChild("headlightsurrounding", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 0.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(2, 2).addBox(1.0F, -1.0F, -1.0F, 0.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(0, 0).addBox(-1.0F, -1.0F, -1.0F, 0.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition headlightbulb = headlight.addOrReplaceChild("headlightbulb", CubeListBuilder.create().texOffs(2, 2).addBox(-1.0F, -2.0F, 1.0F, 2.0F, 2.0F, 0.0F, new CubeDeformation(-0.03F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition boiler = wholebody.addOrReplaceChild("boiler", CubeListBuilder.create()
				.texOffs(76, 49).addBox(-2.5F, 4.0355F, -15.5F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.01F))
				.texOffs(0, 116).addBox(-2.5F, -6.0355F, -15.5F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.01F))
				.texOffs(220, 54).addBox(-2.0F, -7.9645F, -10.5F, 4.0F, 2.0F, 9.0F, new CubeDeformation(0.0F))
				.texOffs(52, 238).addBox(-7.0F, 2.0355F, -10.5F, 3.0F, 4.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(52, 229).addBox(4.0F, 2.0355F, -10.5F, 3.0F, 4.0F, 5.0F, new CubeDeformation(0.0F))
				.texOffs(122, 247).addBox(4.0F, 2.0F, 6.0F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(264, 30).addBox(-6.0F, 2.0F, 6.0F, 2.0F, 4.0F, 2.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -12.0355F, 14.5F));

		PartDefinition boilerside_r1 = boiler.addOrReplaceChild("boilerside_r1", CubeListBuilder.create().texOffs(144, 115).addBox(-3.0F, -1.0F, -30.0F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(-5.0355F, -0.5F, 14.5F, 0.0F, 0.0F, -1.5708F));

		PartDefinition boilerside_r2 = boiler.addOrReplaceChild("boilerside_r2", CubeListBuilder.create().texOffs(128, 0).addBox(-3.0F, -1.0F, -30.0F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(-3.2071F, -3.9142F, 14.5F, 0.0F, 0.0F, -0.7854F));

		PartDefinition boilerside_r3 = boiler.addOrReplaceChild("boilerside_r3", CubeListBuilder.create().texOffs(72, 115).addBox(-3.0F, -1.0F, -30.0F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(3.9142F, -3.2071F, 14.5F, 0.0F, 0.0F, 0.7854F));

		PartDefinition boilerside_r4 = boiler.addOrReplaceChild("boilerside_r4", CubeListBuilder.create().texOffs(0, 83).addBox(-3.0F, -2.0F, -30.0F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.01F)), PartPose.offsetAndRotation(6.0355F, -0.5F, 14.5F, 0.0F, 0.0F, -1.5708F));

		PartDefinition boilerside_r5 = boiler.addOrReplaceChild("boilerside_r5", CubeListBuilder.create().texOffs(76, 82).addBox(-3.0F, -2.0F, -30.0F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(4.6213F, 3.9142F, 14.5F, 0.0F, 0.0F, -0.7854F));

		PartDefinition boilerside_r6 = boiler.addOrReplaceChild("boilerside_r6", CubeListBuilder.create().texOffs(148, 33).addBox(-3.0F, -2.0F, -30.0F, 5.0F, 2.0F, 31.0F, new CubeDeformation(-0.02F)), PartPose.offsetAndRotation(-3.9142F, 4.6213F, 14.5F, 0.0F, 0.0F, 0.7854F));

		PartDefinition boilerfront = boiler.addOrReplaceChild("boilerfront", CubeListBuilder.create()
				.texOffs(148, 66).addBox(-2.0F, 1.8284F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.01F))
				.texOffs(70, 182).addBox(-2.0F, -4.8284F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.01F))
				.texOffs(30, 255).addBox(-2.0F, -2.0F, 13.5F, 4.0F, 4.0F, 2.0F, new CubeDeformation(-0.01F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition boilerfront_r1 = boilerfront.addOrReplaceChild("boilerfront_r1", CubeListBuilder.create()
				.texOffs(0, 183).addBox(4.8284F, -4.8284F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.01F))
				.texOffs(142, 148).addBox(4.8284F, 1.8284F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.01F)),
				PartPose.offsetAndRotation(0.0F, 6.8284F, 0.0F, 0.0F, 0.0F, -1.5708F));

		PartDefinition boilerfront_r2 = boilerfront.addOrReplaceChild("boilerfront_r2", CubeListBuilder.create()
				.texOffs(140, 182).addBox(2.8284F, -9.6568F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.0F))
				.texOffs(72, 148).addBox(2.8284F, -3.0F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 6.8284F, 0.0F, 0.0F, 0.0F, -0.7854F));

		PartDefinition boilerfront_r3 = boilerfront.addOrReplaceChild("boilerfront_r3", CubeListBuilder.create()
				.texOffs(0, 149).addBox(-6.8284F, -9.6568F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.0F))
				.texOffs(210, 182).addBox(-6.8284F, -3.0F, -15.5F, 4.0F, 3.0F, 31.0F, new CubeDeformation(0.0F)),
				PartPose.offsetAndRotation(0.0F, 6.8284F, 0.0F, 0.0F, 0.0F, 0.7854F));

		PartDefinition inside = wholebody.addOrReplaceChild("inside", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition seat = inside.addOrReplaceChild("seat", CubeListBuilder.create()
				.texOffs(34, 266).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
				.texOffs(224, 238).addBox(-3.0F, -2.0F, -3.0F, 6.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
				PartPose.offset(0.0F, -8.0F, -10.0F));

		PartDefinition glow = wholebody.addOrReplaceChild("glow", CubeListBuilder.create()
				.texOffs(148, 100).addBox(-8.0F, -18.0F, -2.3F, 16.0F, 12.0F, 1.0F, new CubeDeformation(-0.1F))
				.texOffs(132, 216).addBox(-6.0F, -28.7F, -20.0F, 12.0F, 1.0F, 21.0F, new CubeDeformation(-0.1F))
				.texOffs(218, 97).addBox(-7.0F, -27.7F, -2.3F, 14.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F))
				.texOffs(194, 238).addBox(-7.0F, -27.7F, -17.7F, 14.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F))
				.texOffs(81, 277).addBox(-7.0F, -6.3F, -17.0F, 14.0F, 1.0F, 15.0F, new CubeDeformation(-0.1F)),
				PartPose.offset(0.0F, 0.0F, 0.0F));

		PartDefinition glow_cabside_r1 = glow.addOrReplaceChild("glow_cabside_r1", CubeListBuilder.create().texOffs(216, 131).addBox(-8.0F, -9.0F, -0.3F, 16.0F, 12.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(-7.0F, -9.0F, -10.0F, 0.0F, -1.5708F, 0.0F));

		PartDefinition glow_cabside_r2 = glow.addOrReplaceChild("glow_cabside_r2", CubeListBuilder.create().texOffs(182, 100).addBox(-8.0F, -9.0F, 0.3F, 16.0F, 12.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(8.0F, -9.0F, -10.0F, 0.0F, -1.5708F, 0.0F));

		PartDefinition glow_cabrear_r1 = glow.addOrReplaceChild("glow_cabrear_r1", CubeListBuilder.create().texOffs(24, 255).addBox(4.0F, -9.0F, -0.3F, 2.0F, 12.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(11.0F, -9.0F, -17.0F, 0.0F, 3.1416F, 0.0F));

		PartDefinition glow_cabrear_r2 = glow.addOrReplaceChild("glow_cabrear_r2", CubeListBuilder.create().texOffs(140, 33).addBox(5.0F, -9.0F, -0.3F, 2.0F, 12.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0.0F, -9.0F, -17.0F, 0.0F, 3.1416F, 0.0F));

		PartDefinition glow_roofpillar_r1 = glow.addOrReplaceChild("glow_roofpillar_r1", CubeListBuilder.create().texOffs(174, 263).addBox(3.7F, -6.0F, 0.3F, 2.0F, 9.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(-8.0F, -21.0F, -12.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition glow_roofpillar_r2 = glow.addOrReplaceChild("glow_roofpillar_r2", CubeListBuilder.create().texOffs(168, 263).addBox(4.3F, -6.0F, 0.3F, 2.0F, 9.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(-8.0F, -21.0F, 3.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition glow_roofpillar_r3 = glow.addOrReplaceChild("glow_roofpillar_r3", CubeListBuilder.create().texOffs(162, 263).addBox(4.3F, -6.0F, -0.3F, 2.0F, 9.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(7.0F, -21.0F, 3.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition glow_roofpillar_r4 = glow.addOrReplaceChild("glow_roofpillar_r4", CubeListBuilder.create().texOffs(192, 261).addBox(3.7F, -6.0F, -0.3F, 2.0F, 9.0F, 1.0F, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(7.0F, -21.0F, -12.0F, 0.0F, 1.5708F, 0.0F));

		PartDefinition glow_cabroofside_r1 = glow.addOrReplaceChild("glow_cabroofside_r1", CubeListBuilder.create().texOffs(0, 217).addBox(1.0F, -0.7F, -17.0F, 5.0F, 1.0F, 21.0F, new CubeDeformation(-0.11F)), PartPose.offsetAndRotation(-10.1514F, -24.5541F, -3.0F, 0.0F, 0.0F, -0.6545F));

		PartDefinition glow_cabroofside_r2 = glow.addOrReplaceChild("glow_cabroofside_r2", CubeListBuilder.create().texOffs(198, 216).addBox(-6.0F, -0.7F, -17.0F, 5.0F, 1.0F, 21.0F, new CubeDeformation(-0.11F)), PartPose.offsetAndRotation(10.1513F, -24.5541F, -3.0F, 0.0F, 0.0F, 0.6545F));

		PartDefinition lights_inside = wholebody.addOrReplaceChild("lights_inside", CubeListBuilder.create().texOffs(313, 277).addBox(-2.0F, -28.0F, -6.0F, 4.0F, 1.0F, 2.0F, new CubeDeformation(-0.02F)), PartPose.offset(0.0F, 0.0F, 0.0F));

		return LayerDefinition.create(meshdefinition, 512, 512);
	}
}
