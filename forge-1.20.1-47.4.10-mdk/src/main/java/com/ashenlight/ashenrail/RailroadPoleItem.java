package com.ashenlight.ashenrail;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

// The railroad pole: a wooden pole with an iron hook, for uncoupling cars from the ground, and
// for turning them around.
//
//   - right-click a car: it is picked out (a blue outline), and the player does not get on
//   - right-click a second car: if the two are coupled to each other, that one coupling is let
//     go (the outlines turn green for a moment); if they are not, nothing happens (they turn
//     red for a moment)
//   - right-click the picked car again: it is no longer picked
//   - crouch and right-click a car: it is turned around where it is, and faces the other way.
//     It stays coupled (see "being turned around" in TrainCar). What is picked stays picked.
//
// Which car is picked is kept on the pole itself, like the track item's selected track, and
// only while the pole is in hand. Cars that were uncoupled stay apart for as long as they
// stand against each other, and couple again when one has moved off and come back (see the
// released couplers in TrainCar).
public class RailroadPoleItem extends Item {
    private static final String PICKED = "PoleCar";
    private static final String PICKED_DIMENSION = "PoleDimension";
    private static final String SHOWN_ONE = "PoleShownOne";
    private static final String SHOWN_OTHER = "PoleShownOther";
    private static final String SHOWN_DONE = "PoleShownDone";
    private static final String SHOWN_UNTIL = "PoleShownUntil";

    // how long the green or red outlines stay after the second click, in ticks
    private static final int SHOWN_FOR = 25;

    // the colours of the outlines
    public static final int BLUE = 0x4C8DFF;
    public static final int GREEN = 0x55FF6A;
    public static final int RED = 0xFF4A4A;

    // in the hand it hits as a stone hoe does: 1 damage, 2 hits a second (a bare hand does
    // 1 damage at 4 a second)
    private final Multimap<Attribute, AttributeModifier> inHand = ImmutableMultimap.<Attribute, AttributeModifier>builder()
            .put(Attributes.ATTACK_DAMAGE, new AttributeModifier(BASE_ATTACK_DAMAGE_UUID, "Tool modifier", 0.0d, AttributeModifier.Operation.ADDITION))
            .put(Attributes.ATTACK_SPEED, new AttributeModifier(BASE_ATTACK_SPEED_UUID, "Tool modifier", -2.0d, AttributeModifier.Operation.ADDITION))
            .build();

    public RailroadPoleItem(Properties properties) {
        super(properties);
    }

    @Override
    public Multimap<Attribute, AttributeModifier> getDefaultAttributeModifiers(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? this.inHand : super.getDefaultAttributeModifiers(slot);
    }

    // a car and the colour its outline is drawn in
    public record Outline(TrainCar car, int color) {}

    // the outlines a pole in hand asks for: the picked car in blue, or the two cars of the
    // last try in green or red
    public static List<Outline> outlines(ItemStack stack, Level level) {
        List<Outline> outlines = new ArrayList<>(2);
        CompoundTag tag = stack.getTag();
        if (!(stack.getItem() instanceof RailroadPoleItem) || tag == null) return outlines;
        if (!level.dimension().location().toString().equals(tag.getString(PICKED_DIMENSION))) return outlines;

        if (tag.contains(SHOWN_UNTIL) && level.getGameTime() < tag.getLong(SHOWN_UNTIL)) {
            int color = tag.getBoolean(SHOWN_DONE) ? GREEN : RED;
            if (level.getEntity(tag.getInt(SHOWN_ONE)) instanceof TrainCar car) outlines.add(new Outline(car, color));
            if (level.getEntity(tag.getInt(SHOWN_OTHER)) instanceof TrainCar car) outlines.add(new Outline(car, color));
        } else if (tag.contains(PICKED)) {
            if (level.getEntity(tag.getInt(PICKED)) instanceof TrainCar car) outlines.add(new Outline(car, BLUE));
        }
        return outlines;
    }

    // the car this pole has picked out, if it is still there
    private static TrainCar picked(ItemStack stack, Level level) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(PICKED)) return null;
        if (!level.dimension().location().toString().equals(tag.getString(PICKED_DIMENSION))) return null;

        return level.getEntity(tag.getInt(PICKED)) instanceof TrainCar car && !car.isRemoved() ? car : null;
    }

    private static void tidy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;

        if (!tag.contains(PICKED) && !tag.contains(SHOWN_UNTIL)) tag.remove(PICKED_DIMENSION);
        if (tag.isEmpty()) stack.setTag(null);
    }

    private static void forget(ItemStack stack, boolean pickedCar, boolean shown) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;

        if (pickedCar) tag.remove(PICKED);
        if (shown) {
            tag.remove(SHOWN_ONE);
            tag.remove(SHOWN_OTHER);
            tag.remove(SHOWN_DONE);
            tag.remove(SHOWN_UNTIL);
        }
        tidy(stack);
    }

    private static void tell(Player player, String message) {
        player.displayClientMessage(Component.translatable("message.ashenrail.pole." + message), true);
    }

    // server: a car was right-clicked with the pole (see TrainCar.pole)
    public static void click(ItemStack stack, Player player, TrainCar car) {
        Level level = car.level();
        TrainCar first = picked(stack, level);

        if (first == car) {
            forget(stack, true, true);
            tell(player, "cleared");
            return;
        }

        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(PICKED_DIMENSION, level.dimension().location().toString());

        if (first == null) {
            forget(stack, false, true);
            stack.getOrCreateTag().putInt(PICKED, car.getId());
            stack.getOrCreateTag().putString(PICKED_DIMENSION, level.dimension().location().toString());
            tell(player, "picked");
            return;
        }

        boolean done = first.decoupleFrom(car);

        tag.remove(PICKED);
        tag.putInt(SHOWN_ONE, first.getId());
        tag.putInt(SHOWN_OTHER, car.getId());
        tag.putBoolean(SHOWN_DONE, done);
        tag.putLong(SHOWN_UNTIL, level.getGameTime() + SHOWN_FOR);

        if (done) {
            // the pin lifting out of the knuckles
            Vec3 between = first.position().add(car.position()).scale(0.5d);
            level.playSound(null, between.x, between.y + 0.6d, between.z,
                    SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.NEUTRAL, 0.6f, 0.8f);
        }
        tell(player, done ? "decoupled" : "not_coupled");
    }

    // server: a car was right-clicked with the pole by someone who is crouching (see TrainCar.pole)
    public static void turn(Player player, TrainCar car) {
        if (!car.isNewTurnClick()) return;

        boolean done = car.turnAround();
        if (done) {
            car.level().playSound(null, car.getX(), car.getY() + 0.6d, car.getZ(),
                    SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.NEUTRAL, 0.6f, 0.7f);
        }
        tell(player, done ? "turned" : "derailed");
    }

    // what is kept on the pole changes while it is held: that is not a different pole, and
    // the hand does not bob as if another item had been taken out
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    // a pick only lasts while the pole is in hand, and the green or red outlines a moment
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slot, isSelected);

        CompoundTag tag = stack.getTag();
        if (level.isClientSide || tag == null) return;

        boolean inHand = isSelected || (entity instanceof LivingEntity living && living.getOffhandItem() == stack);
        if (!inHand) {
            forget(stack, true, true);
            return;
        }

        if (tag.contains(SHOWN_UNTIL) && level.getGameTime() >= tag.getLong(SHOWN_UNTIL)) {
            forget(stack, false, true);
        } else if (tag.contains(PICKED) && picked(stack, level) == null) {
            // the picked car was taken off the track, or is out of sight
            forget(stack, true, false);
        }
    }
}
