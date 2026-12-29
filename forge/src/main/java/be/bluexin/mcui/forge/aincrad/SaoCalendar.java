package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.themes.loader.ThemePalette;
import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Calendário do HUD: hora e dia do jogo e, com o Serene Seasons, a estação e o dia dela.
 * Fica no alto à direita, ao lado do minimapa do JourneyMap quando ele está instalado.
 */
public final class SaoCalendar {
    private static final int W = 104;
    private static final ItemStack CLOCK = new ItemStack(Items.CLOCK);

    private SaoCalendar() {}

    public static void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.options.hideGui || mc.options.renderDebug
                || !OptionCore.CALENDAR_HUD.isEnabled()) return;
        Font font = mc.font;

        long time = mc.level.getDayTime();
        int ofDay = (int) Math.floorMod(time + 6000L, 24000L); // o dia do Minecraft começa às 6h
        String clock = String.format(Locale.ROOT, "%02d:%02d", ofDay / 1000, ofDay % 1000 * 60 / 1000);
        // Mesma conta do "Dia" do Perfil: vira ao amanhecer.
        String day = "Dia " + (Math.floorDiv(time, 24000L) + 1);
        Season season = season(mc.level);

        int h = season == null ? 26 : 42;
        int right = width - 4;
        if (ModList.get().isLoaded("journeymap")) right -= Math.round(height * 0.33f) + 6;
        int x = Math.max(4, right - W), y = 4;

        // o mesmo fundo do painel da montaria: o do tema, ou escuro com o filete laranja do SAO
        ThemePalette.hudPanel(g, x, y, W, h, 0xFFFFBA66);
        SaoHud.tex(g, ThemePalette.getOrbTexture(), x + 3, y + 3, 20, 20, 0, 25, 20, 20, ThemePalette.getThemed() ? 0xE0000000 | ThemePalette.orb(0f) : 0xAACDCDCD);
        g.renderItem(CLOCK, x + 5, y + 5); // o relógio gira com o sol e a lua

        g.pose().pushPose();
        g.pose().translate(x + 28, y + 5, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, clock, 0, 0, ThemePalette.hud(0xFFFFFFFF), ThemePalette.getHudShadow());
        g.pose().popPose();
        right(g, font, day, x + W - 5, y + 16, W - 34, ThemePalette.getThemed() ? 0xFF000000 | ThemePalette.getGold() : 0xFFFFD9A8);
        if (season == null) return;

        g.drawString(font, season.name, x + 5, y + 27, ThemePalette.hud(season.color), ThemePalette.getHudShadow());
        right(g, font, season.day + "/" + season.days, x + W - 5, y + 27, W - 14 - font.width(season.name), ThemePalette.hud(0xFFD0D0D0));
        // quanto da estação já passou
        int bw = W - 10;
        g.fill(x + 5, y + 37, x + 5 + bw, y + 39, ThemePalette.hud(0xFF3A3A3A));
        g.fill(x + 5, y + 37, x + 5 + Math.round(bw * season.progress), y + 39, ThemePalette.hud(season.color));
    }

    /** Texto alinhado à direita, encolhido se não couber. */
    private static void right(GuiGraphics g, Font font, String text, int rightX, int y, int maxW, int color) {
        int w = font.width(text);
        float s = w <= maxW ? 1f : Math.max(0.5f, maxW / (float) w);
        g.pose().pushPose();
        g.pose().translate(rightX - w * s, y + (8 - 8 * s) / 2f, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(font, text, 0, 0, color, ThemePalette.getHudShadow());
        g.pose().popPose();
    }

    // ---------------------------------------------------------------- Serene Seasons (opcional)

    private record Season(String name, int color, int day, int days, float progress) {}

    private static boolean tried;
    private static Method state, cycleTicks, seasonTicks, dayTicks, seasonOf;

    private static Season season(Level level) {
        if (!tried) {
            tried = true;
            if (ModList.get().isLoaded("sereneseasons")) try {
                Class<?> api = Class.forName("sereneseasons.api.season.ISeasonState");
                cycleTicks = api.getMethod("getSeasonCycleTicks");
                seasonTicks = api.getMethod("getSeasonDuration");
                dayTicks = api.getMethod("getDayDuration");
                seasonOf = api.getMethod("getSeason");
                state = Class.forName("sereneseasons.api.season.SeasonHelper").getMethod("getSeasonState", Level.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                be.bluexin.mcui.Constants.LOG.warn("Serene Seasons mudou: calendário sem estação", e);
            }
        }
        if (state == null) return null;
        try {
            Object s = state.invoke(null, level);
            if (s == null) return null;
            int length = (Integer) seasonTicks.invoke(s), oneDay = (Integer) dayTicks.invoke(s);
            if (length <= 0 || oneDay <= 0) return null;
            int into = Math.floorMod((Integer) cycleTicks.invoke(s), length);
            int days = length / oneDay, day = into / oneDay + 1;
            float progress = into / (float) length;
            return switch (String.valueOf(((Enum<?>) seasonOf.invoke(s)).name())) {
                case "SPRING" -> new Season("Primavera", 0xFF8FE07A, day, days, progress);
                case "SUMMER" -> new Season("Verão", 0xFFFFD24A, day, days, progress);
                case "AUTUMN" -> new Season("Outono", 0xFFFF9A4A, day, days, progress);
                case "WINTER" -> new Season("Inverno", 0xFF8AD8FF, day, days, progress);
                default -> null;
            };
        } catch (ReflectiveOperationException | RuntimeException e) {
            state = null; // não tenta de novo a cada quadro
            be.bluexin.mcui.Constants.LOG.warn("Calendário: não li a estação do Serene Seasons", e);
            return null;
        }
    }
}
