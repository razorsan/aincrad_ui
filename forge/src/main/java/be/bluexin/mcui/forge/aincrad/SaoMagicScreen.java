package be.bluexin.mcui.forge.aincrad;

import net.minecraft.ChatFormatting;
import static be.bluexin.mcui.themes.loader.ThemePalette.color;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Magia do Epic Arcana no mesmo visual da tela de Atributos, em duas abas. Magias é o grimório ({@link SaoSpellPage}):
 * o que a Inteligência já liberou, o que falta aprender e o que vai em cada roda. Técnicas são os 4 ramos do corpo mágico,
 * pagos com mana: o bônus (agora » próximo nível), o custo para evoluir e as 3 técnicas de cada um com - e +.
 * Lê e manda tudo pelo {@link ArcanaCompat}; quem confere custos e requisitos é o servidor, no próprio mod.
 */
public class SaoMagicScreen extends Screen {
    // As mesmas cores da tela de Atributos (Aincrad Market).
    static int WHITE, PANEL, HEADER, HOVER, ACCENT, LINE, DISABLED, SELECT, TEXT, DIM, GOLD, RED, GREEN, BLUE, BAR_BG, MANA, MANA2;
    static final int TILE = 0xFF2B2B36;

    static {
        theme();
    }

    /** As cores acima no tema ativo (as próprias, se ele não pinta os painéis). Refeito a cada quadro: o tema troca com o jogo aberto. */
    private static void theme() {
        WHITE = color(0xFFFFFFFF);
        PANEL = color(0xF2ECECEC);
        HEADER = color(0xFFFAFAFA);
        HOVER = color(0xFFFFEDB8);
        ACCENT = color(0xFFF5C24A);
        LINE = color(0xFFC8C8C8);
        DISABLED = color(0xFFDCDCDC);
        SELECT = color(0xFFFFF1CC);
        TEXT = color(0xFF3A3A3A);
        DIM = color(0xFF9A9A9A);
        GOLD = color(0xFFB37400);
        RED = color(0xFFC23B3B);
        GREEN = color(0xFF2F8A4E);
        BLUE = color(0xFF2A8FC4);
        BAR_BG = color(0xFFDADADA);
        MANA = color(0xFF3A8DFF);
        MANA2 = color(0xFF8ABFFF);
    }

    private static final int HEADER_H = 50, TAB_H = 14, BTN = 12, SKILL_H = 22, MAX = 50;
    private static final String ARROW = "»", K = "grimal.category_skill.";

    /** Uma habilidade: {@code id} é o nome dela no pacote (UPGRADE_x, DOWNGRADE_x, REQ_x). */
    private record Skill(String id, String getter, String icon, String name, String desc, String... levels) {}

    private record Branch(String id, String getter, String action, int color, String name, List<Skill> skills) {}

