package com.gtoecore.mixin.unbound;

import com.gtoecore.unbound.UnboundSpeedLookahead;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Shortens {@code RealmTravel#limit}'s 30-tick look-ahead (scan distance and speed
 * divisor) to {@link UnboundSpeedLookahead#LOOKAHEAD_TICKS}. See
 * {@link UnboundSpeedLookahead} for why 30 ticks caps speed to the view distance.
 */
@Pseudo
@Mixin(targets = "me.moltea.unbound.space.realm.RealmTravel", remap = false)
abstract class RealmTravelLookaheadMixin {
    @ModifyConstant(method = "limit", constant = @Constant(doubleValue = 30.0), require = 0)
    private static double gtoe$shortenLookahead(double original) {
        return UnboundSpeedLookahead.LOOKAHEAD_TICKS;
    }
}
