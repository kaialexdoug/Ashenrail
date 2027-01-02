package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.OreCar;
import com.ashenlight.ashenrail.traincarvariants.Tender;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class TrainCarRenderer extends EntityRenderer<TrainCar> {

    //official models
    private final SteamLocomotiveTest steamLocomotiveTest;
    private final SteamLocomotiveModel steamLocomotiveModel;
    private final OreCarModel oreCarModel;
    private final TenderModel tenderModel;
    private final ElectricLocomotiveModel electricLocomotiveModel;
    private final ElectricLocomotiveModel singleCabElectricLocomotiveModel;
    private final DieselLocomotiveModel dieselLocomotiveModel;
    private final PassengerCarModel ironPassengerCarModel;
    private final PassengerCarModel woodenPassengerCarModel;
    private final FreightCarModel boxCarModel;
    private final FreightCarModel tankCarModel;

    public TrainCarRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.5f;

        // official models
        this.steamLocomotiveTest = new SteamLocomotiveTest(context.bakeLayer(SteamLocomotiveTest.LAYER_LOCATION));
        this.steamLocomotiveModel = new SteamLocomotiveModel(context.bakeLayer(SteamLocomotiveModel.LAYER_LOCATION));
        this.oreCarModel = new OreCarModel(context.bakeLayer(OreCarModel.LAYER_LOCATION));
        this.tenderModel = new TenderModel(context.bakeLayer(TenderModel.LAYER_LOCATION));
        this.electricLocomotiveModel = new ElectricLocomotiveModel(context.bakeLayer(ElectricLocomotiveModel.LAYER_LOCATION));
        this.singleCabElectricLocomotiveModel = new ElectricLocomotiveModel(context.bakeLayer(ElectricLocomotiveModel.SINGLE_CAB));
        this.dieselLocomotiveModel = new DieselLocomotiveModel(context.bakeLayer(DieselLocomotiveModel.LAYER_LOCATION));
        this.ironPassengerCarModel = new PassengerCarModel(context.bakeLayer(PassengerCarModel.IRON));
        this.woodenPassengerCarModel = new PassengerCarModel(context.bakeLayer(PassengerCarModel.WOODEN));
        this.boxCarModel = new FreightCarModel(context.bakeLayer(FreightCarModel.BOX_CAR));
        this.tankCarModel = new FreightCarModel(context.bakeLayer(FreightCarModel.TANK_CAR));
    }

    @Override
    public ResourceLocation getTextureLocation(TrainCar trainCar) {
        return new ResourceLocation(
                AshenRail.MODID,
                "textures/entity/" + trainCar.getTextureId() + "_texture.png"
        );
    }

    private EntityModel<TrainCar> getModel(TrainCar trainCar) {
        return switch (trainCar.getModelId()) {
            case "steam_locomotive" -> this.steamLocomotiveModel;
            case "ore_car" -> this.oreCarModel;
            case "tender" -> this.tenderModel;
            case "electric_locomotive" -> this.electricLocomotiveModel;
            case "single_cab_electric_locomotive" -> this.singleCabElectricLocomotiveModel;
            case "diesel_locomotive" -> this.dieselLocomotiveModel;
            case "iron_passenger_car" -> this.ironPassengerCarModel;
            case "wooden_passenger_car" -> this.woodenPassengerCarModel;
            case "box_car" -> this.boxCarModel;
            case "tank_car" -> this.tankCarModel;
            default -> this.steamLocomotiveModel;
        };
    }

    // The line a car's body rolls about when it leans: this far down from the model's origin,
    // in model units. 15 is nine sixteenths of a block above the rails, where a body sits on
    // its bogies.
    private static final float ROLL_CENTRE_Y = 15.0f;

    // Leans a car's body as far as the car is leaning (see the leaning in TrainCar). Only the
    // body: the bogies, the frame under it and the couplers are parts of their own, and stay
    // level on the track.
    public static void leanBody(ModelPart body, TrainCar car, float partialTicks) {
        // (a part turned by a positive angle tips toward the car's right)
        float angle = -car.getLean(partialTicks) * Mth.DEG_TO_RAD;

        // a part turns about its own pivot, which is not at that height in every model: the
        // pivot is moved along with the turn, so that the body rolls about the line instead
        PartPose rest = body.getInitialPose();
        float below = ROLL_CENTRE_Y - rest.y;
        body.zRot = angle;
        body.x = rest.x + below * (float) Math.sin(angle);
        body.y = rest.y + below * (1.0f - (float) Math.cos(angle));
    }

    // Puts a bogie (0 the front one, 1 the rear one) the way it stands: turned and tilted against the
    // body, as the track runs under it.
    public static void poseBogie(ModelPart bogie, TrainCar car, int which, float partialTicks) {
        bogie.yRot = car.getBogieTurn(which, partialTicks) * Mth.DEG_TO_RAD;
        bogie.xRot = -car.getBogieTilt(which, partialTicks) * Mth.DEG_TO_RAD;
    }

    // Turns a car's coupler toward the coupler it holds, and draws it out of the car as far
    // as it takes for the two to meet (see the couplers in TrainCar). The part's pivot is the
    // coupler's pin, and its boxes point away from the car: toward the nose (+z) for the
    // front coupler, toward the tail for the rear one.
    public static void poseCoupler(ModelPart coupler, TrainCar car, boolean front, float partialTicks) {
        float[] pose = car.getCouplerPose(front, partialTicks);
        PartPose rest = coupler.getInitialPose();
        float out = pose[1] * 16.0f * (front ? 1.0f : -1.0f) * (float) Math.cos(pose[2]);

        coupler.yRot = rest.yRot + pose[0];
        coupler.xRot = rest.xRot + pose[2] * (front ? 1.0f : -1.0f);
        coupler.x = rest.x + out * (float) Math.sin(pose[0]);
        coupler.y = rest.y - pose[1] * 16.0f * (float) Math.sin(pose[2]);
        coupler.z = rest.z + out * (float) Math.cos(pose[0]);
    }

    // Lays the whole car over as far as it has gone over (see "on its side" in TrainCar): about the
    // middle of it, and up or down so that the lowest edge of it is on the ground.
    private void tip(TrainCar car, float partialTicks, PoseStack poseStack, double origin) {
        float tipped = car.getTipped(partialTicks);
        if (tipped == 0.0f) return;

        // (y goes down here, and a positive turn is toward the car's right)
        double centre = origin - car.getTippedCentre();
        poseStack.translate(0.0d, centre - car.getTippedLift(tipped), 0.0d);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-tipped));
        poseStack.translate(0.0d, -centre, 0.0d);
    }

    @Override
    public void render(TrainCar trainCar, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        // NOTE: nothing in here may move the car or its passengers. render() runs at frame rate,
        // after the render transform has already been derived from the entity's tick position,
        // so mutating position here fights that transform (and the chunk-section bookkeeping,
        // which expects one move per tick). Passengers are seated from TrainCar.positionRider,
        // driven once per tick by Entity.rideTick().

        // rendering the model
        poseStack.pushPose();

        double yOffset = 1.5d;

        poseStack.translate(0.0D, yOffset, 0.0D);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0f));
        poseStack.mulPose(Axis.YP.rotationDegrees(entityYaw));
        // (on a slope: tilted about the place on the ground that it stands on)
        poseStack.translate(0.0d, yOffset, 0.0d);
        poseStack.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTicks, trainCar.xRotO, trainCar.getXRot())));
        poseStack.translate(0.0d, -yOffset, 0.0d);
        this.tip(trainCar, partialTicks, poseStack, yOffset);

        EntityModel<TrainCar> model = this.getModel(trainCar);

        model.setupAnim(trainCar, 0, 0, partialTicks, 0, 0);

        VertexConsumer vertexConsumer = buffer.getBuffer(model.renderType(getTextureLocation(trainCar)));

        model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);

        // the coal in a tender (it has another texture, so it is drawn after the tender is done)
        if (trainCar instanceof Tender tender && tender.getCoalLayer() > 0) {
            this.tenderModel.renderCoal(poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY, tender.getCoalLayer());
        }

        // and what is in an ore car, in the same way
        if (trainCar instanceof OreCar oreCar && oreCar.getCargoLayer() > 0) {
            this.oreCarModel.renderCargo(oreCar, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        }

        poseStack.popPose();

        super.render(trainCar, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}
