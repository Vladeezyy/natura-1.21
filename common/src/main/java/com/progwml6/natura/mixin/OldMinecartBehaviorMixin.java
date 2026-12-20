package com.progwml6.natura.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.progwml6.natura.common.block.BlazeRailBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartBehavior;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The blaze rails (26.x: NeoForge has no rail speed / minecart pass hooks any more, so on both loaders): a 0.65 top
 * speed, and the golden one runs its own push after the track move (NeoForge 1.21.1 ran it just before the boost).
 * Nothing goes into moveAlongTrack itself: Railcraft Reborn 26.x overwrites it, and an injector there stopped the game
 * from starting.
 */
@Mixin(OldMinecartBehavior.class)
public abstract class OldMinecartBehaviorMixin extends MinecartBehavior {
    protected OldMinecartBehaviorMixin(AbstractMinecart minecart) {
        super(minecart);
    }

    @Inject(method = "getMaxSpeed", at = @At("RETURN"), cancellable = true)
    private void natura$maxSpeed(ServerLevel level, CallbackInfoReturnable<Double> cir) {
        Block block = level.getBlockState(this.minecart.getCurrentBlockPosOrRailBelow()).getBlock();
        if (block instanceof BlazeRailBlocks.Normal || block instanceof BlazeRailBlocks.Detector || block instanceof BlazeRailBlocks.Powered) {
            cir.setReturnValue((double) BlazeRailBlocks.MAX_SPEED);
        }
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/vehicle/minecart/OldMinecartBehavior;moveAlongTrack(Lnet/minecraft/server/level/ServerLevel;)V"))
    private void natura$pass(OldMinecartBehavior behavior, ServerLevel level, Operation<Void> original) {
        BlockPos pos = this.minecart.getCurrentBlockPosOrRailBelow();
        BlockState state = level.getBlockState(pos);
        original.call(behavior, level);
        if (state.getBlock() instanceof BlazeRailBlocks.Powered rail) {
            rail.onMinecartPass(state, level, pos, this.minecart);
        }
    }
}
