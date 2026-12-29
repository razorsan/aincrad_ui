package be.bluexin.mcui.forge.aincrad;

import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Saldo em Col do Aincrad Market, lido por reflexão: o HUD não depende do mercado.
 * Sem o mercado instalado, {@link #available()} é false e nada aparece.
 */
public final class MarketCompat {
    private static final NumberFormat FMT = NumberFormat.getIntegerInstance(new Locale("pt", "BR"));
    private static Method balance;
    private static boolean checked;

    private MarketCompat() {}

    /** Mercado instalado e o saldo ligado na config. */
    public static boolean shown() {
        return be.bluexin.mcui.config.OptionCore.MARKET_BALANCE.isEnabled() && available();
    }

    public static boolean available() {
        if (!checked) {
            checked = true;
            if (ModList.get().isLoaded("aincradmarket")) {
                try {
                    balance = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientMarket").getMethod("balance");
                } catch (ReflectiveOperationException | LinkageError e) {
                    balance = null;
                }
            }
        }
        return balance != null;
    }

    public static long balance() {
        if (!available()) return 0;
        try {
            return (long) balance.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    // ---- Peso da armadura (client.WeightPanel) ----
    private static Method weight, weightColor, weightTip;
    private static boolean weightChecked;

    private static boolean weightReady() {
        if (!weightChecked) {
            weightChecked = true;
            if (ModList.get().isLoaded("aincradmarket")) {
                try {
                    Class<?> c = Class.forName("io.github.raffasanttos.aincradmarket.client.WeightPanel");
                    Method text = c.getMethod("summary", net.minecraft.world.entity.player.Player.class);
                    weightColor = c.getMethod("summaryColor", net.minecraft.world.entity.player.Player.class);
                    weightTip = c.getMethod("tooltip", net.minecraft.world.entity.player.Player.class);
                    weight = text;
                } catch (ReflectiveOperationException | LinkageError e) {
                    weight = null; // mercado mais antigo
                }
            }
        }
        return weight != null && net.minecraft.client.Minecraft.getInstance().player != null;
    }

    /** "50 / 80", ou vazio sem o mercado ou sem o Epic Fight. */
    public static String weight() {
        if (!weightReady()) return "";
        try {
            return (String) weight.invoke(null, net.minecraft.client.Minecraft.getInstance().player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "";
        }
    }

    public static int weightColor() {
        if (!weightReady()) return 0x505050;
        try {
            return (int) weightColor.invoke(null, net.minecraft.client.Minecraft.getInstance().player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0x505050;
        }
    }

    @SuppressWarnings("unchecked")
    public static java.util.List<net.minecraft.network.chat.Component> weightTooltip() {
        if (!weightReady()) return java.util.List.of();
        try {
            return (java.util.List<net.minecraft.network.chat.Component>) weightTip.invoke(null, net.minecraft.client.Minecraft.getInstance().player);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return java.util.List.of();
        }
    }

    // ---- LV próprio e Atributos (Aincrad Market 0.2+: client.ClientProgression) ----
    private static Method lvActive, lvLevel, lvProgress, openAttributes, canSkills, openSkills;
    private static boolean lvChecked;

    private static void checkLevel() {
        if (lvChecked) return;
        lvChecked = true;
        if (!ModList.get().isLoaded("aincradmarket")) return;
        try {
            Class<?> c = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientProgression");
            lvActive = c.getMethod("active");
            lvLevel = c.getMethod("level");
            lvProgress = c.getMethod("progress");
            try {
                openAttributes = c.getMethod("openAttributes");
            } catch (NoSuchMethodException e) {
                openAttributes = null;
            }
            try {
                canSkills = c.getMethod("canOpenSkills");
                openSkills = c.getMethod("openSkills");
            } catch (NoSuchMethodException e) {
                canSkills = openSkills = null;
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            lvActive = lvLevel = lvProgress = openAttributes = canSkills = openSkills = null;
        }
    }

    /** O mercado mandou o LV próprio (sistema ligado no mundo). */
    public static boolean levelActive() {
        checkLevel();
        if (lvActive == null) return false;
        try {
            return (boolean) lvActive.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public static int level() {
        checkLevel();
        if (lvLevel == null) return 0;
        try {
            return (int) lvLevel.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    /** Progresso dentro do nível, de 0 a 1. */
    public static float progress() {
        checkLevel();
        if (lvProgress == null) return 0;
        try {
            return (float) lvProgress.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    public static boolean canOpenAttributes() {
        checkLevel();
        return openAttributes != null;
    }

    public static void openAttributes() {
        checkLevel();
        if (openAttributes == null) return;
        try {
            openAttributes.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // mercado antigo ou erro na tela: o menu simplesmente não abre nada
        }
    }

    /** O mercado tem a tela de árvores de habilidade (0.4+), com ou sem árvores já recebidas. */
    public static boolean hasSkillsScreen() {
        checkLevel();
        return openSkills != null;
    }

    /** Há árvores recebidas do servidor agora. */
    public static boolean canOpenSkills() {
        checkLevel();
        if (canSkills == null || openSkills == null) return false;
        try {
            return (boolean) canSkills.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public static void openSkills() {
        checkLevel();
        if (openSkills == null) return;
        try {
            openSkills.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // sem resposta: o menu não abre nada
        }
    }

    // ---- Venda sem balcão, com a habilidade Mascate (client.ClientMarket) ----
    private static Method canSell, sell;
    private static boolean sellChecked;

    /** A habilidade está comprada (e o mercado instalado tem a venda sem balcão). */
    public static boolean canSellAnywhere() {
        if (!sellChecked) {
            sellChecked = true;
            if (ModList.get().isLoaded("aincradmarket")) {
                try {
                    Class<?> c = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientMarket");
                    Method open = c.getMethod("sellAnywhere");
                    canSell = c.getMethod("canSellAnywhere");
                    sell = open;
                } catch (ReflectiveOperationException | LinkageError e) {
                    sell = null; // mercado mais antigo
                }
            }
        }
        if (sell == null) return false;
        try {
            return (boolean) canSell.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    public static void sellAnywhere() {
        if (!canSellAnywhere()) return;
        try {
            sell.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // erro na tela do mercado: o menu não abre nada
        }
    }

    // ---- Mochila nas costas: Curios + Useful Backpacks (client.ClientBackpack) ----
    private static Method bagAvailable, bagIs, bagWorn, bagWear, bagTakeOff, bagOpen;
    private static boolean bagChecked;

    /** Há onde vestir uma mochila (e o mercado instalado sabe fazer isso). */
    public static boolean backpackAvailable() {
        if (!bagChecked) {
            bagChecked = true;
            if (ModList.get().isLoaded("aincradmarket")) {
                try {
                    Class<?> c = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientBackpack");
                    Method ok = c.getMethod("available");
                    bagIs = c.getMethod("isBackpack", net.minecraft.world.item.ItemStack.class);
                    bagWorn = c.getMethod("worn");
                    bagWear = c.getMethod("wear", int.class);
                    bagTakeOff = c.getMethod("takeOff");
                    bagOpen = c.getMethod("open");
                    bagAvailable = ok;
                } catch (ReflectiveOperationException | LinkageError e) {
                    bagAvailable = null; // mercado mais antigo
                }
            }
        }
        return bagAvailable != null && Boolean.TRUE.equals(bag(bagAvailable));
    }

    private static Object bag(Method m, Object... args) {
        try {
            return m.invoke(null, args);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    public static boolean isBackpack(net.minecraft.world.item.ItemStack stack) {
        return backpackAvailable() && Boolean.TRUE.equals(bag(bagIs, stack));
    }

    public static net.minecraft.world.item.ItemStack wornBackpack() {
        return backpackAvailable() && bag(bagWorn) instanceof net.minecraft.world.item.ItemStack s ? s : net.minecraft.world.item.ItemStack.EMPTY;
    }

    public static void wearBackpack(int invSlot) {
        if (backpackAvailable()) bag(bagWear, invSlot);
    }

    public static void takeOffBackpack() {
        if (backpackAvailable()) bag(bagTakeOff);
    }

    public static void openBackpack() {
        if (backpackAvailable()) bag(bagOpen);
    }

    public static String formatted() {
        return format(balance());
    }

    public static String format(long col) {
        return FMT.format(col) + " Col";
    }

    // ---- Party (Aincrad Market 0.9.3+: client.ClientParty) ----
    private static Method partyIds, partyName, partyLevel, partyStamina, partyNames, partyPending, duelPending, duelOpponent;
    private static boolean partyChecked, partyOk;

    private static boolean checkParty() {
        if (partyChecked) return partyOk;
        partyChecked = true;
        if (!ModList.get().isLoaded("aincradmarket")) return false;
        try {
            Class<?> c = Class.forName("io.github.raffasanttos.aincradmarket.client.ClientParty");
            partyIds = c.getMethod("ids");
            partyName = c.getMethod("name", java.util.UUID.class);
            partyLevel = c.getMethod("level", java.util.UUID.class);
            partyStamina = c.getMethod("stamina", java.util.UUID.class);
            partyNames = c.getMethod("names");
            partyPending = c.getMethod("pendingInvite");
            try {
                duelPending = c.getMethod("pendingDuel");
                duelOpponent = c.getMethod("duelOpponent");
            } catch (NoSuchMethodException e) {
                duelPending = duelOpponent = null; // mercado sem duelo
            }
            partyOk = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            partyOk = false; // mercado antigo, sem party
        }
        return partyOk;
    }

    public static boolean partyAvailable() {
        return checkParty();
    }

    /** Nomes dos outros membros da party (para o menu). */
    @SuppressWarnings("unchecked")
    public static java.util.List<String> partyNames() {
        if (!checkParty()) return java.util.List.of();
        try {
            return (java.util.List<String>) partyNames.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return java.util.List.of();
        }
    }

    /** Quem convidou e ainda não teve resposta, ou null. */
    public static String partyPendingInvite() {
        if (!checkParty()) return null;
        try {
            return (String) partyPending.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static String callString(Method m) {
        if (!checkParty() || m == null) return null;
        try {
            return (String) m.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Quem desafiou para duelo e ainda não teve resposta, ou null. */
    public static String duelPendingFrom() {
        return callString(duelPending);
    }

    /** Oponente do duelo em andamento, ou null. */
    public static String duelOpponentName() {
        return callString(duelOpponent);
    }

    /** Os outros jogadores da party que o cliente tem carregados (longe demais não aparecem). */
    public static java.util.List<be.bluexin.mcui.themes.miniscript.PartyMember> partyMembers() {
        java.util.List<be.bluexin.mcui.themes.miniscript.PartyMember> list = new java.util.ArrayList<>();
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null || !checkParty()) return list;
        try {
            @SuppressWarnings("unchecked")
            java.util.List<java.util.UUID> ids = (java.util.List<java.util.UUID>) partyIds.invoke(null);
            for (java.util.UUID id : ids) {
                var player = level.getPlayerByUUID(id);
                if (player == null || !player.isAlive()) continue;
                String name = (String) partyName.invoke(null, id);
                int lv = (Integer) partyLevel.invoke(null, id);
                list.add(new be.bluexin.mcui.themes.miniscript.PartyMember(player, name.isEmpty() ? player.getName().getString() : name, lv,
                        () -> {
                            try {
                                return (Float) partyStamina.invoke(null, id);
                            } catch (ReflectiveOperationException | RuntimeException e) {
                                return -1f;
                            }
                        }));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            partyOk = false; // algo mudou no mercado: some a party em vez de quebrar o HUD
            return new java.util.ArrayList<>();
        }
        return list;
    }
}
