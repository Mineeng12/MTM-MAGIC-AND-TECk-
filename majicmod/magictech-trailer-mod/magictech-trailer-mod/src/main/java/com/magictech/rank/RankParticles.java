package com.magictech.rank;

import com.magictech.util.Fx;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * The rank aura: two coloured motes orbiting the body, plus a rare sparkle that gets fancier with rank.
 * Looks are TRAILER PLACEHOLDERS (the doc only says "colour matches rank").
 */
public final class RankParticles {
    private RankParticles() {}

    public static void emit(ServerLevel level, LivingEntity e, Rank rank) {
        int rgb = rank.colorAt(level.getGameTime());
        double h = Math.max(0.6, e.getBbHeight());
        double radius = Math.max(0.5, e.getBbWidth() * 0.8);
        float size = (float) Mth.clamp(0.7 + h * 0.18, 0.8, 2.0);
        DustParticleOptions dust = Fx.dust(rgb, size);

        double t = e.tickCount * 0.28;
        double x = e.getX();
        double y = e.getY();
        double z = e.getZ();

        for (int i = 0; i < 2; i++) {
            double a = t + i * Math.PI;
            double py = y + h * (0.5 + 0.5 * Math.sin(t * 0.6 + i * 2.1));
            level.sendParticles(dust, x + Math.cos(a) * radius, py, z + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }

        if (e.tickCount % 8 != 0) return;

        RandomSource r = level.random;
        double sx = x + (r.nextDouble() - 0.5) * radius * 1.6;
        double sy = y + r.nextDouble() * h;
        double sz = z + (r.nextDouble() - 0.5) * radius * 1.6;

        switch (rank) {
            case INFERER:
                level.sendParticles(ParticleTypes.SMOKE, sx, sy, sz, 1, 0, 0.02, 0, 0.01);
                break;
            case GOLD:
                level.sendParticles(ParticleTypes.WAX_ON, sx, sy, sz, 1, 0, 0, 0, 0);
                break;
            case SILVER:
                level.sendParticles(ParticleTypes.END_ROD, sx, sy, sz, 0, 0, 0.05, 0, 1.0);
                break;
            case DIAMOND:
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, sx, sy, sz, 0, 0, 0.06, 0, 1.0);
                break;
            case TRANSCENDENT:
                level.sendParticles(ParticleTypes.END_ROD, sx, sy, sz, 0, 0, 0.09, 0, 1.0);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, sx, sy, sz, 1, 0.1, 0.1, 0.1, 0.05);
                break;
            default:
                break;
        }
    }
}
