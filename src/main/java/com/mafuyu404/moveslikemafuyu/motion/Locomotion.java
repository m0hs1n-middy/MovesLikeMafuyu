package com.mafuyu404.moveslikemafuyu.motion;

public final class Locomotion {
    public static final double SPEED_SCALE = 2.7;
    public static final double STRAFE = 1.0;
    public static final double BACK = 0.82;
    public static final double CROUCH_FIX = 0.45 / 0.3;

    static final double GROUND_ACCEL = 0.5;
    static final double GROUND_ACCEL_MIN = 0.012;
    static final double GROUND_OVERSPEED = 0.10;
    static final double CRAWL_OVERSPEED = 0.25;
    static final double GROUND_TURN = 0.6;
    static final double GROUND_STOP = 0.5;
    static final double AIR_ACCEL = 0.08;
    static final double AIR_OVERSPEED = 0.025;
    static final double AIR_TURN = 0.10;
    static final double AIR_DRAG = 0.99;
    static final double REST = 0.004;
    public static final double GROUND_CAP = 0.65;
    public static final double AIR_CAP = 0.72;

    public static final double SLIDE_MIN_START = 0.30;
    public static final double SLIDE_MAX_START = 0.62;
    public static final double SLIDE_END = 0.15;
    public static final int SLIDE_MAX_TICKS = 40;
    public static final int SLIDE_RAMP_TICKS = 3;
    public static final double SLIDE_RAMP = 0.55;

    public static final double HEAVY_LANDING_VY = -0.75;
    public static final double HEAVY_LANDING_KEEP = 0.6;
    public static final int QUICK_HOP_TICKS = 4;
    public static final double FORWARD_JUMP_BOOST = 0.09;
    public static final double JUMP_POWER_SCALE = 0.48 / 0.42;
    public static final double QUICK_HOP_KEEP = 0.9;

    private Locomotion() {
    }

    public static double[] wish(double strafe, double forward, double yawDegrees, double topSpeed) {
        double length = Math.sqrt(strafe * strafe + forward * forward);
        if (length < 1.0E-4 || topSpeed <= 0) return new double[]{0, 0};
        double ux = strafe / length;
        double uz = forward / length;
        double sx = ux * STRAFE;
        double sz = uz * (uz < 0 ? BACK : 1.0);
        double speed = topSpeed * Math.min(1.0, length) * Math.sqrt(sx * sx + sz * sz);
        double yaw = Math.toRadians(yawDegrees);
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double wx = ux * cos - uz * sin;
        double wz = uz * cos + ux * sin;
        return new double[]{wx * speed, wz * speed};
    }

    public static double[] step(double vx, double vz, double wx, double wz, boolean ground, boolean crawling) {
        double wishSpeed = Math.hypot(wx, wz);
        if (wishSpeed < 1.0E-4) {
            double keep = ground ? 1 - GROUND_STOP : AIR_DRAG;
            vx *= keep;
            vz *= keep;
            if (ground && Math.hypot(vx, vz) < REST) return new double[]{0, 0};
            return new double[]{vx, vz};
        }
        double dx = wx / wishSpeed;
        double dz = wz / wishSpeed;
        double along = vx * dx + vz * dz;
        double px = vx - along * dx;
        double pz = vz - along * dz;
        double turn = ground ? GROUND_TURN : AIR_TURN;
        px *= 1 - turn;
        pz *= 1 - turn;
        if (along < wishSpeed) {
            double gain = (wishSpeed - along) * (ground ? GROUND_ACCEL : AIR_ACCEL);
            if (ground) gain = Math.max(gain, Math.min(GROUND_ACCEL_MIN, wishSpeed - along));
            along += gain;
        } else {
            double bleed = ground ? (crawling ? CRAWL_OVERSPEED : GROUND_OVERSPEED) : AIR_OVERSPEED;
            along += (wishSpeed - along) * bleed;
        }
        return cap(along * dx + px, along * dz + pz, ground ? GROUND_CAP : AIR_CAP);
    }

    public static double[] cap(double x, double z, double max) {
        double speed = Math.hypot(x, z);
        if (speed <= max) return new double[]{x, z};
        return new double[]{x / speed * max, z / speed * max};
    }

    public static double slideStart(double entrySpeed, double charge, boolean tactical) {
        double boost = 0.03 + (tactical ? 0.09 : 0.07) * Math.max(0, Math.min(1, charge));
        return Math.max(SLIDE_MIN_START, Math.min(SLIDE_MAX_START, entrySpeed + boost));
    }

    public static double slideEnd(double entrySpeed) {
        return Math.max(SLIDE_END, entrySpeed * 0.6);
    }

    public static double jumpTakeoff(double speed, boolean forward, int ticksSinceLanding) {
        if (ticksSinceLanding < QUICK_HOP_TICKS) return speed * QUICK_HOP_KEEP;
        return forward ? speed + FORWARD_JUMP_BOOST : speed;
    }

    public static double slideRamp(double speed, double target) {
        return speed + (target - speed) * SLIDE_RAMP;
    }

    public static double slideStep(double speed, double dy, boolean ground) {
        if (!ground) return speed * 0.995;
        speed -= 0.006 + speed * 0.05;
        if (dy < -0.05) speed += Math.min(0.035, -dy * 0.15);
        else if (dy > 0.05) speed -= 0.03;
        return Math.max(0, speed);
    }

    public static int mantleTicks(double rise, boolean sprinting) {
        double ticks = (2.5 + 2.8 * rise) * (sprinting ? 0.85 : 1.0);
        return (int) Math.max(4, Math.min(12, Math.round(ticks)));
    }

    public static double mantleRise(double progress) {
        double t = Math.min(1, progress / 0.6);
        return 1 - (1 - t) * (1 - t);
    }

    public static double mantleForward(double progress) {
        double t = Math.max(0, Math.min(1, (progress - 0.45) / 0.55));
        return t * t * (3 - 2 * t);
    }

    public static double mantleExit(double entrySpeed, boolean vault, boolean sprinting) {
        if (vault) return Math.max(entrySpeed * 0.95, 0.2);
        return Math.max(entrySpeed * 0.8, sprinting ? 0.22 : 0.12);
    }

    public static double diveSpeed(double entrySpeed) {
        return Math.max(0.3, Math.min(0.6, entrySpeed * 1.05 + 0.06));
    }
}
