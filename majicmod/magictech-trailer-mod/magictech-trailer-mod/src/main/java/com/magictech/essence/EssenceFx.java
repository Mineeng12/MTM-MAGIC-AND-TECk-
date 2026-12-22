package com.magictech.essence;

import com.magictech.rank.RankData;
import com.magictech.util.Fx;
import com.magictech.util.Tasks;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The "you awakened an essence" moment. */
public final class EssenceFx {
    private EssenceFx() {}

    /**
     * Absorb an essence from an item. Refused (returns false, nothing used up) when the player already has
     * {@link RankData#MAX_ATTUNED} essences and this one is new. Commands call {@link #awaken} directly.
     */
    public static boolean tryAwaken(ServerPlayer p, Essence e) {
        if (!RankData.hasEssence(p, e) && RankData.attunedCount(p) >= RankData.MAX_ATTUNED) {
            p.displayClientMessage(Component.literal("You can only absorb " + RankData.MAX_ATTUNED
                    + " essences. You already hold " + RankData.MAX_ATTUNED + "."), true);
            return false;
        }
        awaken(p, e);
        return true;
    }

    public static void awaken(ServerPlayer p, Essence e) {
        boolean already = RankData.hasEssence(p, e);
        RankData.addEssence(p, e);

        ServerLevel level = (ServerLevel) p.level();
        Component sub = Fx.colored(e.category.display + (e.special ? "  -  SPECIAL" : ""), e.rgb);
        Fx.title(p, Fx.colored(e.display.toUpperCase(), e.rgb),
                already ? Component.literal("Already attuned. " + e.category.display) : sub, 10, 50, 25);

        level.playSound(null, p.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0f, 1.2f);
        level.playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 0.8f);

        DustParticleOptions dust = Fx.dust(e.rgb, 1.3f);
        // rising spiral over 2 seconds
        for (int i = 0; i < 40; i++) {
            final int step = i;
            Tasks.later(i, () -> {
                if (p.isRemoved()) return;
                double a = step * 0.55;
                double y = p.getY() + step * 0.055;
                for (int k = 0; k < 3; k++) {
                    double aa = a + k * (Math.PI * 2.0 / 3.0);
                    level.sendParticles(dust, p.getX() + Math.cos(aa) * 1.1, y, p.getZ() + Math.sin(aa) * 1.1,
                            1, 0, 0, 0, 0);
                }
            });
        }
        // closing burst
        Tasks.later(40, () -> {
            if (p.isRemoved()) return;
            level.sendParticles(dust, p.getX(), p.getY() + 1.2, p.getZ(), 80, 0.6, 0.8, 0.6, 0.15);
            level.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2, p.getZ(), 30, 0.4, 0.6, 0.4, 0.1);
            if (e.special) {
                Fx.lightning(level, p.position());
            }
        });
    }
}
