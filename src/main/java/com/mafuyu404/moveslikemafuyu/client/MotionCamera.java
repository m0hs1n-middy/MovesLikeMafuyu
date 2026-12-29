package com.mafuyu404.moveslikemafuyu.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class MotionCamera {
    private static final double SPRING = 170;
    private static final double DAMPING = 18;
    private static final double STEP_FOLLOW = 14;
    private static final double STEP_RELEASE = 30;
    private static final double MAX_STEP = 0.6;
    private static final int STEP_TICKS = 8;
    private static final float SLIDE_ROLL = 3.2f;
    private static final float MANTLE_ROLL = -2.0f;
    private static final float STRAFE_ROLL = 1.5f;
    private static final double STRAFE_ROLL_SPEED = 0.25;
    private static final double EYE_DOWN = 20;
    private static final double EYE_UP = 14;
    private static final double SLIDE_FOV = 1.06;
    private static final double MANTLE_FOV = 1.02;
    private static final double DIVE_FOV = 1.05;

    private static double stepLag;
    private static double smoothFeet = Double.NaN;
    private static int stepTicks;
    private static double dip;
    private static double dipVelocity;
    private static float roll;
    private static float rollTarget;
    private static double fov = 1;
    private static double fovTarget = 1;
    private static long lastNanos;
    private static double lastY = Double.NaN;
    private static boolean lastGround;
    private static double eye = Double.NaN;
    private static double eyeVelocity;

    private MotionCamera() {
    }

    public static void tick(LocalPlayer player, boolean sliding, boolean mantling, boolean diving) {
        double y = player.getY();
        boolean ground = player.onGround();
        if (!ground || mantling) {
            stepTicks = 0;
        } else if (stepTicks > 0) {
            stepTicks--;
        }
        if (!Double.isNaN(lastY) && lastGround && ground && !mantling) {
            double dy = y - lastY;
            if (dy > 0.2 && dy < 0.66) stepTicks = STEP_TICKS;
        }
        lastY = y;
        lastGround = ground;
        if (sliding) {
            rollTarget = SLIDE_ROLL * slideSide(player);
            fovTarget = SLIDE_FOV;
        } else if (mantling) {
            rollTarget = MANTLE_ROLL;
            fovTarget = MANTLE_FOV;
        } else if (diving) {
            rollTarget = 0;
            fovTarget = DIVE_FOV;
        } else {
            rollTarget = ground ? (float) (-Math.max(-1, Math.min(1, lateral(player) / STRAFE_ROLL_SPEED)) * STRAFE_ROLL) : 0;
            fovTarget = 1;
        }
    }

    public static void land(double verticalSpeed, boolean heavy) {
        double impulse = Math.min(heavy ? 3.4 : 2.4, -verticalSpeed * 2.6);
        if (impulse > 0.3) dipVelocity += impulse;
    }

    public static void takeoff() {
        dipVelocity += 0.3;
    }

    public static void mantle() {
        dipVelocity += 0.6;
    }

    public static void slideCancel() {
        dipVelocity -= 0.35;
    }

    public static double frameOffset(double cameraY, double vanillaEye, double targetEye) {
        long now = System.nanoTime();
        double dt = lastNanos == 0 ? 0 : Math.min(0.05, (now - lastNanos) / 1.0E9);
        lastNanos = now;
        if (Double.isNaN(eye) || Math.abs(targetEye - eye) > 2.5) {
            eye = vanillaEye;
            eyeVelocity = 0;
        }
        double omega = targetEye < eye ? EYE_DOWN : EYE_UP;
        eyeVelocity += (omega * omega * (targetEye - eye) - 2 * omega * eyeVelocity) * dt;
        eye += eyeVelocity * dt;
        double feet = cameraY - vanillaEye;
        if (Double.isNaN(smoothFeet) || Math.abs(feet - smoothFeet) > 1.5) smoothFeet = feet;
        if (stepTicks > 0) {
            stepLag = Math.max(0, feet - smoothFeet) * Math.exp(-dt * STEP_FOLLOW);
        } else {
            stepLag *= Math.exp(-dt * STEP_RELEASE);
        }
        stepLag = Math.min(MAX_STEP, stepLag);
        if (stepLag < 1.0E-4) stepLag = 0;
        smoothFeet = feet - stepLag;
        dipVelocity += (-SPRING * dip - DAMPING * dipVelocity) * dt;
        dip += dipVelocity * dt;
        if (Math.abs(dip) < 1.0E-4 && Math.abs(dipVelocity) < 1.0E-3) {
            dip = 0;
            dipVelocity = 0;
        }
        roll += (rollTarget - roll) * (float) (1 - Math.exp(-dt * 9));
        fov += (fovTarget - fov) * (1 - Math.exp(-dt * 8));
        return stepLag + Math.max(-0.3, Math.min(0.3, dip)) + (vanillaEye - eye);
    }

    public static float roll() {
        return roll;
    }

    public static double fov() {
        return fov;
    }

    private static double lateral(LocalPlayer player) {
        double yaw = Math.toRadians(player.getYRot());
        Vec3 motion = player.getDeltaMovement();
        return motion.x * Math.cos(yaw) + motion.z * Math.sin(yaw);
    }

    private static float slideSide(LocalPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 motion = player.getDeltaMovement();
        return look.z * motion.x - look.x * motion.z >= 0 ? 1 : -1;
    }
}
