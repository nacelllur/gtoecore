package com.gtoecore.mixin.unbound;

import com.gtoecore.unbound.UnboundSpeedLookahead;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Shortens {@code StarBounds#limit}'s 30-tick look-ahead (scan distance and speed
 * divisor) to {@link UnboundSpeedLookahead#LOOKAHEAD_TICKS}. The star-edge push in
 * the same method is geometric and deliberately untouched.
 */
@Pseudo
@Mixin(targets = "me.moltea.unbound.space.stellar.StarBounds", remap = false)
abstract class StarBoundsLookaheadMixin {
    @ModifyConstant(method = "limit", constant = @Constant(doubleValue = 30.0), require = 0)
    private static double gtoe$shortenLookahead(double original) {
        return UnboundSpeedLookahead.LOOKAHEAD_TICKS;
    }
}
