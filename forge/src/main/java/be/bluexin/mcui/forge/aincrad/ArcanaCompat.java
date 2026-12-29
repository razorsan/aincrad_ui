package be.bluexin.mcui.forge.aincrad;

import kotlin.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Ponte opcional com o Epic Arcana (mod id "grimal"), sem depender do jar dele. Lê a mana do cliente
 * (ClientManaData.getPlayerMana/getPlayerMaxMana) para a barra do HUD, esconde a barra própria dele
 * (camada "grimal:mana_hud") e alimenta a tela de magia no estilo SAO ({@link SaoMagicScreen}).
 * Se o mod faltar ou mudar, a ponte se desliga sozinha.
 */
public final class ArcanaCompat {
    private static final ResourceLocation MANA_OVERLAY = new ResourceLocation("grimal", "mana_hud");

    private static boolean tried, ok;
    private static Method getMana, getMaxMana;
    private static Constructor<?> treeScreen;

    private ArcanaCompat() {}

    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("grimal")) return false;
        try {
            Class<?> data = Class.forName("com.razor.grimal.mana.ClientManaData");
            getMana = data.getMethod("getPlayerMana");
            getMaxMana = data.getMethod("getPlayerMaxMana");
            ok = true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false;
        }
        try {
            treeScreen = Class.forName("com.razor.grimal.screen.SkillTreeScreen").getConstructor();
        } catch (ReflectiveOperationException | RuntimeException e) {
            treeScreen = null; // sem as telas, só fica a barra
        }
        return ok;
    }

    public static boolean present() {
        return init();
    }

    /** {atual, máxima}, ou null. */
    public static float[] mana() {
        if (!init() || Minecraft.getInstance().player == null) return null;
        try {
            int max = (Integer) getMaxMana.invoke(null);
            if (max <= 0) return null;
            return new float[]{(Integer) getMana.invoke(null), max};
        } catch (ReflectiveOperationException | RuntimeException e) {
            ok = false;
            return null;
        }
    }

    /** O botão Magia do menu SAO: abre direto a tela de magia. */
    public static List<Pair<String, Runnable>> menus() {
        if (!init() || treeScreen == null) return List.of();
        return List.of(new Pair<>("Magia", () -> open(ArcanaCompat::magicScreen)));
    }

    private interface ScreenFactory {
        Screen make() throws ReflectiveOperationException;
    }

    /** A tela SAO; se o Epic Arcana tiver mudado por dentro, a original dele. */
    private static Screen magicScreen() throws ReflectiveOperationException {
        return initSkills() ? new SaoMagicScreen(parent()) : (Screen) treeScreen.newInstance();
    }

    /** Para onde o "Menu" da tela de magia volta: a tela atual, menos inventários (que são fechados no servidor). */
    private static Screen parent() {
        Screen now = Minecraft.getInstance().screen;
        return now instanceof AbstractContainerScreen<?> || now instanceof SaoMagicScreen ? null : now;
    }

    private static void open(ScreenFactory factory) {
        try {
            Minecraft.getInstance().setScreen(factory.make());
        } catch (ReflectiveOperationException | RuntimeException e) {
            be.bluexin.mcui.Constants.LOG.warn("Epic Arcana: não abriu a tela de magia", e);
        }
    }

    /** A tecla e a aba do inventário do Epic Arcana também abrem a tela SAO no lugar do Grimório. */
    @SubscribeEvent
    public static void onOpening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        if (next == null || !init() || treeScreen == null || next.getClass() != treeScreen.getDeclaringClass()) return;
        if (initSkills()) event.setNewScreen(new SaoMagicScreen(parent()));
    }

    // ---------------------------------------------------------------- dados da tela de magia

    private static boolean skillsTried, skillsOk;
    private static Class<?> dataClass, packetClass;
    private static Class<? extends Enum> actionClass;
    private static Method totalMana, xpCost, manaCost, sendToServer, eyesEquipped, eyesCarried;
    private static Constructor<?> packet, awakenPacket, eyeScreen;

    @SuppressWarnings("unchecked")
    private static boolean initSkills() {
        if (skillsTried) return skillsOk;
        skillsTried = true;
        try {
            dataClass = Class.forName("com.razor.grimal.mana.ClientManaData");
            dataClass.getMethod("getMysticLevel");
            totalMana = Class.forName("com.razor.grimal.mana.GrimalManaManager").getMethod("getTotalAvailableMana", Player.class);
            Class<?> costs = Class.forName("com.razor.grimal.mana.PlayerMana");
            xpCost = costs.getMethod("getCategoryXpCost", int.class);
            manaCost = costs.getMethod("getCategoryManaCost", int.class, int.class);
            packetClass = Class.forName("com.razor.grimal.networking.packet.PacketSkillTreeAction");
            actionClass = (Class<? extends Enum>) Class.forName("com.razor.grimal.networking.packet.PacketSkillTreeAction$Action");
            packet = packetClass.getConstructor(actionClass);
            awakenPacket = Class.forName("com.razor.grimal.networking.packet.PacketAwakenEye").getConstructor();
            sendToServer = Class.forName("com.razor.grimal.networking.Messages").getMethod("sendToServer", Object.class);
            Class<?> eye = Class.forName("com.razor.grimal.item.ocular.CrimsonInsightEyeItem");
            eyesEquipped = eye.getMethod("countEquippedOcular", Player.class);
            eyesCarried = eye.getMethod("countInventoryOcular", Player.class);
            eyeScreen = Class.forName("com.razor.grimal.screen.EyeUpgradeScreen").getConstructor(Screen.class);
            skillsOk = true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            be.bluexin.mcui.Constants.LOG.warn("Epic Arcana mudou: fica a tela de magia original", e);
        }
        return skillsOk;
    }

    // ---------------------------------------------------------------- grimório (com.razor.grimal.client.GrimoireData)

    /** Um passo para conseguir a magia: o título ("Fazer"), o texto, os ingredientes na ordem e, nas provas, se já foi feita (null no resto). */
    record Step(String title, String text, List<ItemStack> items, Boolean done) {}

    /** Uma magia do grimório. {@code group}: 0 chefes, 1 a 3 magias pelo custo, 4 especiais, 5 pergaminhos. {@code need}: a mana máxima que pede. {@code kind}: spell, special, move (golpe de chefe que é magia), sword (golpe de chefe com a arma) ou scroll (só pergaminho, sem id). */
    record Spell(String id, String name, int group, String kind, boolean learned, ResourceLocation icon, ItemStack stack,
                 String description, String mastery, int cost, int need, float stamina, float cast, int cooldown, List<Step> steps) {
        /** A roda em que ela fica. */
        String wheel() {
            return kind.equals("special") || kind.equals("sword") ? kind : "spell";
        }
    }

    /** Um espaço de uma roda ({@code wheel}: spell, sword ou special), com o id da habilidade nele ("" = vazio). */
    record Slot(String name, String label, String wheel, String skill, String title, ResourceLocation icon, int cooldown) {}

    private static boolean grimoireTried, loadoutTried;
    private static Method grimoireBands, grimoireEntries, arcanaView, equipSkill, clearSlot;

    /** O Epic Arcana tem o grimório por mana máxima (com versões antigas ficam só os ramos). */
    static boolean grimoire() {
        if (!grimoireTried) {
            grimoireTried = true;
            try {
                Class<?> c = Class.forName("com.razor.grimal.client.GrimoireData");
                grimoireBands = c.getMethod("bands");
                grimoireEntries = c.getMethod("entries", Player.class);
            } catch (ReflectiveOperationException | LinkageError e) {
                grimoireEntries = null;
            }
        }
        return grimoireEntries != null;
    }

    /** {custo máximo das magias iniciais, custo máximo das médias}. */
    static int[] bands() {
        try {
            return (int[]) grimoireBands.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return new int[]{100, 250};
        }
    }

    static List<Spell> spells(Player p) {
        try {
            List<Spell> out = new java.util.ArrayList<>();
            for (Object o : (List<?>) grimoireEntries.invoke(null, p)) {
                java.util.Map<?, ?> m = (java.util.Map<?, ?>) o;
                List<Step> steps = new java.util.ArrayList<>();
                for (Object raw : (List<?>) m.get("steps")) {
                    java.util.Map<?, ?> step = (java.util.Map<?, ?>) raw;
                    @SuppressWarnings("unchecked") List<ItemStack> items = (List<ItemStack>) step.get("items");
                    steps.add(new Step((String) step.get("title"), (String) step.get("text"), items, (Boolean) step.get("done")));
                }
                out.add(new Spell((String) m.get("id"), (String) m.get("name"), (Integer) m.get("group"), (String) m.get("kind"), (Boolean) m.get("learned"),
                        (ResourceLocation) m.get("icon"), (ItemStack) m.get("stack"), (String) m.get("description"),
                        (String) m.get("mastery"), (Integer) m.get("cost"), (Integer) m.get("need"), (Float) m.get("stamina"), (Float) m.get("cast"), (Integer) m.get("cooldown"), steps));
            }
            return out;
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!grimoireFailed) be.bluexin.mcui.Constants.LOG.warn("Epic Arcana: grimório ilegível", e);
            grimoireFailed = true;
            return List.of();
        }
    }

    private static boolean grimoireFailed;

    /** Os espaços das rodas, na ordem magias, golpes e especiais, pelo Aincrad Market; vazio sem ele ou sem o Epic Fight. */
    static List<Slot> slots(Player p) {
        if (!loadoutTried) {
            loadoutTried = true;
            if (ModList.get().isLoaded("aincradmarket") && ModList.get().isLoaded("epicfight")) {
                try {
                    Class<?> client = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientLoadout");
                    equipSkill = client.getMethod("equip", String.class, String.class);
                    clearSlot = client.getMethod("clear", String.class);
                    arcanaView = Class.forName("io.github.raffasanttos.aincradmarket.compat.EpicFightLoadout").getMethod("clientArcanaView", Player.class);
                } catch (ReflectiveOperationException | LinkageError e) {
                    arcanaView = null; // mercado mais antigo
                }
            }
        }
        if (arcanaView == null) return List.of();
        try {
            List<Slot> out = new java.util.ArrayList<>();
            for (Object v : (List<?>) arcanaView.invoke(null, p)) {
                String name = (String) get(v, "slot");
                Object info = get(v, "equipped");
                String wheel = name.startsWith("GRIMAL_SPECIAL") ? "special" : name.startsWith("GRIMAL_SWORD") ? "sword" : "spell";
                out.add(new Slot(name, name.replaceAll("\\D", ""), wheel, info == null ? "" : (String) get(info, "id"),
                        info == null ? "" : (String) get(info, "name"), info == null ? null : (ResourceLocation) get(info, "icon"), (Integer) get(v, "cooldown")));
            }
            out.sort(java.util.Comparator.comparingInt(s -> List.of("spell", "sword", "special").indexOf(s.wheel())));
            return out;
        } catch (ReflectiveOperationException | RuntimeException e) {
            arcanaView = null;
            return List.of();
        }
    }

    private static Object get(Object record, String field) throws ReflectiveOperationException {
        return record.getClass().getMethod(field).invoke(record);
    }

    /** Equipa num espaço da roda, ou o esvazia com {@code skill} vazio. */
    static void equip(String slot, String skill) {
        try {
            if (skill.isEmpty()) clearSlot.invoke(null, slot);
            else equipSkill.invoke(null, slot, skill);
        } catch (ReflectiveOperationException | RuntimeException e) {
            be.bluexin.mcui.Constants.LOG.warn("Epic Arcana: não equipou {}", skill, e);
        }
    }

    private static int number(Method m, Object... args) {
        try {
            return ((Number) m.invoke(null, args)).intValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    private static final java.util.Map<String, Method> GETTERS = new java.util.HashMap<>();
    private static final java.util.Map<String, int[]> REQUIREMENTS = new java.util.HashMap<>();

    /** Nível de um ramo ou habilidade, pelo nome do getter no ClientManaData. */
    static int level(String getter) {
        Method m = GETTERS.computeIfAbsent(getter, k -> {
            try {
                return dataClass.getMethod(k);
            } catch (ReflectiveOperationException e) {
                return null;
            }
        });
        return m == null ? 0 : number(m);
    }

    /** Nível de ramo que cada nível da habilidade pede (REQ_x do pacote). */
    static int[] requirements(String skill) {
        return REQUIREMENTS.computeIfAbsent(skill, k -> {
            try {
                return (int[]) packetClass.getField("REQ_" + k).get(null);
            } catch (ReflectiveOperationException e) {
                return new int[0];
            }
        });
    }

    static int xpCost(int level) {
        return number(xpCost, level);
    }

    static int manaCost(int level) {
        float[] mana = mana();
        return number(manaCost, level, mana == null ? 0 : (int) mana[1]);
    }

    /** Mana pessoal mais a dos receptáculos, que também paga a evolução. */
    static int totalMana(Player p) {
        return number(totalMana, p);
    }

    static int eyes(Player p, boolean equipped) {
        return number(equipped ? eyesEquipped : eyesCarried, p);
    }

    @SuppressWarnings("unchecked")
    static void send(String action) {
        try {
            sendToServer.invoke(null, packet.newInstance(Enum.valueOf(actionClass, action)));
        } catch (ReflectiveOperationException | RuntimeException e) {
            be.bluexin.mcui.Constants.LOG.warn("Epic Arcana: ação {} não enviada", action, e);
        }
    }

    static void awakenEye() {
        try {
            sendToServer.invoke(null, awakenPacket.newInstance());
        } catch (ReflectiveOperationException | RuntimeException e) {
            be.bluexin.mcui.Constants.LOG.warn("Epic Arcana: não despertou o olho", e);
        }
    }

    static void openEyes(Screen back) {
        open(() -> (Screen) eyeScreen.newInstance(back));
    }

    /** Esconde a barra de mana do Epic Arcana enquanto a nossa estiver funcionando. */
    @SubscribeEvent
    public static void hideOwnBar(RenderGuiOverlayEvent.Pre event) {
        if (ok && MANA_OVERLAY.equals(event.getOverlay().id())) event.setCanceled(true);
    }
}
