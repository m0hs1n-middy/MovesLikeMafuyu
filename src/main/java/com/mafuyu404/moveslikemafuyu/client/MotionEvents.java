package com.mafuyu404.moveslikemafuyu.client;

import com.mafuyu404.moveslikemafuyu.Config;
import com.mafuyu404.moveslikemafuyu.MovesLikeMafuyu;
import com.mafuyu404.moveslikemafuyu.compat.TacticalSprintCompat;
import com.mafuyu404.moveslikemafuyu.event.SlideEvent;
import com.mafuyu404.moveslikemafuyu.mixin.LivingEntityInvoker;
import com.mafuyu404.moveslikemafuyu.motion.Locomotion;
import com.mafuyu404.moveslikemafuyu.motion.LocomotionDriver;
import com.mafuyu404.moveslikemafuyu.motion.Mantle;
import com.mafuyu404.moveslikemafuyu.util.KeyInputHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = MovesLikeMafuyu.MODID, value = Dist.CLIENT)
public final class MotionEvents {
    private static final String TACZ_CRAWL_KEY = "key.tacz.crawl.desc";
    private static final int SLIDE_QUEUE_TICKS = 8;
    private static final int DIVE_COOLDOWN_TICKS = 20;
    private static final double DIVE_LIFT = 0.34;
    private static final double MIN_DIVE_SPEED = 0.22;
    private static final double MIN_QUEUE_SPEED = 0.2;
    private static final int JUMP_BUFFER_TICKS = 3;
    private static final int COYOTE_TICKS = 2;
    private static final long TACTICAL_DOUBLE_TAP_MS = 300;
    private static final int TACTICAL_PREDICT_TICKS = 10;

    private static boolean wasOnGround = true;
    private static double airVerticalSpeed;
    private static int slideQueue;
    private static int diveCooldown;
    private static boolean diving;
    private static KeyMapping crawlKey;
    private static boolean crawlKeySearched;
    private static int jumpBuffer;
    private static int coyote;
    private static boolean sprintWasDown;
    private static long lastSprintPress;
    private static int tacticalPredict;

