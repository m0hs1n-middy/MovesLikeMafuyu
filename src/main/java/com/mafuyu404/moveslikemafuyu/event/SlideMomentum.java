package com.mafuyu404.moveslikemafuyu.event;

import com.mafuyu404.moveslikemafuyu.motion.Locomotion;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public final class SlideMomentum {
    private static final UUID TACTICAL_SPRINT_MODIFIER = UUID.fromString("a1b2c3d4-e5f6-7890-abcd-ef1234567890");

    private static final int FULL_RUN_UP_TICKS = 30;
    private static final int RUN_UP_LOSS_PER_IDLE_TICK = 4;
    private static final double RUNNING_SPEED_THRESHOLD = 0.15;
    private static final double STEER_DEGREES_PER_TICK = 1.6;

    private static final double GRAVITY = 0.08;
    private static final double AIR_DRAG = 0.98;

    private static int runUpTicks;
    private static boolean active;
    private static Vec3 direction = Vec3.ZERO;
    private static double speed;
    private static double endSpeed;
    private static double lastY;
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
        double entry = horizontalSpeed(player);
        double charge = runUpTicks / (double) FULL_RUN_UP_TICKS;
        speed = Locomotion.slideStart(entry, charge, isTacticalSprinting(player));
        endSpeed = Locomotion.slideEnd(entry);
        direction = slideDirection(player, lookDirection);
        lastY = player.getY();
        elapsedTicks = 0;
        runUpTicks = 0;
        active = true;
    }

    public static void end(Player player) {
        if (!active) return;
        active = false;
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(direction.x * speed, motion.y, direction.z * speed);
        runUpTicks = 0;
    }

    public static boolean controls(Player player) {
        return active && player.isLocalPlayer() && player.getTags().contains("slide") && !player.isSpectator();
    }

    public static boolean finished() {
        return elapsedTicks >= Locomotion.SLIDE_MAX_TICKS || speed <= endSpeed;
    }

    public static int elapsed() {
        return elapsedTicks;
    }

    public static void travel(Player player) {
        steer(player);
        Vec3 step = new Vec3(direction.x * speed, player.getDeltaMovement().y, direction.z * speed);
        player.setDeltaMovement(step);
        player.move(MoverType.SELF, step);
        Vec3 after = player.getDeltaMovement();
        double gravity = player.isNoGravity() ? 0 : GRAVITY;
        player.setDeltaMovement(after.x, (after.y - gravity) * AIR_DRAG, after.z);
        double dy = player.getY() - lastY;
        lastY = player.getY();
        if (player.horizontalCollision) {
            speed = Math.min(speed, endSpeed);
            elapsedTicks = Locomotion.SLIDE_MAX_TICKS;
            return;
        }
        speed = Locomotion.slideStep(speed, dy, player.onGround());
        elapsedTicks++;
    }

    private static void steer(Player player) {
        if (player.zza <= 0.1f) return;
        Vec3 look = player.getLookAngle();
        if (look.x * look.x + look.z * look.z < 1.0E-6) return;
        double current = Math.atan2(direction.z, direction.x);
        double wanted = Math.atan2(look.z, look.x);
        double diff = Math.atan2(Math.sin(wanted - current), Math.cos(wanted - current));
        double limit = Math.toRadians(STEER_DEGREES_PER_TICK);
        double angle = current + Math.max(-limit, Math.min(limit, diff));
        direction = new Vec3(Math.cos(angle), 0, Math.sin(angle));
    }

    private static boolean isTacticalSprinting(Player player) {
        AttributeInstance attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return attribute != null && attribute.getModifier(TACTICAL_SPRINT_MODIFIER) != null;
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
}
