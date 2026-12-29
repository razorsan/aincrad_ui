package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.themes.loader.ThemePalette;
import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * F3 no estilo do SAO: as mesmas informações do Minecraft (e dos outros mods), em cartões com título,
 * rótulo dourado e valor claro. "Default Debug" ligado volta o F3 normal.
 */
public final class SaoDebug {
    private static final int HEADER = 0xF0E6E6E6, HEADER_TEXT = 0xFF3C3C3C, ACCENT = 0xFFF4A300;
    private static final int BODY = 0xB4141414, LABEL = 0xFFF2D64B, VALUE = 0xFFEDEDED;
    private static final int LINE = 9, PAD = 4, GAP = 4;

    private SaoDebug() {}

    public static void onDebugText(CustomizeGuiOverlayEvent.DebugText event) {
        if (OptionCore.DEFAULT_DEBUG.isEnabled()) return;
        List<List<String>> left = groups(event.getLeft()), right = groups(event.getRight());
        // Esvazia as listas: o Forge não desenha mais o F3 normal.
        event.getLeft().clear();
        event.getRight().clear();

        GuiGraphics g = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int width = event.getWindow().getGuiScaledWidth();
        int maxW = width / 2 - 8;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        // A coluna da esquerda começa abaixo da barra de vida do SAO.
        int y = 44;
        for (List<String> group : left) y = card(g, font, group, 4, y, maxW, false) + GAP;
        y = 4;
        for (List<String> group : right) y = card(g, font, group, width - 4, y, maxW, true) + GAP;
        g.pose().popPose();
    }

    /** Separa nas linhas vazias, como o F3 já faz. */
    private static List<List<String>> groups(List<String> lines) {
        List<List<String>> out = new ArrayList<>();
        List<String> cur = new ArrayList<>();
        for (String l : lines) {
            if (l == null || l.isBlank()) {
                if (!cur.isEmpty()) out.add(cur);
                cur = new ArrayList<>();
            } else cur.add(l);
        }
        if (!cur.isEmpty()) out.add(cur);
        return out;
    }

    private static String title(List<String> group) {
        String all = String.join("\n", group);
        String first = strip(group.get(0));
        if (first.startsWith("Minecraft")) return "Jogo";
        if (first.startsWith("Java")) return "Sistema";
        if (first.contains("Targeted Block")) return "Bloco na mira";
        if (first.contains("Targeted Fluid")) return "Líquido na mira";
        if (first.contains("Targeted Entity")) return "Entidade na mira";
        if (all.contains("XYZ:")) return "Posição";
        if (all.contains("Biome:")) return "Mundo";
        if (first.contains("Debug") || first.contains("F3")) return "Atalhos";
        return "Informações";
    }

    private static String strip(String s) {
        return net.minecraft.ChatFormatting.stripFormatting(s);
    }

    /** Desenha um cartão; right = encostado na borda direita (x é a borda). Devolve o y do fim. */
    private static int card(GuiGraphics g, Font font, List<String> lines, int x, int y, int maxW, boolean right) {
        String title = title(lines);
        // Os títulos do Minecraft ("Targeted Block: x, y, z") viram o título do cartão.
        List<String> body = new ArrayList<>(lines);
        String sub = null;
        String first = strip(body.get(0));
        if (first.startsWith("Targeted ")) {
            int i = first.indexOf(':');
            sub = i >= 0 ? first.substring(i + 1).trim() : null;
            body.remove(0);
        }
        int w = font.width(title) + (sub == null ? 0 : font.width(sub) + 8);
        for (String l : body) w = Math.max(w, font.width(l));
        w = Math.min(w + PAD * 2, maxW);
        int left = right ? x - w : x;
        int h = LINE + 3 + body.size() * LINE + PAD;

        g.fill(left, y, left + w, y + LINE + 3, ThemePalette.color(HEADER));
        g.fill(left, y, left + 2, y + LINE + 3, ThemePalette.getThemed() ? 0xFF000000 | ThemePalette.getAccent() : ACCENT);
        g.drawString(font, title, left + PAD + 1, y + 2, ThemePalette.color(HEADER_TEXT), false);
        if (sub != null) g.drawString(font, sub, left + w - PAD - font.width(sub), y + 2, ThemePalette.color(0xFF777777), false);
        g.fill(left, y + LINE + 3, left + w, y + h, ThemePalette.night(BODY));

        int ty = y + LINE + 5;
        for (String l : body) {
            String plain = strip(l);
            int colon = plain.indexOf(": ");
            int tx = left + PAD;
            if (colon > 0 && colon < 28 && plain.equals(l)) {
                String label = plain.substring(0, colon + 1);
                String value = font.plainSubstrByWidth(plain.substring(colon + 2), w - PAD * 2 - font.width(label) - 4);
                g.drawString(font, label, tx, ty, ThemePalette.frame(LABEL), true);
                g.drawString(font, value, tx + font.width(label) + 4, ty, ThemePalette.night(VALUE), true);
            } else {
                // linha com cores próprias (ex.: blocos, tags): desenha como veio
                g.drawString(font, l.length() > 0 && font.width(l) > w - PAD * 2 ? font.plainSubstrByWidth(l, w - PAD * 2) : l,
                        tx, ty, ThemePalette.night(VALUE), true);
            }
            ty += LINE;
        }
        return y + h;
    }
}
