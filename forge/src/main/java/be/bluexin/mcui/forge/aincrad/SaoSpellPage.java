package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.themes.loader.ThemePalette;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

import static be.bluexin.mcui.forge.aincrad.SaoMagicScreen.*;

/**
 * O grimório da tela de magia: à esquerda os grupos (magias comuns pelo custo, especiais, pergaminhos e chefes); à direita as do
 * grupo escolhido, com o que fazem, a mana máxima que pedem e, passo a passo, como fazer, encontrar ou comprar cada uma, ou o
 * ritual das especiais. Embaixo, as rodas de magias, golpes de espada e especiais para montar.
 */
final class SaoSpellPage {
    private static final int TILE_SIZE = 24, PITCH = 30, SLOT = 18, SLOT_PITCH = 20, STRIP_ROW = 21;
    /** Pelo número do grupo; o 0, dos chefes, fica no fim da lista. */
    private static final String[] MARKS = {"★", "I", "II", "III", "✦", "✎"};
    private static final String[] NAMES = {"Chefes", "Iniciais", "Médias", "Altas", "Especiais", "Pergaminhos"};
    private static final String[] TITLES = {"Golpes de chefe", "Magias iniciais", "Magias médias", "Magias altas", "Especiais", "Pergaminhos de uso único"};
    private static final int[] COLORS = {0xFFC23B3B, 0xFF36B560, 0xFF2ABFD8, 0xFF3A8DFF, 0xFFB04AE0, 0xFFB37400};
    /** Largura da coluna com o título de cada passo ("Encontrar"). */
    private static final int STEP_TITLE = 58;

    /** Lembrados entre aberturas da tela. */
    private static int group = 1, focused;

    private final SaoMagicScreen screen;
    private final Flat equip, eye;
    private int lx, lw, rx, rw, top, bottom, bodyBottom, rowH, stripY, tilesPerRow;
    /** Canto de cada espaço das rodas e onde fica a tecla de cada roda. */
    private int[] slotX = {}, slotY = {};
    private final java.util.Map<String, int[]> wheelAt = new java.util.LinkedHashMap<>();
    private int stripRows = 1;
    private int maxMana;
    private int[] bands = {100, 250};
    /** Os ingredientes desenhados, para a dica do mouse. */
    private record Shown(int x, int y, ItemStack stack) {}
    private final List<Shown> ingredients = new java.util.ArrayList<>();
    /** Rolagem do texto da magia, quando ele não cabe: a posição, o máximo e a que magia ela pertence. */
    private int detailScroll, detailMax;
    private String detailOf = "";
    private List<ArcanaCompat.Spell> all = List.of(), shown = List.of();
    private List<ArcanaCompat.Slot> slots = List.of();
    private int refreshIn;

    SaoSpellPage(SaoMagicScreen screen) {
        this.screen = screen;
        equip = new Flat(0, 0, 74, 15, "Equipar", this::toggleEquip);
        eye = new Flat(0, 0, 74, 15, "", this::useEye);
    }

    /** A tecla que usa a habilidade de uma roda ou, com "_wheel" no fim, a que abre a roda, como o jogador as configurou. */
    private static String key(String wheel) {
        String name = "key.grimal." + wheel;
        for (var k : Minecraft.getInstance().options.keyMappings) {
            if (k.getName().equals(name) && !k.isUnbound()) return k.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
        }
        if (wheel.endsWith("_wheel")) return "Shift + " + key(wheel.replace("_wheel", ""));
        return switch (wheel) {
            case "special" -> "N";
            case "sword" -> ",";
            default -> "M";
        };
    }

    List<Flat> widgets() {
        return List.of(equip, eye);
    }

    void layout(int px, int pw, int bodyY, int bodyBottom) {
        lx = px + 8;
        lw = net.minecraft.util.Mth.clamp(pw * 30 / 100, 96, 160);
        rx = lx + lw + 6;
        rw = px + pw - 8 - rx;
        top = bodyY;
        this.bodyBottom = bodyBottom;
        tilesPerRow = Math.max(1, (rw - 10) / PITCH);
        refresh();
    }

