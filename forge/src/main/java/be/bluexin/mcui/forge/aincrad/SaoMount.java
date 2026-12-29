package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.themes.loader.ThemePalette;
import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.Locale;

/** "Show Mount Stats": painel com vida, velocidade e pulo da montaria enquanto você está montado. */
public final class SaoMount {
    private static final int W = 110;

    private SaoMount() {}

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.options.hideGui || !OptionCore.MOUNT_STAT_VIEW.isEnabled()) return;
        if (!(p.getVehicle() instanceof LivingEntity mount)) return;
        Font font = mc.font;

        AbstractHorse horse = mount instanceof AbstractHorse ah ? ah : null;
        int lines = horse != null ? 2 : 0;
        int h = 28 + lines * 10;
        int x = 4, y = height / 2 - h / 2;

        // painel do tema ou, no SAO, escuro translúcido com filete claro em cima
        ThemePalette.hudPanel(g, x, y, W, h, 0xFFE6E6E6);

        String name = mount.getDisplayName().getString();
        g.drawString(font, font.plainSubstrByWidth(name, W - 8), x + 4, y + 4, ThemePalette.hud(0xFFFFFFFF), ThemePalette.getHudShadow());

        // barra de vida na cor do HP do SAO
        float pct = SaoColors.healthPct(mount);
        int bx = x + 4, by = y + 15, bw = W - 8;
        g.fill(bx, by, bx + bw, by + 4, ThemePalette.hud(0xFF3A3A3A));
        g.fill(bx, by, bx + Math.round(bw * pct), by + 4, 0xFF000000 | SaoColors.healthStep(mount));
        String hp = String.format(Locale.ROOT, "%.0f / %.0f", Math.ceil(mount.getHealth()), mount.getMaxHealth());
        SaoEquipment.smallText(g, font, hp, bx + bw / 2f, by + 6, ThemePalette.hud(0xFFE0E0E0));

        if (horse != null) {
            int ty = by + 14;
            double speed = horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * 42.16;
            g.drawString(font, String.format(Locale.ROOT, "Velocidade: %.1f blocos/s", speed), x + 4, ty, ThemePalette.hud(0xFFD0D0D0), ThemePalette.getHudShadow());
            double j = horse.getCustomJump();
            double jump = -0.1817584952 * j * j * j + 3.689713992 * j * j + 2.128599134 * j - 0.343930367;
            g.drawString(font, String.format(Locale.ROOT, "Pulo: %.1f blocos", Math.max(0, jump)), x + 4, ty + 10, ThemePalette.hud(0xFFD0D0D0), ThemePalette.getHudShadow());
        }
    }
}
