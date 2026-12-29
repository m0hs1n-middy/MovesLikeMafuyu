package com.mafuyu404.moveslikemafuyu.event;

import com.mafuyu404.moveslikemafuyu.Config;
import com.mafuyu404.moveslikemafuyu.MovesLikeMafuyu;
import com.mafuyu404.moveslikemafuyu.capability.MoveAttribute;
import com.mafuyu404.moveslikemafuyu.capability.MoveAttributeResolver;
import com.mafuyu404.moveslikemafuyu.client.ModKeyBindings;
import com.mafuyu404.moveslikemafuyu.compat.KeyPrompts;
import com.mafuyu404.moveslikemafuyu.client.MotionCamera;
import com.mafuyu404.moveslikemafuyu.network.KnockMessage;
import com.mafuyu404.moveslikemafuyu.network.MoveActionMessage;
import com.mafuyu404.moveslikemafuyu.network.NetworkHandler;
import com.mafuyu404.moveslikemafuyu.network.TagMessage;
import com.mafuyu404.moveslikemafuyu.util.KeyInputHelper;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = MovesLikeMafuyu.MODID, value = Dist.CLIENT)
public class SlideEvent {
    public static int cooldown;
    private static final int SLIDE_CANCEL_MIN_TICKS = 3;
    private static long lastKnockTime = 0;
    private static long lastShiftPressTime;
    private static CameraType storedCameraType;
    @SubscribeEvent
    public static void slideAction(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (!player.isLocalPlayer() || player.isSpectator()) return;
        Options options = Minecraft.getInstance().options;

        if (player.getTags().contains("slide")) {
            if (storedCameraType != null) options.setCameraType(storedCameraType);
            options.keyShift.setDown(true);
            if (player.isInWater() || SlideMomentum.finished()) cancel(player);
            return;
        }

        SlideMomentum.trackRunUp(player);

        if (cooldown > 0) {
            cooldown--;
            return;
        }

        if (canSlide(player)) KeyPrompts.show(options.keyShift.getKey().toString(), "smartkeyprompts.moveslikemafuyu.slide");
    }
    @SubscribeEvent
    public static void onAction(InputEvent.Key event) {
        if (Minecraft.getInstance().screen != null) return;
        Player player = Minecraft.getInstance().player;
        Options options = Minecraft.getInstance().options;
        if (player == null || player.isSpectator()) return;
        if (KeyInputHelper.isPress(event, options.keyJump)) {
            handleJumpPress(player);
        }
        if (KeyInputHelper.isPress(event, options.keyShift)) {
            handleShiftPress(player);
        }
        if (KeyInputHelper.isPress(event, options.keyDown)) {
            handleDownPress(player);
        }
        if (ModKeyBindings.SLIDE_SHORTCUT != null && KeyInputHelper.isPress(event, ModKeyBindings.SLIDE_SHORTCUT)) {
            handleSlideShortcutPress(player);
        }
    }
    @SubscribeEvent
    public static void onMouseAction(InputEvent.MouseButton.Post event) {
        if (Minecraft.getInstance().screen != null) return;
        Player player = Minecraft.getInstance().player;
        Options options = Minecraft.getInstance().options;
        if (player == null || player.isSpectator()) return;
        if (KeyInputHelper.isPress(event, options.keyJump)) {
            handleJumpPress(player);
        }
        if (KeyInputHelper.isPress(event, options.keyShift)) {
            handleShiftPress(player);
        }
        if (KeyInputHelper.isPress(event, options.keyDown)) {
            handleDownPress(player);
        }
        if (ModKeyBindings.SLIDE_SHORTCUT != null && KeyInputHelper.isPress(event, ModKeyBindings.SLIDE_SHORTCUT)) {
            handleSlideShortcutPress(player);
        }
    }
    @SubscribeEvent
    public static void onCollision(TickEvent.PlayerTickEvent event) {
        if (!Config.enable("SlideKnock")) return;
        Player player = event.player;
        if (!player.isLocalPlayer() || player.isSpectator()) return;
        Options options = Minecraft.getInstance().options;
        if (!player.getTags().contains("slide")) return;
        if (System.currentTimeMillis() - lastKnockTime < MoveAttributeResolver.getInt(player, MoveAttribute.SLIDE_KNOCK_DELAY)) return;
        List<Entity> AllEntities = player.level().getEntities(player, player.getBoundingBox().inflate(0.1));
        if (AllEntities.isEmpty()) return;
        ArrayList<Entity> entities = new ArrayList<>();
        Vec3 lookDirection = player.getLookAngle();
        AllEntities.forEach(entity -> {
            if (!(entity instanceof LivingEntity)) return;
            boolean xCheck = (entity.position().x - player.position().x) / lookDirection.x > 0;
            if (!xCheck) return;
            boolean zCheck = (entity.position().z - player.position().z) / lookDirection.z > 0;
            if (!zCheck) return;
            entities.add(entity);
        });
        if (entities.isEmpty()) return;
        ArrayList<Integer> entityId = new ArrayList<>();
        entities.forEach(entity -> entityId.add(entity.getId()));
        NetworkHandler.CHANNEL.sendToServer(new KnockMessage(entityId));
        lastKnockTime = System.currentTimeMillis();
    }
    public static void startSlide(Player player) {
        startSlide(player, player.getLookAngle());
    }

