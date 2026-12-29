package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.util.HealthStep;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.Tags;

/** Cores do SAO UI (HealthStep e ColorState do original). Valores em 0xRRGGBB. */
public final class SaoColors {
    // HealthStep: cor da vida conforme a porcentagem restante.
    public static final int CREATIVE = 0xBBF6F3;

    // ColorState: cor do cristal em cima do mob.
    public static final int INNOCENT = 0x93F43E; // verde: pacíficos e jogadores
    public static final int VIOLENT = 0xF49B00;  // laranja: hostil, mas sem atacar você
    public static final int KILLER = 0xB91111;   // vermelho: atacando
    public static final int BOSS = 0xBD0000;     // vermelho escuro: chefes

    private SaoColors() {}

    public static int healthStep(float pct) {
        // Do style.css do tema ativo, como a barra de vida do jogador.
        return HealthStep.Companion.getStep(pct).getRgba() >>> 8;
    }

    public static int healthStep(LivingEntity e) {
        if (e instanceof Player p && (p.isCreative() || p.isSpectator())) return CREATIVE;
        return healthStep(healthPct(e));
    }

    public static float healthPct(LivingEntity e) {
        float max = e.getMaxHealth();
        if (max <= 0) return 0;
        return Math.max(0f, Math.min(1f, e.getHealth() / max));
    }

    public static int colorState(LivingEntity e) {
        if (e instanceof Player) return INNOCENT;
        if (e.getType().is(Tags.EntityTypes.BOSSES)) return BOSS;
        if (e instanceof Mob mob) {
            Player self = Minecraft.getInstance().player;
            // isAggressive é sincronizado com o cliente; o alvo (getTarget) normalmente não é.
            if (mob.isAggressive() || (self != null && mob.getTarget() == self)) return KILLER;
        }
        if (e instanceof Enemy) return VIOLENT;
        return INNOCENT;
    }
}