    private static final List<Branch> BRANCHES = List.of(
            new Branch("flow", "getFlowLevel", "UPGRADE_FLOW", 0xFF2ABFD8, "controle_de_fluxo", List.of(
                    new Skill("SPATIAL_EXT", "getSpatialExtLevel", "spatial_extension", "extensao_espacial", "aumenta_o_alcance_e_raio",
                            "nv1_5_de_alcance", "nv2_10_de_alcance", "nv3_15_de_alcance", "nv4_20_de_alcance", "nv5_25_de_alcance",
                            "nv6_30_de_alcance", "nv7_35_de_alcance", "nv8_40_de_alcance", "nv9_45_de_alcance", "nv10_50_de_alcance_maximo"),
                    new Skill("SILENT_CAST", "getSilentCastLevel", "silent_cast", "conjuracao_silenciosa", "reduz_o_tempo_de_cast",
                            "nv1_tier_i_50_tier", "nv2_tier_i_instantaneo_0", "nv3_tier_i_instantaneo_tier", "nv4_tier_i_ii_instantaneos",
                            "nv5_tier_i_ii_instantaneos"),
                    new Skill("FLUID_CAST", "getFluidCastLevel", "fluid_cast", "conjuracao_fluida", "permite_se_mover_livremente_ao",
                            "nv1_caminhar_durante_o_cast", "nv2_correr_sprint_durante_o"))),
            new Branch("power", "getPowerLevel", "UPGRADE_POWER", 0xFFE0483C, "poder_arcano", List.of(
                    new Skill("SOBRECARGA", "getSobrecarregarLevel", "overcharge", "sobrecarga_deliberada", "carrega_uma_2_barra_apos",
                            "nv1_2_barra_de_sobrecarga", "nv2_2_barra_de_sobrecarga", "nv3_sobrecarga_maxima_150_de"),
                    new Skill("CRITICO_ARCANO", "getCriticoArcanoLevel", "arcane_crit", "critico_arcano", "ataques_magicos_causam_dano_critico",
                            "nv1_10_chance_1_5x", "nv2_25_chance_2_0x"),
                    new Skill("IMPACTO_OPRESSIVO", "getImpactoOpressivoLevel", "oppressive_impact", "impacto_opressivo",
                            "projeteis_quebram_estruturas_e_aplicam", "nv1_lentidao_i_3s_em", "nv2_lentidao_ii_5s_dano"))),
            new Branch("body", "getBodyLevel", "UPGRADE_BODY", 0xFF36B560, "sintonia_corporal", List.of(
                    new Skill("DEEP_MEDITATION", "getDeepMeditationLevel", "deep_meditation", "meditacao_profunda",
                            "ficar_agachado_e_imovel_regenera", "nv1_5_seg_parado_5", "nv2_5_seg_parado_12"),
                    new Skill("TOUKI_AWAKENING", "getToukiAwakeningLevel", "touki_awakening", "despertar_do_touki",
                            "mana_absorve_dano_fisico_e", "nv1_10_mana_1_dano", "nv2_5_mana_1_dano"),
                    new Skill("BLOOD_CONVERSION", "getBloodConversionLevel", "blood_conversion", "conversao_sanguinea",
                            "quando_a_mana_zera_coracoes", "nv1_1_coracao_30_de", "nv2_1_coracao_60_de"))),
            new Branch("mystic", "getMysticLevel", "UPGRADE_MYSTIC", 0xFFB04AE0, "percepcao_mistica", List.of(
                    new Skill("UNSHAKABLE_FOCUS", "getUnshakableFocusLevel", "unshakable_focus", "foco_inabalavel",
                            "receber_dano_nao_cancela_sua", "nv1_20_chance_de_manter", "nv2_40_chance_de_manter",
                            "nv3_60_chance_de_manter", "nv4_80_chance_de_manter", "nv5_100_imunidade_a_interrupcao"),
                    new Skill("EXTENDED_BOND", "getExtendedBondLevel", "extended_bond", "vinculo_estendido", "magias_de_solo_e_controle",
                            "nv1_alcance_aumentado_para_40", "nv2_alcance_aumentado_para_100", "nv3_alcance_ilimitado_na_mesma",
                            "nv4_vinculo_interdimensional_atravessa_dimensoes"),
                    new Skill("ACCEL_PROCESSING", "getAccelProcessingLevel", "accel_processing", "processamento_acelerado",
                            "reduz_o_custo_continuo_de", "nv1_30_no_consumo_de", "nv2_60_no_consumo_de"))));

    /** Lembra o ramo e a aba escolhidos entre aberturas da tela. */
    private static int lastBranch;
    private static boolean lastSpells = true;

    private final Screen parent;
    private int branch = lastBranch, focused;
    private int px, py, pw, ph, bodyY, bodyBottom, lx, lw, rx, rw, rowH, evolveY, skillsY;
    private long openedAt = -1, selectAt, lastFrame;
    private float dt, barY = -1, shownMana = -1;
    private final float[] rowHover = new float[BRANCHES.size()];
    private final List<Flat> minus = new ArrayList<>(), plus = new ArrayList<>();
    private Flat evolve;
    private Flat tabSpells, tabSkills;
    private int totalMana;
    /** O grimório, ou null se o Epic Arcana for antigo: aí só há técnicas. */
    private final SaoSpellPage spells = ArcanaCompat.grimoire() ? new SaoSpellPage(this) : null;
    private boolean spellsTab = spells != null && lastSpells;

