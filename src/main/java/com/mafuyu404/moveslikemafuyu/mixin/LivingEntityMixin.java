package com.mafuyu404.moveslikemafuyu.mixin;

import com.mafuyu404.moveslikemafuyu.Config;
import com.mafuyu404.moveslikemafuyu.event.ClimbEvent;
import com.mafuyu404.moveslikemafuyu.event.SlideMomentum;
import com.mafuyu404.moveslikemafuyu.motion.LocomotionDriver;
import com.mafuyu404.moveslikemafuyu.motion.Mantle;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void onIsOnLadder(CallbackInfoReturnable<Boolean> cir) {
        if (!Config.enable("Climb")) return;
        if ((Object) this instanceof Player player) {
            if (!player.isLocalPlayer()) return;
            if (ClimbEvent.checkWallClimbCondition(player) && !player.isSpectator()) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "isFallFlying", at = @At("HEAD"), cancellable = true)
    private void onCheckFallFlying(CallbackInfoReturnable<Boolean> cir) {
        if (((Entity) (Object) this) instanceof Player player) {
            if (player.getTags().contains("slide") && !player.isSpectator()) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void onTravel(Vec3 travelVector, CallbackInfo ci) {
        if (!((Object) this instanceof Player player)) return;
        if (Mantle.controls(player)) {
            Mantle.travel(player);
            ci.cancel();
        } else if (SlideMomentum.controls(player)) {
            SlideMomentum.travel(player);
            ci.cancel();
        } else if (LocomotionDriver.controls(player)) {
            LocomotionDriver.travel(player, travelVector);
            ci.cancel();
        }
    }

    @Inject(method = "jumpFromGround", at = @At("HEAD"))
    private void beforeJump(CallbackInfo ci) {
        if ((Object) this instanceof Player player) LocomotionDriver.beforeJump(player);
    }

    @Inject(method = "jumpFromGround", at = @At("TAIL"))
    private void afterJump(CallbackInfo ci) {
        if ((Object) this instanceof Player player) LocomotionDriver.afterJump(player);
    }
}
