package com.mafuyu404.moveslikemafuyu.event;

import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class SlideMomentum {
    private static final UUID TACTICAL_SPRINT_MODIFIER = UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890");

    private static final int FULL_RUN_UP_TICKS = 40;
    private static final int RUN_UP_LOSS_PER_IDLE_TICK = 4;
    private static final double RUNNING_SPEED_THRESHOLD = 0.15;

    private static final double MIN_DISTANCE = 3.0;
    private static final double MAX_SPRINT_DISTANCE = 7.0;
    private static final double MAX_TACTICAL_DISTANCE = 10.0;

    private static final double SPRINT_START_SPEED_MIN = 0.34;
    private static final double SPRINT_START_SPEED_MAX = 0.44;
    private static final double TACTICAL_START_SPEED_MIN = 0.42;
    private static final double TACTICAL_START_SPEED_MAX = 0.58;
    private static final double END_SPEED = 0.10;

    private static final double GRAVITY = 0.08;
    private static final double AIR_DRAG = 0.98;

    private static int runUpTicks;
    private static boolean active;
    private static Vec3 direction = Vec3.ZERO;
    private static double startSpeed;
    private static int totalTicks;
    private static int elapsedTicks;

    private SlideMomentum() {
    }

    public static void trackRunUp(Player player) {
        boolean running = player.isSprinting() && horizontalSpeed(player) > RUNNING_SPEED_THRESHOLD;
        runUpTicks = running
                ? Math.min(FULL_RUN_UP_TICKS, runUpTicks + 1)
                : Math.max(0, runUpTicks - RUN_UP_LOSS_PER_IDLE_TICK);
    }

    public static void begin(Player player, Vec3 lookDirection) {
        double charge = runUpTicks / (double) FULL_RUN_UP_TICKS;
        boolean tactical = isTacticalSprinting(player);
        double distance = lerp(charge, MIN_DISTANCE, tactical ? MAX_TACTICAL_DISTANCE : MAX_SPRINT_DISTANCE);
        startSpeed = tactical
                ? lerp(charge, TACTICAL_START_SPEED_MIN, TACTICAL_START_SPEED_MAX)
                : lerp(charge, SPRINT_START_SPEED_MIN, SPRINT_START_SPEED_MAX);
        totalTicks = Math.max(2, (int) Math.round(2 * distance / (startSpeed + END_SPEED)));
        elapsedTicks = 0;
        direction = slideDirection(player, lookDirection);
        runUpTicks = 0;
        active = true;
    }

    public static void end(Player player) {
        if (!active) return;
        active = false;
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(direction.x * END_SPEED, motion.y, direction.z * END_SPEED);
        runUpTicks = 0;
    }

    public static boolean controls(Player player) {
        return active && player.isLocalPlayer() && player.getTags().contains("slide") && !player.isSpectator();
    }

    public static boolean finished() {
        return elapsedTicks >= totalTicks;
    }

    public static void travel(Player player) {
        double speed = speedAt(elapsedTicks);
        Vec3 step = new Vec3(direction.x * speed, player.getDeltaMovement().y, direction.z * speed);
        player.setDeltaMovement(step);
        player.move(MoverType.SELF, step);
        Vec3 after = player.getDeltaMovement();
        double gravity = player.isNoGravity() ? 0 : GRAVITY;
        player.setDeltaMovement(after.x, (after.y - gravity) * AIR_DRAG, after.z);
        elapsedTicks = player.horizontalCollision ? totalTicks : elapsedTicks + 1;
    }

    static double speedAt(int tick) {
        double progress = Math.min(1.0, tick / (double) (totalTicks - 1));
        return lerp(progress, startSpeed, END_SPEED);
    }

    private static boolean isTacticalSprinting(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.getModifier(TACTICAL_SPRINT_MODIFIER) != null;
    }

    private static Vec3 slideDirection(Player player, Vec3 lookDirection) {
        Vec3 motion = player.getDeltaMovement();
        Vec3 horizontal = new Vec3(motion.x, 0, motion.z);
        if (horizontal.lengthSqr() > 0.0025) return horizontal.normalize();
        return lookDirection;
    }

    private static double horizontalSpeed(Player player) {
        Vec3 motion = player.getDeltaMovement();
        return Math.sqrt(motion.x * motion.x + motion.z * motion.z);
    }

    private static double lerp(double t, double from, double to) {
        return from + (to - from) * t;
    }
}
