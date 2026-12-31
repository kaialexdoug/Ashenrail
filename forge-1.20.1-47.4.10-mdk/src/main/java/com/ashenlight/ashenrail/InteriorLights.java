package com.ashenlight.ashenrail;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// How the inside of a car is drawn: lit by its own lamps while its lights are on (see "the
// lights inside" in TrainCar), and like the rest of the car while they are off.
//
// A model that has lights inside keeps three parts for them, all hanging from its body:
//   inside         what stands in the room: the seats, the desk
//   glow           the room's walls, floor and ceiling over again, a hair inside the real ones
//   lights_inside  the lamps on the ceiling
// The model tools make them (see LINING in model_tools/PassengerCarBuilder.java).
//
// With the lights on, "inside" and "glow" are drawn in the light of a lamp, whatever the light
// outside is, and the lamps themselves at full brightness. With the lights off "inside" and
// "glow" are drawn in the light around the car, like the rest of it, and the lamps darker than
// they are painted, like a headlight that is off. All three are always drawn: the switch only
// changes the light they are in. ("glow" stands a little inside the car's own walls. If it came
// and went with the lights, the room would shrink and grow whenever they were switched.)
//
// Whoever rides a car whose lights are on is drawn in the same lamplight (see onRenderRider).
@Mod.EventBusSubscriber(modid = AshenRail.MODID, value = Dist.CLIENT)
public class InteriorLights {
    // The lamps light the room as a lamp in a house does: this is the level of that light, of
    // the 15 that the game has. A little under the brightest, which keeps the warm colour that
    // the game gives lamplight at night. (By day the daylight is brighter, and nothing changes.)
    private static final int LAMP_LEVEL = 14;

    // how dark a lamp that is off is drawn (1 = as bright as the rest of the car)
    private static final float UNLIT_LAMPS = 0.4f;

    // the light that the inside of a car is drawn in while its lamps are on
    public static int lamplight(int packedLight) {
        return LightTexture.pack(Math.max(LightTexture.block(packedLight), LAMP_LEVEL), LightTexture.sky(packedLight));
    }

    // Before a model draws its body: leaves the three parts out of it. (They are drawn
    // afterwards, on their own: see draw.)
    public static void hide(ModelPart inside, ModelPart glow, ModelPart lamps) {
        inside.visible = false;
        glow.visible = false;
        lamps.visible = false;
    }

    // After a model has drawn its body: draws the three parts, where the body puts them.
    public static void draw(PoseStack poseStack, VertexConsumer vertexConsumer, ModelPart body,
                            ModelPart inside, ModelPart glow, ModelPart lamps, boolean lit,
                            int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
        inside.visible = true;
        glow.visible = true;
        lamps.visible = true;

        poseStack.pushPose();
        body.translateAndRotate(poseStack);

        int roomLight = lit ? lamplight(packedLight) : packedLight;
        inside.render(poseStack, vertexConsumer, roomLight, packedOverlay, red, green, blue, alpha);
        glow.render(poseStack, vertexConsumer, roomLight, packedOverlay, red, green, blue, alpha);
        if (lit) {
            lamps.render(poseStack, vertexConsumer, LightTexture.FULL_BRIGHT, packedOverlay, red, green, blue, alpha);
        } else {
            lamps.render(poseStack, vertexConsumer, packedLight, packedOverlay, red * UNLIT_LAMPS, green * UNLIT_LAMPS, blue * UNLIT_LAMPS, alpha);
        }

        poseStack.popPose();
    }

    // ---- the riders
    //
    // The game draws a rider itself, in the light of the place the rider is at: at night, dark,
    // in a room that is lit. So a rider of a car whose lights are on is drawn here instead, the
    // game's own way but in lamplight: the game's drawing of them is called off, and done again
    // with that light.

    // while a rider is being drawn again (which asks here a second time)
    private static boolean drawingRider = false;

    // (first of all the listeners: the others then hear of the rider once, when it is drawn again)
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRenderRider(RenderLivingEvent.Pre<?, ?> event) {
        if (drawingRider) return;
        LivingEntity rider = event.getEntity();
        if (!(rider.getVehicle() instanceof TrainCar car) || !car.areInteriorLightsOn()) return;

        int lamplight = lamplight(event.getPackedLight());
        if (lamplight == event.getPackedLight()) return;   // it is as bright as that there anyway

        event.setCanceled(true);
        drawingRider = true;
        try {
            drawRider(event.getRenderer(), rider, event.getPartialTick(), event.getPoseStack(), event.getMultiBufferSource(), lamplight);
        } finally {
            drawingRider = false;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends LivingEntity> void drawRider(LivingEntityRenderer<?, ?> renderer, LivingEntity rider, float partialTick,
                                                            PoseStack poseStack, MultiBufferSource buffers, int light) {
        float yaw = Mth.lerp(partialTick, rider.yRotO, rider.getYRot());
        ((LivingEntityRenderer<T, ?>) renderer).render((T) rider, yaw, partialTick, poseStack, buffers, light);
    }
}