    /** Largura de uma roda na faixa: a tecla e os espaços. */
    private int wheelWidth(String wheel) {
        int n = (int) slots.stream().filter(s -> s.wheel().equals(wheel)).count();
        return n == 0 ? 0 : Minecraft.getInstance().font.width(key(wheel)) + 5 + n * SLOT_PITCH;
    }

    /** Põe as rodas numa linha ou, sem largura para as três, os golpes de espada numa segunda. O resto da página se ajusta. */
    private void place() {
        int spell = wheelWidth("spell"), sword = wheelWidth("sword"), special = wheelWidth("special");
        int left = lx + 7, right = rx + rw - 2;
        boolean oneRow = sword == 0 || spell + sword + special + 20 <= right - left;
        stripRows = oneRow ? 1 : 2;
        int stripH = 3 + stripRows * STRIP_ROW;
        bottom = bodyBottom - (slots.isEmpty() ? 0 : stripH + 4);
        stripY = bottom + 4;
        rowH = (bottom - top - 4) / MARKS.length;
        equip.setPosition(rx + rw - 80, bottom - 20);
        eye.setPosition(rx + rw - 80 - 78, bottom - 20);
        wheelAt.clear();
        wheelAt.put("spell", new int[]{left, stripY + 3});
        wheelAt.put("sword", oneRow ? new int[]{left + spell + (right - left - spell - sword - special) / 2, stripY + 3} : new int[]{left, stripY + 3 + STRIP_ROW});
        wheelAt.put("special", new int[]{right - special, stripY + 3});
        slotX = new int[slots.size()];
        slotY = new int[slots.size()];
        java.util.Map<String, Integer> count = new java.util.HashMap<>();
        for (int i = 0; i < slots.size(); i++) {
            String wheel = slots.get(i).wheel();
            int n = count.merge(wheel, 1, Integer::sum) - 1;
            slotX[i] = wheelAt.get(wheel)[0] + Minecraft.getInstance().font.width(key(wheel)) + 5 + n * SLOT_PITCH;
            slotY[i] = wheelAt.get(wheel)[1];
        }
    }

    void tick() {
        if (--refreshIn <= 0) refresh();
    }

    void refresh() {
        refreshIn = 5;
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        float[] mana = ArcanaCompat.mana();
        maxMana = mana == null ? 0 : (int) mana[1];
        bands = ArcanaCompat.bands();
        all = ArcanaCompat.spells(player);
        slots = ArcanaCompat.slots(player);
        place();
        choose(group, focused);
    }

    private void choose(int newGroup, int index) {
        group = newGroup;
        shown = all.stream().filter(s -> s.group() == group).toList();
        focused = net.minecraft.util.Mth.clamp(index, 0, Math.max(0, shown.size() - 1));
        buttons();
    }

    private ArcanaCompat.Spell focus() {
        return shown.isEmpty() ? null : shown.get(focused);
    }

    /** A mana máxima do jogador cobre a magia. */
    private boolean reach(ArcanaCompat.Spell s) {
        return s.need() <= maxMana;
    }

    private ArcanaCompat.Slot slotOf(ArcanaCompat.Spell s) {
        return s.id().isEmpty() ? null : slots.stream().filter(o -> o.skill().equals(s.id())).findFirst().orElse(null);
    }

    private boolean fits(ArcanaCompat.Spell s, ArcanaCompat.Slot slot) {
        return s.learned() && slot.wheel().equals(s.wheel());
    }

