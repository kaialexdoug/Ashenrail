package com.ashenlight.ashenrail;

import com.ashenlight.ashenrail.traincarvariants.SteamLocomotive;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class NetworkPacket {
    private static final String PROTOCOL_VERSION = "13";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AshenRail.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    // The click of the reverser is the game's own lever click, played as low as the game can
    // play a sound (a lever in the world clicks at 0.5 to 0.6, and 0.5 is the lowest there is).
    private static final float REVERSER_PITCH = 0.5f;

    private static int nextPacketId() {
        return packetId++;
    }

    public static void register() {
        // the tracks, for the players' maps: from the server to a player's game
        CHANNEL.registerMessage(
                nextPacketId(),
                TrackMapMessage.class,
                TrackMapMessage::write,
                TrackMapMessage::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TrackMapLines.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                ReverseRequest.class,
                (message, buffer) -> {

                },
                buffer -> new ReverseRequest(),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        if (player != null && player.getVehicle() instanceof TrainCar trainCar) {
                            // (on a train that runs by its schedule, only the driver can)
                            if (trainCar.isDriver(player)) Autopilot.takeOver(trainCar);
                            else if (Autopilot.driving(trainCar.getGroupCars()) != null) return;
                            trainCar.toggleReversed();

                            // the reverser is a heavy lever: it goes over with a low click,
                            // heard by the rider and by anyone standing near
                            if (trainCar.isLocomotive()) {
                                trainCar.level().playSound(null, trainCar.getX(), trainCar.getY() + 1.0d, trainCar.getZ(),
                                        SoundEvents.LEVER_CLICK, SoundSource.NEUTRAL, 0.6f, REVERSER_PITCH);
                            }
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                LeverRequest.class,
                (message, buffer) -> buffer.writeByte(message.steps),
                buffer -> new LeverRequest(buffer.readByte()),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        // only the driver of a locomotive has a lever to move
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar && trainCar.isDriver(player)) {
                            Autopilot.takeOver(trainCar);
                            trainCar.setLever(trainCar.getLever() + message.steps);

                            // A locomotive with no switch has nothing else to tell its driver why
                            // the lever stays on neutral. (One with a switch says so at the switch.)
                            if (message.steps > 0 && trainCar.getLever() == 0 && !trainCar.hasPowerSwitch()
                                    && (trainCar.isDerailed() || !trainCar.hasPowerSupply())) {
                                player.displayClientMessage(trainCar.getNoPowerMessage(), true);
                            }
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                HornRequest.class,
                (message, buffer) -> buffer.writeBoolean(message.on),
                buffer -> new HornRequest(buffer.readBoolean()),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        // anyone riding a locomotive can sound its horn
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar) {
                            trainCar.blowHorn(player, message.on);
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                SteerRequest.class,
                (message, buffer) -> buffer.writeByte(message.steer),
                buffer -> new SteerRequest(buffer.readByte()),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        // only the driver of a locomotive steers
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar && trainCar.isDriver(player)) {
                            if (message.steer != 0) Autopilot.takeOver(trainCar);
                            trainCar.steer(player, message.steer);
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                PowerRequest.class,
                (message, buffer) -> {

                },
                buffer -> new PowerRequest(),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        // only the driver of a locomotive has its switch in reach
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar && trainCar.isDriver(player)) {
                            if (!trainCar.hasPowerSwitch()) {
                                player.displayClientMessage(Component.translatable("message.ashenrail.power.no_switch"), true);
                            } else if (trainCar.isDerailed() || (!trainCar.isPowered() && !trainCar.hasPowerSupply())) {
                                // nothing to switch it on with (an electric locomotive off live
                                // track), or off the track, where it has no power at all
                                player.displayClientMessage(trainCar.getNoPowerMessage(), true);
                            } else {
                                Autopilot.takeOver(trainCar);
                                trainCar.switchPower(!trainCar.isPowered());
                            }
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                LightRequest.class,
                LightRequest::write,
                LightRequest::read,
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        // anyone riding a train can reach the light switch of the car they are
                        // in, and can set the switches of all its cars
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar) {
                            if (message.wholeTrain) {
                                if (message.mode != null) trainCar.switchTrainInteriorLights(message.mode);
                            } else if (message.mode != null) {
                                trainCar.switchInteriorLights(message.mode);
                            } else {
                                // thrown over: off if the lamps are lit, on if they are not
                                trainCar.switchInteriorLights(trainCar.areInteriorLightsOn() ? LightMode.OFF : LightMode.ON);
                            }
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        // a few words in the middle of a player's screen: from the server to their game
        CHANNEL.registerMessage(
                nextPacketId(),
                NoticeMessage.class,
                NoticeMessage::write,
                NoticeMessage::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> NoticeHud.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                TrainMenuRequest.class,
                (message, buffer) -> {

                },
                buffer -> new TrainMenuRequest(),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        if (player != null && player.getVehicle() instanceof TrainCar trainCar) {
                            NetworkHooks.openScreen(player,
                                    new SimpleMenuProvider((id, inventory, opener) -> trainCar instanceof SteamLocomotive locomotive
                                            ? new SteamLocomotiveMenu(id, inventory, locomotive) : new TrainMenu(id, inventory, trainCar),
                                            trainCar.getTrainName().isEmpty() ? trainCar.getName() : Component.literal(trainCar.getTrainName())),
                                    buffer -> buffer.writeVarInt(trainCar.getId()));
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                DecoupleRequest.class,
                (message, buffer) -> buffer.writeBoolean(message.nose),
                buffer -> new DecoupleRequest(buffer.readBoolean()),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();

                        // anyone riding a car can uncouple it
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar && trainCar.decoupleEnd(message.nose)) {
                            player.displayClientMessage(Component.translatable("message.ashenrail.pole.decoupled"), true);
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        // where the train cars are, for the players' maps: from the server to a player's game
        CHANNEL.registerMessage(
                nextPacketId(),
                TrainMapMessage.class,
                TrainMapMessage::write,
                TrainMapMessage::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TrainMapBoxes.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        // the key that stops the train on the plates of a train assembler
        CHANNEL.registerMessage(
                nextPacketId(),
                ZoneStopRequest.class,
                (message, buffer) -> buffer.writeBoolean(message.held()),
                buffer -> new ZoneStopRequest(buffer.readBoolean()),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar && trainCar.isDriver(player)) {
                            trainCar.zoneStop().hold(player, message.held());
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        // the speed limit in a locomotive's menu, which only its driver can set
        CHANNEL.registerMessage(
                nextPacketId(),
                SpeedLimitRequest.class,
                (message, buffer) -> buffer.writeVarInt(message.kmh()),
                buffer -> new SpeedLimitRequest(buffer.readVarInt()),
                (message, context) -> {
                    context.get().enqueueWork(() -> {
                        ServerPlayer player = context.get().getSender();
                        if (player != null && player.getVehicle() instanceof TrainCar trainCar && trainCar.isDriver(player)) {
                            trainCar.limitTrainSpeed(message.kmh());
                        }
                    });
                    context.get().setPacketHandled(true);
                }
        );

        // something pressed in a train assembler's menu
        CHANNEL.registerMessage(
                nextPacketId(),
                AssemblerRequest.class,
                AssemblerRequest::write,
                AssemblerRequest::read,
                (message, context) -> {
                    context.get().enqueueWork(() -> message.handle(context.get().getSender()));
                    context.get().setPacketHandled(true);
                }
        );

        // the train on the plates of a train assembler, for whoever has its menu open
        CHANNEL.registerMessage(
                nextPacketId(),
                AssemblerLook.Message.class,
                AssemblerLook.Message::write,
                AssemblerLook.Message::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TrainAssemblerScreen.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        // the stations of a dimension, for the players' games
        CHANNEL.registerMessage(
                nextPacketId(),
                StationsMessage.class,
                StationsMessage::write,
                StationsMessage::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientStations.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        // the train assemblers, for the players' maps
        CHANNEL.registerMessage(
                nextPacketId(),
                AssemblersMessage.class,
                AssemblersMessage::write,
                AssemblersMessage::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MapMarks.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        // asks a player for the name of a new station
        CHANNEL.registerMessage(
                nextPacketId(),
                StationPrompt.class,
                StationPrompt::write,
                StationPrompt::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientStations.prompt(message)));
                    context.get().setPacketHandled(true);
                }
        );

        // what a train's driver does with its schedule, and how the train is doing with it
        CHANNEL.registerMessage(
                nextPacketId(),
                ScheduleRequest.class,
                ScheduleRequest::write,
                ScheduleRequest::read,
                (message, context) -> {
                    context.get().enqueueWork(() -> message.handle(context.get().getSender()));
                    context.get().setPacketHandled(true);
                }
        );

        CHANNEL.registerMessage(
                nextPacketId(),
                ScheduleMessage.class,
                ScheduleMessage::write,
                ScheduleMessage::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ScheduleScreen.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        // the schedule of another train, for a driver who takes routes from it
        CHANNEL.registerMessage(
                nextPacketId(),
                TrainRoutesMessage.class,
                TrainRoutesMessage::write,
                TrainRoutesMessage::read,
                (message, context) -> {
                    context.get().enqueueWork(() ->
                            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ImportScreen.receive(message)));
                    context.get().setPacketHandled(true);
                }
        );

        // a station that a player has named, changed, or knocked off its track
        CHANNEL.registerMessage(
                nextPacketId(),
                StationRequest.class,
                StationRequest::write,
                StationRequest::read,
                (message, context) -> {
                    context.get().enqueueWork(() -> message.handle(context.get().getSender()));
                    context.get().setPacketHandled(true);
                }
        );
    }
}
