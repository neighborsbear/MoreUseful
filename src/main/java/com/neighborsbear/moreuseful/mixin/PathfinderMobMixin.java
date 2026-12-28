package com.neighborsbear.moreuseful.mixin;

import com.neighborsbear.moreuseful.OffhandShots;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PathfinderMob.class)
abstract class PathfinderMobMixin {
    /** A lead snaps beyond ten blocks. One that was shot onto a mob farther away reels it in first. */
    @Inject(method = "handleLeashAtDistance", at = @At("HEAD"), cancellable = true)
    private void moreuseful$reelIn(Entity holder, float distance, CallbackInfoReturnable<Boolean> result) {
        if (OffhandShots.reelIn((PathfinderMob) (Object) this, holder, distance)) result.setReturnValue(false);
    }
}
