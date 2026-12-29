package com.mafuyu404.moveslikemafuyu.motion;

import com.mafuyu404.moveslikemafuyu.compat.TacticalSprintCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;

public final class LocomotionDriver {
    private static final double DEFAULT_GRAVITY = 0.08;
    private static final float MAX_FRICTION = 0.65f;

    private static int ticksSinceLanding = 100;
    private static Vec3 jumpHorizontal;
    private static double tacticalPrediction = 1;
    private static final int BLOCKED_MEMORY_TICKS = 6;
    private static final double MIN_BLOCKED_SPEED = 0.08;
    private static final double BLOCKED_ALIGNMENT = 0.5;
    private static double blockedX;
    private static double blockedZ;
    private static int blockedTicks;

    private LocomotionDriver() {
    }

    public static boolean controls(Player player) {
        if (!player.isLocalPlayer() || player.isSpectator() || player.isPassenger() || player.getAbilities().flying) return false;
        if (player.isFallFlying() || player.isInWater() || player.isInLava() || player.isInFluidType() || player.onClimbable() || player.isSwimming()) return false;
        if (player.isSleeping() || player.hasPose(Pose.SLEEPING) || player.isAutoSpinAttack() || player.isInPowderSnow) return false;
        if (player.hasEffect(MobEffects.LEVITATION) || player.hasEffect(MobEffects.SLOW_FALLING)) return false;
        if (!player.level().hasChunkAt(player.blockPosition())) return false;
        return !player.onGround() || friction(player) <= MAX_FRICTION;
    }

    public static void travel(Player player, Vec3 input) {
        boolean ground = player.onGround();
        double[] wish = Locomotion.wish(input.x, input.z, player.getYRot(), topSpeed(player));
        Vec3 motion = player.getDeltaMovement();
        double[] next = Locomotion.step(motion.x, motion.z, wish[0], wish[1], ground, player.isVisuallyCrawling());
        next = restoreBlocked(next, wish);
        player.setDeltaMovement(next[0], motion.y, next[1]);
        player.move(MoverType.SELF, player.getDeltaMovement());
        rememberBlocked(player, next);
        Vec3 after = player.getDeltaMovement();
        double y = after.y;
        if (!player.isNoGravity()) y -= gravity(player);
        player.setDeltaMovement(after.x, y * 0.98, after.z);
        player.calculateEntityAnimation(false);
    }

    private static double[] restoreBlocked(double[] next, double[] wish) {
        if (blockedTicks <= 0) return next;
        blockedTicks--;
        double remembered = Math.hypot(blockedX, blockedZ);
        double wishSpeed = Math.hypot(wish[0], wish[1]);
        double now = Math.hypot(next[0], next[1]);
        if (wishSpeed < 1.0E-4 || remembered <= now) return next;
        double alignment = (blockedX * wish[0] + blockedZ * wish[1]) / (remembered * wishSpeed);
        if (alignment < BLOCKED_ALIGNMENT) {
            blockedTicks = 0;
            return next;
        }
        return new double[]{blockedX, blockedZ};
    }

    private static void rememberBlocked(Player player, double[] wanted) {
        if (!player.horizontalCollision) return;
        double speed = Math.hypot(wanted[0], wanted[1]);
        if (speed < MIN_BLOCKED_SPEED) return;
        if (blockedTicks <= 0 || speed >= Math.hypot(blockedX, blockedZ)) {
            blockedX = wanted[0];
            blockedZ = wanted[1];
        }
        blockedTicks = BLOCKED_MEMORY_TICKS;
    }

    public static double topSpeed(Player player) {
        double top = player.getAttributeValue(Attributes.MOVEMENT_SPEED) * Locomotion.SPEED_SCALE;
        if (player.isCrouching() && !player.isVisuallyCrawling()) top *= Locomotion.CROUCH_FIX;
        if (tacticalPrediction > 1 && player.isSprinting() && !TacticalSprintCompat.active(player)) top *= tacticalPrediction;
        return top;
    }

    public static void beforeJump(Player player) {
        jumpHorizontal = null;
        if (!controls(player) || Mantle.active()) return;
        Vec3 motion = player.getDeltaMovement();
        jumpHorizontal = new Vec3(motion.x, 0, motion.z);
    }

    public static void afterJump(Player player) {
        if (jumpHorizontal == null || !player.isLocalPlayer()) return;
        Vec3 before = jumpHorizontal;
        jumpHorizontal = null;
        double speed = before.horizontalDistance();
        Vec3 motion = player.getDeltaMovement();
        double up = motion.y > 0 ? motion.y * Locomotion.JUMP_POWER_SCALE : motion.y;
        boolean forward = player.zza > 0.1f;
        Vec3 direction;
        if (speed > 0.05) {
            direction = new Vec3(before.x / speed, 0, before.z / speed);
        } else if (forward) {
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0, look.z);
            direction = flat.lengthSqr() > 1.0E-6 ? flat.normalize() : Vec3.ZERO;
        } else {
            player.setDeltaMovement(before.x, up, before.z);
            return;
        }
        double next = Locomotion.jumpTakeoff(speed, forward, ticksSinceLanding);
        player.setDeltaMovement(direction.x * next, up, direction.z * next);
    }

    public static void tick(boolean onGround) {
        if (onGround && ticksSinceLanding < 100) ticksSinceLanding++;
    }

    public static void predictTactical(double multiplier) {
        tacticalPrediction = multiplier;
    }

    public static void landed() {
        ticksSinceLanding = 0;
    }

    private static double gravity(Player player) {
        AttributeInstance gravity = player.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        return gravity == null ? DEFAULT_GRAVITY : gravity.getValue();
    }

    private static float friction(Player player) {
        BlockPos below = BlockPos.containing(player.getX(), player.getBoundingBox().minY - 0.5000001, player.getZ());
        return player.level().getBlockState(below).getFriction(player.level(), below, player);
    }
}