    public SaoMagicScreen(Screen parent) {
        super(Component.literal("Magia"));
        this.parent = parent;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        minus.clear();
        plus.clear();
        pw = Mth.clamp(width - 40, 310, 560);
        ph = Mth.clamp(height - 40, 226, 300);
        px = (width - pw) / 2;
        py = Math.max(TAB_H + 2, (height - ph) / 2 + TAB_H / 2);
        addRenderableWidget(new Flat(px + pw - 64, py - TAB_H, 64, TAB_H, parent != null ? "‹ Menu" : "Fechar ✕", this::onClose));
        if (spells != null) {
            tabSpells = addRenderableWidget(new Flat(px, py - TAB_H, 64, TAB_H, "Magias", () -> openTab(true)));
            tabSkills = addRenderableWidget(new Flat(px + 66, py - TAB_H, 64, TAB_H, "Técnicas", () -> openTab(false)));
        }

        bodyY = py + HEADER_H + 5;
        bodyBottom = py + ph - 16;
        lx = px + 8;
        lw = Mth.clamp(pw * 36 / 100, 118, 190);
        rx = lx + lw + 6;
        rw = px + pw - 8 - rx;
        rowH = Mth.clamp((bodyBottom - bodyY - 20) / BRANCHES.size(), 25, 40);
        evolveY = bodyY + 50;
        skillsY = evolveY + 33;

        evolve = addRenderableWidget(new Flat(rx + rw - 82, evolveY, 76, 15, "Evoluir ramo", this::evolve));
        for (int i = 0; i < 3; i++) {
            int row = i, y = skillsY + i * SKILL_H + (SKILL_H - BTN) / 2;
            minus.add(addRenderableWidget(new Flat(rx + rw - 6 - 2 * BTN - 2, y, BTN, BTN, "-", () -> change(row, false))));
            plus.add(addRenderableWidget(new Flat(rx + rw - 6 - BTN, y, BTN, BTN, "+", () -> change(row, true))));
        }
        if (spells != null) {
            spells.layout(px, pw, bodyY, bodyBottom);
            spells.widgets().forEach(this::addRenderableWidget);
        }
        refresh();
        if (openedAt < 0) {
            openedAt = Util.getMillis();
            click(1.6f);
        }
    }

    boolean spellsTab() {
        return spellsTab;
    }

    private void openTab(boolean toSpells) {
        if (spells == null || spellsTab == toSpells) return;
        spellsTab = lastSpells = toSpells;
        selectAt = Util.getMillis();
        click(1.3f);
        spells.refresh();
        refresh();
    }

    private Branch current() {
        return BRANCHES.get(branch);
    }

    private static int level(Branch b) {
        return ArcanaCompat.level(b.getter());
    }

    private static int level(Skill s) {
        return ArcanaCompat.level(s.getter());
    }

    /** Nível do ramo que o próximo nível da habilidade pede; -1 = já está no máximo. */
    private static int nextRequirement(Skill s) {
        int[] req = ArcanaCompat.requirements(s.id());
        int lv = level(s);
        return lv < req.length ? req[lv] : -1;
    }

    private int playerXp() {
        return minecraft == null || minecraft.player == null ? 0 : minecraft.player.experienceLevel;
    }

    @Override
    public void tick() {
        refresh();
        if (spells != null) spells.tick();
    }

    /** Relê o que o servidor mandou e liga/desliga os botões. */
    private void refresh() {
        if (minecraft == null || minecraft.player == null) return;
        totalMana = ArcanaCompat.totalMana(minecraft.player);
        Branch b = current();
        int lv = level(b);
        evolve.active = lv < MAX && playerXp() >= ArcanaCompat.xpCost(lv) && totalMana >= ArcanaCompat.manaCost(lv);
        evolve.setMessage(Component.literal(lv >= MAX ? "Máximo" : "Evoluir ramo"));
        for (int i = 0; i < b.skills().size(); i++) {
            Skill s = b.skills().get(i);
            int need = nextRequirement(s);
            minus.get(i).active = level(s) > 0;
            plus.get(i).active = need >= 0 && lv >= need;
        }
        evolve.visible = !spellsTab;
        minus.forEach(w -> w.visible = !spellsTab);
        plus.forEach(w -> w.visible = !spellsTab);
        if (spells != null) {
            tabSpells.selected = spellsTab;
            tabSkills.selected = !spellsTab;
        }
    }

    private void select(int i) {
        if (i == branch) return;
        branch = lastBranch = i;
        focused = 0;
        selectAt = Util.getMillis();
        click(1.2f);
        refresh();
    }

    private void evolve() {
        if (!evolve.active) return;
        click(1.5f);
        ArcanaCompat.send(current().action());
    }

    private void change(int row, boolean up) {
        focused = row;
        click(up ? 1.5f : 1.1f);
        ArcanaCompat.send((up ? "UPGRADE_" : "DOWNGRADE_") + current().skills().get(row).id());
    }

