package com.gtoecore.mixin.unbound;

import com.gtoecore.unbound.UnboundSpeedLookahead;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces Unbound's single 30-tick-ahead chunk probe with a progressive scan inside
 * the loaded reaction window. See {@link UnboundSpeedLookahead}.
 */
@Pseudo
@Mixin(targets = "me.moltea.unbound.space.ShipEntity", remap = false)
abstract class ShipBlindMixin {
    @Inject(method = "blind", at = @At("HEAD"), cancellable = true, require = 0)
    private void gtoe$progressiveBlind(Vec3 velocity, CallbackInfoReturnable<Vec3> cir) {
        cir.setReturnValue(UnboundSpeedLookahead.blind((Entity) (Object) this, velocity));
    }
}