    public static void startSlide(Player player, Vec3 direction) {
        Options options = Minecraft.getInstance().options;
        if (!Config.enable("Slide") || cooldown > 0 || player.getTags().contains("slide")) return;
        storedCameraType = options.getCameraType();
        NetworkHandler.CHANNEL.sendToServer(new TagMessage("slide", true));
        player.setSprinting(true);
        player.addTag("slide");
        Vec3 lookDirection = horizontalDirection(direction);
        player.startFallFlying();
        SlideMomentum.begin(player, lookDirection);
        options.keyShift.setDown(true);
        player.playSound(
                SoundEvents.GENERIC_SMALL_FALL,
                0.5f,
                0.8f
        );
    }
    private static Vec3 horizontalDirection(Vec3 direction) {
        Vec3 horizontal = new Vec3(direction.x, 0, direction.z);
        if (horizontal.lengthSqr() < 1.0E-6) {
            Player player = Minecraft.getInstance().player;
            horizontal = player == null ? new Vec3(0, 0, 1) : new Vec3(player.getLookAngle().x, 0, player.getLookAngle().z);
        }
        return horizontal.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : horizontal.normalize();
    }
    public static void endSlide(Player player) {
        if (player.getTags().contains("slide")) cancel(player);
    }

    private static void cancel(Player player) {
        NetworkHandler.CHANNEL.sendToServer(new TagMessage("slide", false));
        Minecraft.getInstance().options.keyShift.setDown(false);
        player.setShiftKeyDown(false);
        player.stopFallFlying();
        SlideMomentum.end(player);
        if (!player.getTags().contains("craw")) player.setSprinting(true);
        player.removeTag("slide");
        cooldown = MoveAttributeResolver.getInt(player, MoveAttribute.SLIDE_COOLDOWN);
    }
    @SubscribeEvent
    public static void avoidDamage(LivingHurtEvent event) {
        if (event.getEntity().getTags().contains("slide") && event.getSource().is(DamageTypes.FLY_INTO_WALL)) {
            event.setCanceled(true);
        }
    }

    public static boolean canSlide(Player player) {
        return player.isSprinting() && player.onGround() && !player.isInWater() && !player.isFallFlying() && player.isLocalPlayer() && !Minecraft.getInstance().options.keyJump.isDown() && Config.enable("Slide");
    }
    private static void handleJumpPress(Player player) {
        if (player.getTags().contains("slide")) cancel(player);
    }

    private static void handleShiftPress(Player player) {
        long currentTime = System.currentTimeMillis();
        if (player.getTags().contains("slide")) {
            if (SlideMomentum.elapsed() >= SLIDE_CANCEL_MIN_TICKS) {
                cancel(player);
                MotionCamera.slideCancel();
                NetworkHandler.CHANNEL.sendToServer(new MoveActionMessage(MoveActionMessage.SLIDE_CANCEL));
            }
            lastShiftPressTime = currentTime;
            return;
        }
        boolean doubleTapSlide = !Config.enable("SlideDoubleTapTrigger")
                || currentTime - lastShiftPressTime < MoveAttributeResolver.getInt(player, MoveAttribute.CRAW_DOUBLE_PRESS_DELAY);
        if (canSlide(player) && doubleTapSlide) {
            if (!player.getTags().contains("craw")) startSlide(player);
        }
        lastShiftPressTime = currentTime;
    }

    private static void handleSlideShortcutPress(Player player) {
        if (!Config.enable("Shortcut")) return;
        if (ModKeyBindings.SLIDE_SHORTCUT.getKey().equals(Minecraft.getInstance().options.keyShift.getKey())) return;
        if (canSlide(player) && !player.getTags().contains("craw")) {
            startSlide(player);
        }
    }

    private static void handleDownPress(Player player) {
        if (player.getTags().contains("slide")) {
            cancel(player);
        }
    }
}