    private void buttons() {
        ArcanaCompat.Spell s = focus();
        equip.visible = eye.visible = false;
        if (s == null || !screen.spellsTab()) return;
        if (s.learned() && !slots.isEmpty()) {
            boolean on = slotOf(s) != null;
            boolean room = on || slots.stream().anyMatch(o -> fits(s, o) && o.skill().isEmpty() && o.cooldown() == 0);
            equip.visible = true;
            equip.active = room;
            equip.setMessage(Component.literal(on ? "Tirar da roda" : "Equipar"));
            // Espaço vazio que ainda não aceita troca: diz quanto falta
            int wait = slots.stream().filter(o -> fits(s, o) && o.skill().isEmpty()).mapToInt(ArcanaCompat.Slot::cooldown).min().orElse(0);
            equip.setTooltip(room ? null : Tooltip.create(Component.literal(wait > 0 ? "Espaço vazio livre em " + wait + "s."
                    : "Roda cheia: clique no espaço que quer trocar.")));
        }
        if (s.id().equals("grimal:eclipse_eye")) {
            var player = Minecraft.getInstance().player;
            int equipped = ArcanaCompat.eyes(player, true), carried = ArcanaCompat.eyes(player, false);
            eye.visible = equipped + carried > 0;
            eye.setMessage(Component.literal(equipped > 0 ? "Evoluir olhos" : "Implantar"));
            eye.setX(equip.visible ? equip.getX() - 78 : equip.getX());
        }
    }

    // ---------------------------------------------------------------- ações

    private void toggleEquip() {
        ArcanaCompat.Spell s = focus();
        if (s == null) return;
        ArcanaCompat.Slot on = slotOf(s);
        if (on != null) {
            screen.click(1.1f);
            ArcanaCompat.equip(on.name(), "");
        } else {
            slots.stream().filter(o -> fits(s, o) && o.skill().isEmpty() && o.cooldown() == 0).findFirst().ifPresent(o -> {
                screen.click(1.5f);
                ArcanaCompat.equip(o.name(), s.id());
            });
        }
        refreshIn = 2;
    }

    private void useEye() {
        screen.click(1.4f);
        if (ArcanaCompat.eyes(Minecraft.getInstance().player, true) > 0) ArcanaCompat.openEyes(screen);
        else ArcanaCompat.awakenEye();
        refreshIn = 2;
    }

    boolean clicked(double mx, double my, int button) {
        int t = groupAt(mx, my), i = tileAt(mx, my), slot = slotAt(mx, my);
        if (slot >= 0) {
            ArcanaCompat.Slot o = slots.get(slot);
            ArcanaCompat.Spell s = focus();
            if (button == 1) {
                if (o.skill().isEmpty()) return true;
                screen.click(1.1f);
                ArcanaCompat.equip(o.name(), "");
            } else if (!o.skill().isEmpty() && (s == null || !fits(s, o) || slotOf(s) != null)) {
                show(o.skill()); // a escolhida não vai para cá: mostra a que está no espaço
            } else if (s != null && fits(s, o)) {
                screen.click(1.5f);
                ArcanaCompat.equip(o.name(), s.id());
            }
            refreshIn = 2;
            return true;
        }
        if (button != 0) return false;
        if (t >= 0) {
            if (t != group) {
                screen.click(1.2f);
                choose(t, 0);
            }
            return true;
        }
        if (i < 0) return false;
        if (i != focused) {
            screen.click(1.3f);
            choose(group, i);
        }
        return true;
    }

    private void show(String id) {
        for (ArcanaCompat.Spell s : all) {
            if (!s.id().equals(id)) continue;
            screen.click(1.3f);
            choose(s.group(), 0);
            choose(group, shown.indexOf(s));
            return;
        }
    }

    boolean scrolled(double mx, double my, double delta) {
        if (mx >= rx && mx < rx + rw && my >= top && my < bottom && detailMax > 0) {
            detailScroll = net.minecraft.util.Mth.clamp(detailScroll - (int) Math.signum(delta) * 20, 0, detailMax);
            return true;
        }
        if (mx < lx || mx >= lx + lw || my < top || my >= bottom) return false;
        stepGroup(delta < 0 ? 1 : -1);
        return true;
    }

    private void stepGroup(int by) {
        screen.click(1.2f);
        choose(groupOf(Math.floorMod(rowOf(group) + by, MARKS.length)), 0);
    }

