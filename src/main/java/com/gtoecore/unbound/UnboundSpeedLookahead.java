package com.gtoecore.unbound;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Loaded-chunk look-ahead safety limit for Unbound ships.
 *
 * <p>Unbound 0.17.0's client-side limiters ({@code ShipEntity#blind},
 * {@code BeltFlight#limit}, {@code RealmTravel#limit}, {@code StarBounds#limit}) all
 * look 30 ticks ahead along the velocity vector for chunks missing from the client
 * chunk cache. At high boost speed that is 420-450 blocks, far beyond the 8-chunk
 * (128-block) client view distance, so the edge of the streamed chunk bubble is
 * treated as an obstacle: the ship is repeatedly clamped to 0.5 blocks/tick (or
 * {@code distance / 30}), accelerates again, and clamps again.</p>
 *
 * <p>Trim the look-ahead to a small reaction window instead. At 15 blocks/tick the
 * scan reaches 75 blocks, comfortably inside the loaded bubble at render distance
 * 6+ (minimum 81 blocks along an axis); the speed cap {@code distance / 5} gives
 * the streaming chunks five ticks to arrive and decays smoothly as the ship slows.
 * A genuinely missing chunk (teleport, stalled chunk generation, low view distance)
 * is still detected and the ship still brakes towards the 0.5 blocks/tick creep.</p>
 */
public final class UnboundSpeedLookahead {
    /** Ticks of travel that must be loaded ahead of the ship. */
    public static final double LOOKAHEAD_TICKS = 5.0;
    /** Slowest speed the look-ahead limiter will impose. */
    public static final double CREEP = 0.5;
    private static final double STEP = 8.0;

    private UnboundSpeedLookahead() {
    }

    /**
     * Replacement for {@code ShipEntity#blind(Vec3)} on the client.
     *
     * @param ship     the local-authority ship entity
     * @param velocity desired velocity for this tick
     * @return the velocity, reduced only when an unloaded chunk lies within the reaction window
     */
    public static Vec3 blind(Entity ship, Vec3 velocity) {
        double speed = velocity.length();
        if (speed <= CREEP) {
            return velocity;
        }
        Vec3 origin = ship.position();
        Vec3 direction = velocity.scale(1.0 / speed);
        double reach = speed * LOOKAHEAD_TICKS;
        Level level = ship.level();
        for (double distance = 0.0; distance <= reach; distance += STEP) {
            Vec3 point = origin.add(direction.scale(distance));
            int chunkX = Mth.floor(point.x) >> 4;
            int chunkZ = Mth.floor(point.z) >> 4;
            if (level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                continue;
            }
            double safeSpeed = Math.max(CREEP, distance / LOOKAHEAD_TICKS);
            return safeSpeed < speed ? direction.scale(safeSpeed) : velocity;
        }
        return velocity;
    }
}
