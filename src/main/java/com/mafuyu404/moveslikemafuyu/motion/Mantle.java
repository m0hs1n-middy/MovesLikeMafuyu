package com.mafuyu404.moveslikemafuyu.motion;

import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Mantle {
    private static final double GROUND_RISE = 2.3;
    private static final double AIR_RISE = 1.2;
    private static final double GROUND_MIN_RISE = 1.2;
    private static final double AIR_MIN_RISE = 0.6;
    private static final double AIR_MAX_RISING_SPEED = 0.15;
    private static final double SCAN_STEP = 0.05;
    private static final double NEAR = 0.3;
    private static final double REACH = 0.75;
    private static final double VAULT_REACH = 1.25;
    private static final double CLEARANCE = 0.02;
    private static final double FLOOR_PROBE = 0.12;
    private static final int COOLDOWN_TICKS = 5;
    private static final int OVERTIME_TICKS = 3;

    private static boolean active;
    private static boolean vault;
    private static Vec3 direction = Vec3.ZERO;
    private static Vec3 start = Vec3.ZERO;
    private static double rise;
    private static double forward;
    private static double exitSpeed;
    private static int tick;
    private static int total;
    private static int cooldown;

    private Mantle() {
    }

    public static boolean active() {
        return active;
    }

    public static boolean vaulting() {
        return active && vault;
    }

    public static boolean controls(Player player) {
        return active && player.isLocalPlayer();
    }

    public static void tickCooldown() {
        if (cooldown > 0) cooldown--;
    }

    public static boolean tryStart(Player player, boolean airborne) {
        if (active || cooldown > 0 || !allowed(player) || player.zza <= 0.1f) return false;
        if (airborne && player.getDeltaMovement().y > AIR_MAX_RISING_SPEED) return false;
        Vec3 look = player.getLookAngle();
        Vec3 facing = new Vec3(look.x, 0, look.z);
        if (facing.lengthSqr() < 1.0E-6) return false;
        facing = facing.normalize();
        double[] plan = plan(player, facing, airborne ? AIR_RISE : GROUND_RISE, airborne ? AIR_MIN_RISE : GROUND_MIN_RISE);
        if (plan == null) return false;
        Vec3 motion = player.getDeltaMovement();
        direction = facing;
        start = player.position();
        rise = plan[0];
        forward = plan[1];
        vault = plan[2] > 0;
        tick = 0;
        total = Locomotion.mantleTicks(rise, player.isSprinting());
        exitSpeed = Locomotion.mantleExit(Math.hypot(motion.x, motion.z), vault, player.isSprinting());
        player.fallDistance = 0;
        active = true;
        return true;
    }

    public static void travel(Player player) {
        if (!allowed(player)) {
            finish(player);
            return;
        }
        tick++;
        double progress = Math.min(1, tick / (double) total);
        Vec3 position = player.position();
        double doneY = position.y - start.y;
        double doneForward = (position.x - start.x) * direction.x + (position.z - start.z) * direction.z;
        double moveForward = Math.max(0, forward * Locomotion.mantleForward(progress) - doneForward);
        double moveUp = Math.max(0, rise * Locomotion.mantleRise(progress) - doneY);
        Vec3 step = new Vec3(direction.x * moveForward, moveUp, direction.z * moveForward);
        player.setDeltaMovement(step);
        player.move(MoverType.SELF, step);
        player.fallDistance = 0;
        player.calculateEntityAnimation(false);
        Vec3 after = player.position();
        double reached = (after.x - start.x) * direction.x + (after.z - start.z) * direction.z;
        if (tick >= total + OVERTIME_TICKS || (tick >= total && reached >= forward - 0.05)) finish(player);
    }

    private static void finish(Player player) {
        active = false;
        cooldown = COOLDOWN_TICKS;
        player.setDeltaMovement(direction.x * exitSpeed, 0, direction.z * exitSpeed);
    }

    private static boolean allowed(Player player) {
        if (!player.isLocalPlayer() || player.isSpectator() || player.isPassenger() || player.getAbilities().flying || !player.isAlive()) return false;
        if (player.isInWater() || player.isInLava() || player.onClimbable() || player.isSleeping() || player.hasPose(Pose.SLEEPING)) return false;
        if (player.isVisuallyCrawling() || player.isFallFlying() || player.getTags().contains("slide")) return false;
        return player.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.02;
    }

    private static double[] plan(Player player, Vec3 facing, double maxRise, double minRise) {
        AABB box = player.getBoundingBox();
        boolean wall = false;
        for (double y = 0; y <= maxRise + 1.0E-6; y += SCAN_STEP) {
            AABB raised = box.move(0, y, 0);
            if (y > 0 && !free(player, raised)) return null;
            boolean blocked = !free(player, raised.move(facing.x * NEAR, 0, facing.z * NEAR))
                    || !free(player, raised.move(facing.x * REACH, 0, facing.z * REACH));
            if (blocked) {
                wall = true;
                continue;
            }
            if (!wall || y < minRise) return null;
            double lift = y + CLEARANCE;
            AABB landing = box.move(facing.x * REACH, lift, facing.z * REACH);
            if (!free(player, landing)) return null;
            if (!free(player, landing.move(0, -FLOOR_PROBE, 0))) return new double[]{lift, REACH, 0};
            if (free(player, box.move(facing.x * VAULT_REACH, lift, facing.z * VAULT_REACH))) return new double[]{lift, VAULT_REACH, 1};
            return null;
        }
        return null;
    }

    private static boolean free(Player player, AABB box) {
        return player.level().noCollision(player, box);
    }
}