    boolean key(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_W -> stepGroup(-1);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_S -> stepGroup(1);
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> choose(group, focused - 1);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> choose(group, focused + 1);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (equip.visible && equip.active) toggleEquip();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- posições

    /** Os grupos em ordem e, no fim, os golpes de chefe (grupo 0). */
    private static int groupOf(int row) {
        return row == MARKS.length - 1 ? 0 : row + 1;
    }

    private static int rowOf(int t) {
        return t == 0 ? MARKS.length - 1 : t - 1;
    }

    private int groupAt(double mx, double my) {
        if (mx < lx || mx >= lx + lw || my < top + 2) return -1;
        int row = (int) ((my - top - 2) / rowH);
        return row < MARKS.length ? groupOf(row) : -1;
    }

    private int tileX(int i) {
        return rx + 8 + i % tilesPerRow * PITCH;
    }

    private int tileY(int i) {
        return top + 21 + i / tilesPerRow * PITCH;
    }

    private int tileAt(double mx, double my) {
        for (int i = 0; i < shown.size(); i++) {
            if (mx >= tileX(i) && mx < tileX(i) + TILE_SIZE && my >= tileY(i) && my < tileY(i) + TILE_SIZE) return i;
        }
        return -1;
    }

    private int slotAt(double mx, double my) {
        for (int i = 0; i < slotX.length; i++) {
            if (mx >= slotX[i] && mx < slotX[i] + SLOT && my >= slotY[i] && my < slotY[i] + SLOT) return i;
        }
        return -1;
    }

    // ---------------------------------------------------------------- desenho

    /** Texto e cor da caixa do canto do cabeçalho. */
    String summary() {
        return "Mana máxima " + maxMana;
    }

    /** A próxima magia que a mana máxima ainda não cobre. */
    String hint() {
        ArcanaCompat.Spell next = all.stream().filter(s -> !reach(s)).min(java.util.Comparator.comparingInt(ArcanaCompat.Spell::need)).orElse(null);
        if (next == null) return "Clique numa magia e depois num espaço da roda  •  Botão direito tira";
        return "Próxima: " + next.name() + " com " + next.need() + " de mana máxima  •  LV, Inteligência e usar magia aumentam";
    }

    void render(GuiGraphics g, int mx, int my) {
        drawGroups(g, mx, my);
        drawSpells(g, mx, my);
        if (!slots.isEmpty()) drawWheels(g, mx, my);
    }

    private String about(int t) {
        return switch (t) {
            case 0 -> "Vencendo cada um";
            case 1 -> "Até " + bands[0] + " de mana";
            case 2 -> "Até " + bands[1] + " de mana";
            case 3 -> "Mais de " + bands[1] + " de mana";
            case 4 -> "Por ritual";
            default -> "Sem aprender";
        };
    }

    /** Nas magias pelo custo: verde se a mana máxima cobre todas, dourado se cobre parte, vermelho se não cobre nenhuma. */
    private int reachColor(int t) {
        if (t < 1 || t > 3) return DIM;
        long total = all.stream().filter(s -> s.group() == t).count(), can = all.stream().filter(s -> s.group() == t && reach(s)).count();
        return can == total ? GREEN : can > 0 ? GOLD : RED;
    }

    private void drawGroups(GuiGraphics g, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        round(g, lx, top, lw, bottom - top, WHITE);
        for (int row = 0; row < MARKS.length; row++) {
            int t = groupOf(row), y = top + 2 + row * rowH, color = reachColor(t);
            if (t == group) {
                g.fill(lx + 2, y, lx + lw - 2, y + rowH, SELECT);
                g.fill(lx + 2, y, lx + 4, y + rowH, ACCENT);
            } else if (groupAt(mx, my) == t) {
                g.fill(lx + 2, y, lx + lw - 2, y + rowH, 0x40000000 | ACCENT & 0xFFFFFF);
            }
            int size = Math.min(18, rowH - 4), py = y + (rowH - size) / 2;
            round(g, lx + 7, py, size, size, color == RED ? LINE : COLORS[t]);
            g.drawString(font, MARKS[t], lx + 7 + (size - font.width(MARKS[t]) + 1) / 2, py + (size - 7) / 2, 0xFFFFFFFF, false);
            long can = all.stream().filter(s -> s.group() == t && !s.kind().equals("scroll")).count();
            long have = all.stream().filter(s -> s.group() == t && s.learned()).count();
            String count = t == 5 ? "" : have + "/" + can;
            int right = lx + lw - 7, tx = lx + 12 + size;
            boolean two = rowH >= 20;
            int ty = two ? y + (rowH - 19) / 2 : y + (rowH - 8) / 2;
            g.drawString(font, count, right - font.width(count), ty + (two ? 1 : 0), have == can ? GOLD : have > 0 ? TEXT : DIM, false);
            screen.fit(g, NAMES[t], tx, ty + (two ? 1 : 0), right - font.width(count) - 4 - tx, color == RED ? DIM : TEXT, false);
            if (two) screen.fit(g, about(t), tx, ty + 11, right - tx, color, false);
        }
    }

    private void drawSpells(GuiGraphics g, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        round(g, rx, top, rw, bottom - top, WHITE);
        String title = TITLES[group];
        g.drawString(font, title, rx + 6, top + 5, GOLD, false);
        long can = shown.stream().filter(this::reach).count();
        String state = switch (group) {
            case 0 -> "Cada vitória ensina de novo";
            case 4 -> "Não pedem nível: uma prova, um ritual e um preço";
            case 5 -> "Gastos ao usar";
            default -> can == shown.size() ? "Sua mana alcança todas" : can == 0 ? "Sua mana ainda não alcança" : "Sua mana alcança " + can + " de " + shown.size();
        };
        screen.fit(g, state, rx + 12 + font.width(title), top + 5, rw - 20 - font.width(title), reachColor(group), false);
        g.fill(rx + 4, top + 15, rx + rw - 4, top + 16, LINE);
        int over = tileAt(mx, my);
        for (int i = 0; i < shown.size(); i++) {
            ArcanaCompat.Spell s = shown.get(i);
            int x = tileX(i), y = tileY(i);
            round(g, x - 2, y - 2, TILE_SIZE + 4, TILE_SIZE + 4, i == focused ? ACCENT : i == over ? HOVER : s.learned() ? GREEN : LINE);
            g.fill(x, y, x + TILE_SIZE, y + TILE_SIZE, TILE);
            picture(g, s, x + 1, y + 1, TILE_SIZE - 2);
            if (!reach(s)) {
                g.fill(x, y, x + TILE_SIZE, y + TILE_SIZE, ThemePalette.color(0xA8E4E4E4));
            } else if (!s.learned() && !s.kind().equals("scroll")) {
                g.fill(x, y, x + TILE_SIZE, y + TILE_SIZE, ThemePalette.color(0x70E4E4E4));
            }
            if (slotOf(s) != null) {
                String n = slotOf(s).label();
                mark(g, n, x + TILE_SIZE - font.width(n), y + TILE_SIZE - 7);
            }
        }
        ingredients.clear();
        detailMax = 0;
        if (focus() != null) drawDetail(g, focus());
    }

    /** O próximo passo para usar a habilidade, com a tecla que o jogador configurou. */
    private String usage(ArcanaCompat.Spell s) {
        if (s.kind().equals("scroll") || slots.isEmpty()) return "";
        String key = key(s.wheel()), open = key(s.wheel() + "_wheel");
        if (!s.learned()) return "Depois: equipe aqui, escolha com " + open + " e use com " + key + ".";
        if (slotOf(s) == null) return "Para usar: clique em Equipar.";
        return "Para usar: segure " + open + ", aponte e solte para escolher. Depois, " + key + " usa.";
    }

    private void drawDetail(GuiGraphics g, ArcanaCompat.Spell s) {
        Font font = Minecraft.getInstance().font;
        int x = rx + 6, w = rw - 12, y = tileY(Math.max(0, shown.size() - 1)) + PITCH + 1;
        boolean reach = reach(s), scroll = s.kind().equals("scroll"), special = s.kind().equals("special");
        g.fill(rx + 4, y - 4, rx + rw - 4, y - 3, LINE);
        boolean proven = s.steps().stream().allMatch(step -> !Boolean.FALSE.equals(step.done()));
        String state = scroll ? "Pergaminho" : !reach ? "Faltam " + (s.need() - maxMana) + " de mana máxima" : s.learned() ? "Aprendida"
                : special ? proven ? "Falta o ritual" : "Falta a prova" : "Falta aprender";
        int color = scroll ? DIM : !reach ? RED : s.learned() ? GREEN : BLUE;
        g.drawString(font, state, rx + rw - 6 - font.width(state), y, color, false);
        screen.fit(g, s.name(), x, y, w - font.width(state) - 6, TEXT, false);
        y += 11;
        if (!scroll) {
            String stats = s.kind().equals("special") ? "Especial (" + key("special") + ")"
                    // Golpe de chefe feito de mana: fica na roda de espada, mas gasta mana
                    : s.wheel().equals("sword") && s.cost() <= 0 ? "Estamina " + String.format(Locale.ROOT, "%.1f", s.stamina()).replace(".0", "").replace('.', ',') : "Mana " + s.cost();
            if (s.cast() > 0) stats += "  •  conjura em " + String.format(Locale.ROOT, "%.1f", s.cast()).replace('.', ',') + "s";
            if (s.cooldown() > 0) stats += "  •  recarga " + s.cooldown() + "s";
            screen.fit(g, stats, x, y, w, BLUE, false);
            y += 11;
        }
        int limit = bottom - (equip.visible || eye.visible ? 23 : 4);
        // Para quem não tem a magia vem logo como consegui-la; para quem tem, a maestria. A receita fica no fim: o pergaminho ainda
        // serve para o cajado e para ensinar os amigos. O que não couber rola com a roda do mouse
        if (!detailOf.equals(s.name())) {
            detailOf = s.name();
            detailScroll = 0;
        }
        int tw = w - 5, height = write(null, s, x, 0, tw, 0, 0);
        detailMax = Math.max(0, height - (limit - y));
        detailScroll = Math.min(detailScroll, detailMax);
        g.enableScissor(rx, y, rx + rw, limit);
        write(g, s, x, y - detailScroll, tw, y, limit);
        g.disableScissor();
        if (detailMax > 0) {
            int track = limit - y, bar = Math.max(10, track * track / height), at = y + (track - bar) * detailScroll / detailMax;
            g.fill(rx + rw - 5, y, rx + rw - 3, limit, LINE);
            g.fill(rx + rw - 5, at, rx + rw - 3, at + bar, ACCENT);
        }
    }

    /** O texto da magia. Sem {@code g}, só mede; devolve onde terminou. {@code from} e {@code to}: a faixa visível. */
    private int write(GuiGraphics g, ArcanaCompat.Spell s, int x, int y, int w, int from, int to) {
        y = lines(g, s.description(), x, y, w, TEXT);
        if (s.learned()) {
            y = lines(g, usage(s), x, y, w, BLUE);
            y = lines(g, s.mastery(), x, y, w, GOLD);
        }
        List<ArcanaCompat.Step> steps = !s.learned() ? s.steps() : s.kind().equals("special") ? List.of() : s.steps().stream().filter(step -> !step.items().isEmpty()).toList();
        if (!steps.isEmpty()) {
            if (g != null) g.fill(x, y + 1, x + w, y + 2, LINE);
            y += 5;
            for (ArcanaCompat.Step step : steps) y = drawStep(g, step, x, y, w, from, to);
        }
        return s.learned() ? y : lines(g, usage(s), x, y + 1, w, BLUE);
    }

    private static int lines(GuiGraphics g, String text, int x, int y, int w, int color) {
        if (text.isEmpty()) return y;
        Font font = Minecraft.getInstance().font;
        for (FormattedCharSequence line : font.split(FormattedText.of(text), w)) {
            if (g != null) g.drawString(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    /** Um passo: o título à esquerda, o texto e os ingredientes à direita. Os ingredientes ficam ao lado do texto se couberem. */
    private int drawStep(GuiGraphics g, ArcanaCompat.Step step, int x, int y, int w, int from, int to) {
        Font font = Minecraft.getInstance().font;
        int tx = x + STEP_TITLE, icons = step.items().size() * 18;
        boolean beside = icons > 0 && font.width(step.text()) + 6 + icons <= w - STEP_TITLE;
        int color = step.done() == null ? TEXT : step.done() ? GREEN : RED, ty = beside ? y + 5 : y;
        if (g != null) screen.fit(g, step.title(), x, ty, STEP_TITLE - 4, GOLD, false);
        int end = lines(g, step.text(), tx, ty, w - STEP_TITLE, color);
        if (icons == 0) return end + 2;
        int ix = beside ? tx + font.width(step.text()) + 6 : tx, iy = beside ? y : end;
        if (g != null) for (ItemStack stack : step.items()) {
            g.fill(ix, iy, ix + 17, iy + 17, TILE);
            g.renderFakeItem(stack, ix, iy);
            if (iy >= from && iy + 17 <= to) ingredients.add(new Shown(ix, iy, stack));
            ix += 18;
        }
        return iy + 20;
    }

    private void drawWheels(GuiGraphics g, int mx, int my) {
        Font font = Minecraft.getInstance().font;
        round(g, lx, stripY, rx + rw - lx, 3 + stripRows * STRIP_ROW, WHITE);
        ArcanaCompat.Spell s = focus();
        int over = slotAt(mx, my);
        wheelAt.forEach((wheel, at) -> {
            if (wheelWidth(wheel) > 0) g.drawString(font, key(wheel), at[0], at[1] + 5, GOLD, false);
        });
        for (int i = 0; i < slotX.length; i++) {
            ArcanaCompat.Slot o = slots.get(i);
            int x = slotX[i], y = slotY[i];
            boolean target = s != null && fits(s, o);
            round(g, x, y, SLOT, SLOT, i == over ? ACCENT : s != null && !s.id().isEmpty() && o.skill().equals(s.id()) ? GOLD : target ? ThemePalette.color(0xFFF3DDA4) : LINE);
            g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, o.skill().isEmpty() ? PANEL : TILE);
            if (o.skill().isEmpty()) g.drawString(font, o.label(), x + (SLOT - font.width(o.label()) + 1) / 2, y + 5, DIM, false);
            else if (o.icon() != null) blit(g, o.icon(), x + 1, y + 1, SLOT - 2);
            if (o.cooldown() > 0) {
                g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xA0101216);
                String n = String.valueOf(o.cooldown());
                g.drawString(font, n, x + (SLOT - font.width(n)) / 2, y + 5, 0xFFFFFFFF, false);
            }
        }
    }

    /** Dica do espaço sob o mouse, ou null. */
    List<Component> tooltip(double mx, double my) {
        for (Shown item : ingredients) {
            if (mx >= item.x() && mx < item.x() + 17 && my >= item.y() && my < item.y() + 17) return List.of(item.stack().getHoverName());
        }
        int i = slotAt(mx, my), t = tileAt(mx, my);
        if (i >= 0) {
            ArcanaCompat.Slot o = slots.get(i);
            String wheel = "Roda " + key(o.wheel()) + ", espaço " + o.label();
            if (o.skill().isEmpty()) return List.of(Component.literal(wheel + ": vazio"));
            return List.of(Component.literal(o.title()), Component.literal(wheel + ". Botão direito tira").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        return t < 0 ? null : List.of(Component.literal(shown.get(t).name()));
    }

    private static void mark(GuiGraphics g, String text, int x, int y) {
        Font font = Minecraft.getInstance().font;
        g.fill(x - 2, y - 2, x + font.width(text) + 1, y + 8, ACCENT);
        g.drawString(font, text, x, y, ThemePalette.onAccent(TEXT), false);
    }

    private static void picture(GuiGraphics g, ArcanaCompat.Spell s, int x, int y, int size) {
        if (s.icon() != null) {
            blit(g, s.icon(), x, y, size);
            return;
        }
        ItemStack stack = s.stack();
        g.renderFakeItem(stack, x + (size - 16) / 2, y + (size - 16) / 2);
    }

    private static void blit(GuiGraphics g, ResourceLocation icon, int x, int y, int size) {
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        g.blit(icon, x, y, size, size, 0f, 0f, 32, 32, 32, 32);
    }
}