    void click(float pitch) {
        if (minecraft != null)
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), pitch, 0.4f));
    }

    // ---------------------------------------------------------------- desenho

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        theme();
        renderBackground(g);
        long now = Util.getMillis();
        dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float scale = 0.92f + 0.08f * ease(Mth.clamp((now - openedAt) / 220f, 0f, 1f));
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f, 0f);
        g.pose().scale(scale, scale, 1f);
        g.pose().translate(-width / 2f, -height / 2f, 0f);

        g.fill(px + 3, py + 3, px + pw + 3, py + ph + 3, 0x30000000);
        round(g, px, py, pw, ph, PANEL);
        g.fill(px, py, px + pw, py + HEADER_H, HEADER);
        g.fill(px + 6, py + HEADER_H, px + pw - 6, py + HEADER_H + 1, LINE);
        drawHeader(g);
        float slide = 1f - ease(Mth.clamp((now - selectAt) / 180f, 0f, 1f));
        g.pose().pushPose();
        g.pose().translate(slide * 10f, 0f, 0f);
        List<Component> tip;
        if (spellsTab) {
            spells.render(g, mx, my);
            tip = spells.tooltip(mx, my);
        } else {
            drawBranches(g, mx, my);
            tip = drawDetail(g, mx, my);
        }
        g.pose().popPose();
        fit(g, spellsTab ? spells.hint() : "Técnicas do corpo, pagas com mana  •  Enter: evoluir o ramo" + (spells != null ? "  •  Tab: magias" : ""), px + 8, py + ph - 12, pw - 16, DIM, true);
        // Os botões entram na mesma escala do painel, para não se soltarem dele na abertura.
        super.render(g, mx, my, pt);
        g.pose().popPose();
        if (tip != null) g.renderComponentTooltip(font, tip, mx, my);
    }

    private void drawHeader(GuiGraphics g) {
        int x = px + 10, y = py + 8;
        if (minecraft != null && minecraft.player != null) {
            g.fill(x - 1, y - 1, x + 25, y + 25, LINE);
            PlayerFaceRenderer.draw(g, minecraft.player.getSkinTextureLocation(), x, y, 24);
            g.drawString(font, minecraft.player.getGameProfile().getName(), x + 32, y + 1, TEXT, false);
        }
        g.pose().pushPose();
        g.pose().translate(x + 32, y + 12, 0);
        g.pose().scale(1.25f, 1.25f, 1f);
        g.drawString(font, spellsTab ? "Grimório" : "Técnicas de mana", 0, 0, GOLD, false);
        g.pose().popPose();

        String xp = spellsTab ? spells.summary() : "Níveis nos ramos: " + BRANCHES.stream().mapToInt(SaoMagicScreen::level).sum();
        int xpColor = spellsTab ? BLUE : GREEN;
        int w = font.width(xp) + 10, right = px + pw - 10;
        round(g, right - w, y, w, 13, WHITE);
        g.fill(right - w, y + 12, right, y + 13, xpColor);
        g.drawString(font, xp, right - w + 5, y + 3, xpColor, false);

        float[] mana = ArcanaCompat.mana();
        if (mana == null) return;
        float target = Mth.clamp(mana[0] / mana[1], 0f, 1f);
        shownMana = shownMana < 0 ? target : approach(shownMana, target);
        int bx = px + 10, bw = pw - 20, by = py + HEADER_H - 10, fill = Math.round(bw * shownMana);
        g.fill(bx, by, bx + bw, by + 4, BAR_BG);
        g.fill(bx, by, bx + fill, by + 4, MANA);
        g.fill(bx, by, bx + fill, by + 1, MANA2);
        String text = "Mana " + (int) mana[0] + " / " + (int) mana[1];
        g.drawString(font, text, px + pw - 10 - font.width(text), by - 10, DIM, false);
    }

    private int rowY(int i) {
        return bodyY + 18 + i * rowH;
    }

    /** Coluna da esquerda: os 4 ramos, com o nível e a barra de cada um. */
    private void drawBranches(GuiGraphics g, int mx, int my) {
        round(g, lx, bodyY, lw, bodyBottom - bodyY, WHITE);
        g.drawString(font, "Ramos", lx + 6, bodyY + 5, GOLD, false);
        g.fill(lx + 4, bodyY + 15, lx + lw - 4, bodyY + 16, LINE);

        float targetY = rowY(branch);
        barY = barY < 0 ? targetY : approach(barY, targetY);
        int sy = Math.round(barY);
        g.fill(lx + 2, sy, lx + lw - 2, sy + rowH, SELECT);
        g.fill(lx + 2, sy, lx + 4, sy + rowH, ACCENT);
        for (int i = 0; i < BRANCHES.size(); i++) {
            Branch b = BRANCHES.get(i);
            int y = rowY(i), lv = level(b);
            rowHover[i] = approach(rowHover[i], branchAt(mx, my) == i && i != branch ? 1f : 0f);
            if (rowHover[i] > 0.02f) g.fill(lx + 2, y, lx + lw - 2, y + rowH, (Math.round(0x40 * rowHover[i]) << 24) | ACCENT & 0xFFFFFF);
            int top = y + (rowH - 22) / 2;
            icon(g, b.id(), lx + 7, top, 20, b.color());
            String value = String.valueOf(lv);
            int right = lx + lw - 7, tx = lx + 32;
            g.drawString(font, value, right - font.width(value), top + 2, lv > 0 ? TEXT : DIM, false);
            fit(g, t(b.name()), tx, top + 2, right - font.width(value) - 4 - tx, TEXT, false);
            g.fill(tx, top + 15, right, top + 18, BAR_BG);
            g.fill(tx, top + 15, tx + Math.round((right - tx) * Math.min(1f, lv / (float) MAX)), top + 18, b.color());
        }
    }

    private int branchAt(double mx, double my) {
        if (mx < lx || mx >= lx + lw || my < rowY(0)) return -1;
        int i = (int) ((my - rowY(0)) / rowH);
        return i < BRANCHES.size() ? i : -1;
    }

    /** Coluna da direita: bônus e custo do ramo, as habilidades e a descrição da que está em foco. */
    private List<Component> drawDetail(GuiGraphics g, int mx, int my) {
        Branch b = current();
        int lv = level(b), next = Math.min(MAX, lv + 1), right = rx + rw - 6;
        round(g, rx, bodyY, rw, bodyBottom - bodyY, WHITE);

        icon(g, b.id(), rx + 6, bodyY + 5, 20, b.color());
        fit(g, t(b.name()), rx + 32, bodyY + 6, right - rx - 32, TEXT, false);
        fit(g, "Nível " + lv + " / " + MAX + "  •  " + rank(lv), rx + 32, bodyY + 16, right - rx - 32, DIM, false);

        int y = bodyY + 29;
        for (String[] bonus : bonuses(b.id(), lv, next)) {
            int x = right;
            if (lv < MAX) {
                x -= font.width(bonus[2]);
                g.drawString(font, bonus[2], x, y, bonus[1].equals(bonus[2]) ? TEXT : BLUE, false);
                x -= font.width(ARROW) + 4;
                g.drawString(font, ARROW, x, y, DIM, false);
                x -= 4;
            }
            x -= font.width(bonus[1]);
            g.drawString(font, bonus[1], x, y, lv < MAX ? DIM : TEXT, false);
            fit(g, bonus[0], rx + 6, y, x - 4 - rx - 6, TEXT, false);
            y += 10;
        }

        // Custo do próximo nível: verde/azul se dá para pagar, vermelho se falta.
        int maxW = evolve.getX() - 4 - (rx + 6);
        if (lv >= MAX) {
            fit(g, "Ramo no nível máximo", rx + 6, evolveY + 4, maxW, GOLD, false);
        } else {
            int xp = ArcanaCompat.xpCost(lv), mana = ArcanaCompat.manaCost(lv);
            // Hoje um ramo só custa mana; o XP aparece se o Epic Arcana voltar a cobrar
            if (xp > 0) fit(g, xp + " níveis de XP", rx + 6, evolveY - 1, maxW, playerXp() >= xp ? GREEN : RED, false);
            fit(g, mana + " de mana (você tem " + totalMana + ")", rx + 6, evolveY + (xp > 0 ? 9 : 4), maxW, totalMana >= mana ? BLUE : RED, false);
        }

        g.drawString(font, "Técnicas", rx + 6, skillsY - 12, GOLD, false);
        g.fill(rx + 4, skillsY - 2, rx + rw - 4, skillsY - 1, LINE);
        boolean overRow = false;
        for (int i = 0; i < b.skills().size(); i++) {
            Skill s = b.skills().get(i);
            int sy = skillsY + i * SKILL_H, have = level(s), max = s.levels().length, need = nextRequirement(s);
            if (mx >= rx && mx < rx + rw && my >= sy && my < sy + SKILL_H) {
                focused = i;
                overRow = mx < minus.get(i).getX() - 2;
            }
            if (focused == i) g.fill(rx + 2, sy, rx + rw - 2, sy + SKILL_H, SELECT);
            boolean open = have > 0 || lv >= need;
            icon(g, open ? s.icon() : "locked", rx + 6, sy + 2, 16, open ? b.color() : LINE);
            int nameW = minus.get(i).getX() - 6 - (rx + 28);
            fit(g, t(s.name()), rx + 28, sy + 2, nameW, open ? TEXT : DIM, false);
            String state = have >= max ? "Máximo" : "Nv " + have + "/" + max;
            if (need > lv) state += "  •  pede ramo " + need;
            fit(g, state, rx + 28, sy + 12, nameW, have >= max ? GOLD : need > lv ? RED : DIM, false);
        }

        // Descrição da habilidade em foco; se não couber embaixo, vai num tooltip.
        Skill s = b.skills().get(focused);
        List<Component> text = describe(s, lv);
        int dy = skillsY + b.skills().size() * SKILL_H + 4, lines = 0;
        for (Component c : text) lines += font.split(FormattedText.of(c.getString()), rw - 12).size();
        if (dy + lines * 10 > bodyBottom - 2) {
            if (!overRow) return null;
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal(t(s.name())).withStyle(ChatFormatting.GOLD));
            for (Component c : text)
                for (FormattedText part : font.getSplitter().splitLines(c, 220, c.getStyle()))
                    tip.add(Component.literal(part.getString()));
            return tip;
        }
        int[] colors = {DIM, TEXT, BLUE};
        for (int i = 0; i < text.size(); i++) {
            String line = text.get(i).getString();
            int color = line.startsWith("Agora") ? TEXT : i == 0 ? DIM : line.startsWith("Pede") ? RED : colors[2];
            for (FormattedCharSequence part : font.split(FormattedText.of(line), rw - 12)) {
                g.drawString(font, part, rx + 6, dy, color, false);
                dy += 10;
            }
        }
        return null;
    }

    private static List<Component> describe(Skill s, int branchLevel) {
        List<Component> out = new ArrayList<>();
        int have = level(s), need = nextRequirement(s);
        out.add(Component.literal(t(s.desc())));
        if (have > 0 && have <= s.levels().length) out.add(Component.literal("Agora: " + effect(s, have - 1)));
        if (have < s.levels().length) out.add(Component.literal("Próximo: " + effect(s, have)));
        if (need > branchLevel) out.add(Component.literal("Pede o ramo no nível " + need + "."));
        return out;
    }

    /** O texto do nível sem o "Nv3:" da frente nem os enfeites do Grimório. */
    private static String effect(Skill s, int i) {
        return t(s.levels()[i]).replaceFirst("^\\s*(Nv|Lv)\\.?\\s*\\d+\\s*:\\s*", "").replace("✦", "").trim();
    }

    /** {nome, agora, no próximo nível}: as mesmas contas do Epic Arcana. */
    private static List<String[]> bonuses(String id, int lv, int next) {
        return switch (id) {
            case "flow" -> List.<String[]>of(new String[]{"Custo de mana", "-" + num(lv * 0.5f) + "%", "-" + num(next * 0.5f) + "%"});
            case "power" -> List.of(new String[]{"Dano mágico fixo", "+" + num(lv * 0.1f), "+" + num(next * 0.1f)},
                    new String[]{"Empurrão", "+" + num(lv * 0.02f), "+" + num(next * 0.02f)});
            case "body" -> List.of(new String[]{"Resistência da armadura", "+" + num(lv * 0.1f), "+" + num(next * 0.1f)},
                    new String[]{"Dano de queda", "-" + lv + "%", "-" + next + "%"});
            default -> List.of(new String[]{"Tempo de conjuração", "-" + num(lv * 0.4f) + "%", "-" + num(next * 0.4f) + "%"},
                    new String[]{"Espaços do exército", "+" + lv / 25, "+" + next / 25});
        };
    }

    private static String num(float v) {
        String s = String.format(Locale.ROOT, "%.2f", v);
        return s.endsWith("0") ? s.substring(0, s.length() - 1) : s;
    }

    private static String rank(int lv) {
        return t(lv >= 50 ? "mestre_supremo" : lv >= 40 ? "grao_mestre" : lv >= 30 ? "especialista"
                : lv >= 20 ? "adepto" : lv >= 10 ? "praticante" : lv >= 1 ? "iniciado" : "novato");
    }

    /** Texto do próprio Epic Arcana, sem as cores dele (feitas para fundo escuro). */
    private static String t(String key) {
        String s = ChatFormatting.stripFormatting(I18n.get(K + key));
        return s == null ? key : s.trim();
    }

    /** Ícone do Epic Arcana numa plaquinha escura: ele foi desenhado para fundo escuro. */
    private static void icon(GuiGraphics g, String name, int x, int y, int size, int color) {
        round(g, x - 1, y - 1, size + 2, size + 2, color);
        g.fill(x, y, x + size, y + size, TILE);
        g.blit(new ResourceLocation("grimal", "textures/gui/skill/" + name + ".png"), x, y, size, size, 0f, 0f, 20, 20, 20, 20);
    }

    /** Encolhe até 70% para caber; se nem assim couber, corta com "…". */
    void fit(GuiGraphics g, String text, int x, int y, int maxW, int color, boolean center) {
        if (maxW <= 0) return;
        int w = font.width(text);
        float scale = w <= maxW ? 1f : Math.max(0.7f, (float) maxW / w);
        String shown = w * scale <= maxW + 0.5f ? text : font.plainSubstrByWidth(text, (int) (maxW / scale) - font.width("…")) + "…";
        g.pose().pushPose();
        g.pose().translate(center ? x + (maxW - font.width(shown) * scale) / 2f : x, y + (8 - 8 * scale) / 2f, 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, shown, 0, 0, color, false);
        g.pose().popPose();
    }

    static void round(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x + 1, y, x + w - 1, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private float approach(float current, float target) {
        return Mth.lerp(1f - (float) Math.exp(-dt * 15), current, target);
    }

    private static float ease(float t) {
        float u = 1 - t;
        return 1 - u * u * u;
    }

    // ---------------------------------------------------------------- entrada

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        if (spellsTab) return spells.clicked(mx, my, button);
        int i = button == 0 ? branchAt(mx, my) : -1;
        if (i < 0) return false;
        select(i);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (spellsTab) return spells.scrolled(mx, my, delta) || super.mouseScrolled(mx, my, delta);
        if (mx < lx || mx >= lx + lw) return super.mouseScrolled(mx, my, delta);
        select(Math.floorMod(branch + (delta < 0 ? 1 : -1), BRANCHES.size()));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_TAB && spells != null) {
            openTab(!spellsTab);
            return true;
        }
        if (spellsTab) return spells.key(key) || super.keyPressed(key, scan, mods);
        switch (key) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> select(Math.floorMod(branch - 1, BRANCHES.size()));
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> select(Math.floorMod(branch + 1, BRANCHES.size()));
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> evolve();
            default -> {
                return super.keyPressed(key, scan, mods);
            }
        }
        return true;
    }

    @Override
    public void onClose() {
        click(0.9f);
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Botão chapado, igual ao da tela de Atributos. */
    static final class Flat extends AbstractButton {
        private final Runnable action;
        /** A aba aberta. */
        boolean selected;

        Flat(int x, int y, int w, int h, String label, Runnable action) {
            super(x, y, w, h, Component.literal(label));
            this.action = action;
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        public void playDownSound(net.minecraft.client.sounds.SoundManager sounds) {
            // cada ação já toca o seu som
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, !active ? DISABLED : selected ? SELECT : isHovered() ? HOVER : WHITE);
            g.fill(x, y + height - 1, x + width, y + height, active ? ACCENT : LINE);
            var font = net.minecraft.client.Minecraft.getInstance().font;
            String text = getMessage().getString();
            float scale = Math.min(1f, (width - 4f) / Math.max(1, font.width(text)));
            g.pose().pushPose();
            g.pose().translate(x + (width - font.width(text) * scale) / 2f, y + (height - 8 * scale) / 2f, 0);
            g.pose().scale(scale, scale, 1f);
            g.drawString(font, text, 0, 0, active ? TEXT : DIM, false);
            g.pose().popPose();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