    private MotionEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof LocalPlayer player)) return;
        if (player.isSpectator()) {
            wasOnGround = true;
            return;
        }
        Mantle.tickCooldown();
        if (diveCooldown > 0) diveCooldown--;
        if (slideQueue > 0) slideQueue--;
        if (jumpBuffer > 0) jumpBuffer--;
        if (coyote > 0) coyote--;
        boolean ground = player.onGround();
        boolean sliding = player.getTags().contains("slide");
        if (ground && !wasOnGround) landed(player, sliding);
        if (!ground) {
            double vy = player.getDeltaMovement().y;
            if (wasOnGround && vy <= 0.05 && !sliding && !Mantle.active()) coyote = COYOTE_TICKS;
            if (wasOnGround && vy > 0.3 && !Mantle.active()) MotionCamera.takeoff();
            airVerticalSpeed = vy;
            if (Minecraft.getInstance().options.keyJump.isDown() && !sliding && Mantle.tryStart(player, true)) mantleStarted(player);
        }
        if (ground && diving) diving = false;
        LocomotionDriver.tick(ground);
        MotionCamera.tick(player, sliding, Mantle.active(), diving);
        wasOnGround = ground;
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.screen != null || player == null || player.isSpectator()) return;
        Options options = minecraft.options;
        if (KeyInputHelper.isPress(event, options.keyJump)) onJumpPress(player);
        if (KeyInputHelper.isPress(event, options.keyShift)) onCrouchPress(player);
        KeyMapping crawl = crawlKey(options);
        if (crawl != null && KeyInputHelper.isPress(event, crawl)) onCrawlPress(player);
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || event.getCamera().isDetached() || event.getCamera().getEntity() != player) return;
        float roll = MotionCamera.roll() * (1 - TaczAim.progress(player, (float) event.getPartialTick()));
        if (Math.abs(roll) > 1.0E-3f) event.setRoll(event.getRoll() + roll);
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!event.usedConfiguredFov() || player == null || event.getCamera().isDetached() || event.getCamera().getEntity() != player) return;
        double scale = 1 + (MotionCamera.fov() - 1) * (1 - TaczAim.progress(player, (float) event.getPartialTick()));
        if (Math.abs(scale - 1) > 1.0E-4) event.setFOV(event.getFOV() * scale);
    }

    private static void landed(LocalPlayer player, boolean sliding) {
        LocomotionDriver.landed();
        Vec3 motion = player.getDeltaMovement();
        double speed = Math.hypot(motion.x, motion.z);
        boolean queued = slideQueue > 0 && !sliding && !diving && Config.enable("Slide") && SlideEvent.cooldown <= 0
                && speed > MIN_QUEUE_SPEED && !player.isInWater() && !player.isVisuallyCrawling();
        boolean heavy = !queued && !sliding && !diving && airVerticalSpeed < Locomotion.HEAVY_LANDING_VY;
        slideQueue = 0;
        if (queued) {
            player.setSprinting(true);
            SlideEvent.startSlide(player);
        } else if (heavy) {
            player.setDeltaMovement(motion.x * Locomotion.HEAVY_LANDING_KEEP, motion.y, motion.z * Locomotion.HEAVY_LANDING_KEEP);
        }
        if (!queued && jumpBuffer > 0 && !player.getTags().contains("slide") && !Minecraft.getInstance().options.keyJump.isDown()) {
            jumpBuffer = 0;
            ((LivingEntityInvoker) player).moveslikemafuyu$jumpFromGround();
        }
        MotionCamera.land(airVerticalSpeed, heavy);
    }

    private static void onJumpPress(LocalPlayer player) {
        if (player.getTags().contains("slide") || Mantle.active()) return;
        if (player.onGround()) {
            if (Mantle.tryStart(player, false)) mantleStarted(player);
            return;
        }
        if (coyote > 0 && !player.isInWater() && !player.onClimbable()) {
            coyote = 0;
            ((LivingEntityInvoker) player).moveslikemafuyu$jumpFromGround();
            return;
        }
        jumpBuffer = JUMP_BUFFER_TICKS;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            tacticalPredict = 0;
            LocomotionDriver.predictTactical(1);
            return;
        }
        boolean down = minecraft.options.keySprint.isDown();
        if (down && !sprintWasDown) {
            long now = System.currentTimeMillis();
            if (now - lastSprintPress <= TACTICAL_DOUBLE_TAP_MS) tacticalPredict = TACTICAL_PREDICT_TICKS;
            lastSprintPress = now;
        }
        sprintWasDown = down;
        if (tacticalPredict > 0) {
            tacticalPredict--;
            if (!down || TacticalSprintCompat.active(player) || !TacticalSprintCompat.hasStamina(player)) tacticalPredict = 0;
        }
        LocomotionDriver.predictTactical(tacticalPredict > 0 ? TacticalSprintCompat.multiplier() : 1);
    }

    private static void onCrouchPress(LocalPlayer player) {
        if (player.onGround() || player.getTags().contains("slide") || player.isInWater()) return;
        Vec3 motion = player.getDeltaMovement();
        if (Math.hypot(motion.x, motion.z) > MIN_QUEUE_SPEED) slideQueue = SLIDE_QUEUE_TICKS;
    }

    private static void onCrawlPress(LocalPlayer player) {
        if (diveCooldown > 0 || Mantle.active() || !player.onGround() || player.isInWater() || player.isVisuallyCrawling()) return;
        boolean sliding = player.getTags().contains("slide");
        Vec3 motion = player.getDeltaMovement();
        double speed = Math.hypot(motion.x, motion.z);
        if (!sliding && !(player.isSprinting() && speed > MIN_DIVE_SPEED)) return;
        Vec3 direction;
        if (speed > 1.0E-3) {
            direction = new Vec3(motion.x / speed, 0, motion.z / speed);
        } else {
            Vec3 look = player.getLookAngle();
            direction = new Vec3(look.x, 0, look.z).normalize();
        }
        if (sliding) SlideEvent.endSlide(player);
        double diveSpeed = Locomotion.diveSpeed(speed);
        player.setDeltaMovement(direction.x * diveSpeed, DIVE_LIFT, direction.z * diveSpeed);
        player.hasImpulse = true;
        diving = true;
        diveCooldown = DIVE_COOLDOWN_TICKS;
        MotionCamera.takeoff();
        player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 0.6f, 0.8f);
    }

    private static void mantleStarted(LocalPlayer player) {
        if (!Mantle.vaulting()) MotionCamera.mantle();
        player.playSound(SoundEvents.ARMOR_EQUIP_LEATHER, 0.5f, Mantle.vaulting() ? 1.4f : 1.15f);
    }

    private static KeyMapping crawlKey(Options options) {
        if (!crawlKeySearched) {
            crawlKeySearched = true;
            for (KeyMapping mapping : options.keyMappings) {
                if (TACZ_CRAWL_KEY.equals(mapping.getName())) crawlKey = mapping;
            }
        }
        return crawlKey;
    }
}
