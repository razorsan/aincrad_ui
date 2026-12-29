package be.bluexin.mcui.deprecated.api.elements.registry

import be.bluexin.mcui.config.OptionCore
import be.bluexin.mcui.deprecated.api.elements.*
import be.bluexin.mcui.deprecated.api.items.IItemFilter
import be.bluexin.mcui.deprecated.api.items.ItemFilterRegister
import be.bluexin.mcui.deprecated.api.screens.IIcon
import be.bluexin.mcui.deprecated.screens.menus.IngameMenu
import be.bluexin.mcui.deprecated.screens.util.PopupYesNo
import be.bluexin.mcui.deprecated.screens.util.itemList
import be.bluexin.mcui.util.Client
import be.bluexin.mcui.util.IconCore
import be.bluexin.mcui.util.math.vec
import net.minecraft.client.gui.screens.OptionsScreen
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.server.packs.resources.ResourceManagerReloadListener

object ElementRegistry : ResourceManagerReloadListener {

    /**
     * This is a fixed list of elements for the menu
     * that will be pulled everytime the menu is opened
     */
    val registeredElements = hashMapOf<Type, List<NeoElement>>()

    // TODO: this supports async stuff now
    override fun onResourceManagerReload(resourceManager: ResourceManager) {
        initRegistry()
    }

    fun initRegistry() {
        registeredElements.clear()
//        val event = MenuBuildingEvent(JNLua.loadIngameMenu())
//        MinecraftForge.EVENT_BUS.post(event)
//        registeredElements[Type.INGAMEMENU] = event.elements
    }

    fun getDefaultElements(): MutableList<NeoElement> {
        var index = 0
        return arrayListOf(
            tlCategory(IconCore.PROFILE, index++) {
                category(IconCore.ITEMS, I18n.get("container.inventory")) {
                    onClick { _, _ ->
                        Client.mc.player?.let { Client.mc.setScreen(net.minecraft.client.gui.screens.inventory.InventoryScreen(it)) }
                        true
                    }
                }
                // Equipment e Items saíram: o inventário SAO (acima) já mostra e mexe nos itens.
                // Sem o submenu "Skills": Atributos, Habilidades e Magia ficam direto no Perfil.
                // Atributos no estilo Dark Souls e árvores de habilidade (Pufferfish) do Aincrad Market.
                category(IconCore.SKILLS, "Atributos") {
                    if (be.bluexin.mcui.themes.miniscript.AttributesSource.open == null) setWip()
                    onClick { _, _ ->
                        be.bluexin.mcui.themes.miniscript.AttributesSource.open?.run()
                        true
                    }
                }
                category(IconCore.SKILLS, "Árvores") {
                    if (be.bluexin.mcui.themes.miniscript.AttributesSource.openSkills == null) setWip()
                    onClick { _, _ ->
                        be.bluexin.mcui.themes.miniscript.AttributesSource.openSkills?.run()
                        true
                    }
                }
                // Habilidades equipadas do Epic Fight (Esquiva, Bloqueio, Mobilidade, Identidade, Passivas).
                loadoutMenu()
                // Magia do Epic Arcana: abre direto a tela de magia (os 4 ramos ficam dentro dela).
                val magic = runCatching { be.bluexin.mcui.themes.miniscript.MagicSource.menus.get() }.getOrDefault(emptyList())
                magic.firstOrNull()?.let { (name, open) ->
                    category(IconCore.SKILLS, name) {
                        onClick { _, _ ->
                            open.run()
                            true
                        }
                    }
                }
                // Venda sem balcão do Aincrad Market, com a habilidade Mascate da árvore Mercador.
                if (runCatching { be.bluexin.mcui.themes.miniscript.AttributesSource.canSell.asBoolean }.getOrDefault(false)) {
                    category(IconCore.ITEMS, "Vender") {
                        onClick { _, _ ->
                            be.bluexin.mcui.themes.miniscript.AttributesSource.openSell?.run()
                            true
                        }
                    }
                }
                crafting()
                Client.mc.player?.let(::profile)
            },
            tlCategory(IconCore.SOCIAL, index++) {
                // Guilda e Amigos (do SAOMCLib, nunca funcionaram) saíram.
                // Party do Aincrad Market: refeita a cada abertura com quem está perto.
                +object : CategoryButton(IconLabelElement(IconCore.PARTY, "Party"), this, null) {
                    private fun command(cmd: String) {
                        Client.mc.player?.connection?.sendCommand(cmd)
                        Client.mc.setScreen(null) // a resposta do servidor aparece no chat / no popup
                    }

                    override fun show() {
                        super.show()
                        elements.clear()
                        val src = be.bluexin.mcui.themes.miniscript.PartyMenuSource
                        val me = Client.mc.player
                        if (!src.available.asBoolean || me == null) {
                            +IconLabelElement(IconCore.NONE, "Requer o Aincrad Market").apply { disabled = true }
                        } else {
                            src.pendingInvite.get()?.let { from ->
                                category(IconCore.INVITE, "Convite de $from") {
                                    category(IconCore.CONFIRM, "Aceitar") { onClick { _, _ -> command("party aceitar"); true } }
                                    category(IconCore.CANCEL, "Recusar") { onClick { _, _ -> command("party recusar"); true } }
                                }
                            }
                            val members = src.members.get()
                            members.forEach { +IconLabelElement(IconCore.PARTY, it) }
                            // Quem está perto e ainda não é da party: clicar no nome manda o convite.
                            val range = src.INVITE_RANGE
                            val near = Client.mc.level?.players().orEmpty()
                                .filter { it !== me && !it.isSpectator && it.distanceToSqr(me) <= range * range }
                                .map { it.gameProfile.name }
                                .ifEmpty { onlineOthers() }
                                .filter { it !in members }
                                .sortedBy { it.lowercase() }
                            near.forEach { name ->
                                category(IconCore.FRIEND, name, mutableListOf("Convidar para a party")) {
                                    onClick { _, _ -> command("party convidar $name"); true }
                                }
                            }
                            if (members.isNotEmpty()) {
                                category(IconCore.CANCEL, "Sair da party") { onClick { _, _ -> command("party sair"); true } }
                            }
                            if (members.isEmpty() && near.isEmpty()) {
                                +IconLabelElement(IconCore.NONE, "Ninguém por perto").apply { disabled = true }
                            }
                        }
                        if (!selected) elementsSequence.forEach { it.hide() }
                    }

                    override fun hide() {
                        super.hide()
                        elements.clear()
                    }
                }
                // Duelo (Aincrad Market), até cair: clicar no nome de quem está perto manda o desafio.
                +object : CategoryButton(IconLabelElement(IconCore.EQUIPMENT, "Duelo"), this, null) {
                    private fun command(cmd: String) {
                        Client.mc.player?.connection?.sendCommand(cmd)
                        Client.mc.setScreen(null)
                    }

                    override fun show() {
                        super.show()
                        elements.clear()
                        val src = be.bluexin.mcui.themes.miniscript.PartyMenuSource
                        val me = Client.mc.player
                        if (!src.available.asBoolean || me == null) {
                            +IconLabelElement(IconCore.NONE, "Requer o Aincrad Market").apply { disabled = true }
                        } else {
                            val opponent = src.duelOpponent.get()
                            if (opponent != null) {
                                +IconLabelElement(IconCore.EQUIPMENT, "Duelando com $opponent").apply { disabled = true }
                                category(IconCore.CANCEL, "Desistir") { onClick { _, _ -> command("duelo desistir"); true } }
                            } else {
                                src.pendingDuel.get()?.let { from ->
                                    category(IconCore.INVITE, "Desafio de $from") {
                                        category(IconCore.CONFIRM, "Aceitar") { onClick { _, _ -> command("duelo aceitar"); true } }
                                        category(IconCore.CANCEL, "Recusar") { onClick { _, _ -> command("duelo recusar"); true } }
                                    }
                                }
                                val range = src.INVITE_RANGE
                                val near = Client.mc.level?.players().orEmpty()
                                    .filter { it !== me && !it.isSpectator && it.distanceToSqr(me) <= range * range }
                                    .map { it.gameProfile.name }
                                    .ifEmpty { onlineOthers() }
                                    .sortedBy { it.lowercase() }
                                near.forEach { name ->
                                    category(IconCore.FRIEND, name, mutableListOf("Desafiar para duelo (até cair)")) {
                                        onClick { _, _ -> command("duelo desafiar $name"); true }
                                    }
                                }
                                if (near.isEmpty() && src.pendingDuel.get() == null) {
                                    +IconLabelElement(IconCore.NONE, "Ninguém por perto").apply { disabled = true }
                                }
                            }
                        }
                        if (!selected) elementsSequence.forEach { it.hide() }
                    }

                    override fun hide() {
                        super.hide()
                        elements.clear()
                    }
                }
                // Colônia (MineColonies) e Aldeia e família (MCA, com o casamento): refeitas a cada abertura.
                socialSourceMenu(IconCore.GUILD, "Colônia", be.bluexin.mcui.themes.miniscript.SocialSource.colony)
                socialSourceMenu(IconCore.FRIEND, "Aldeia e família", be.bluexin.mcui.themes.miniscript.SocialSource.family)
                +object : CategoryButton(IconLabelElement(IconCore.FRIEND, "Jogadores"), this, null) {
                    // Refaz a lista a cada abertura: todos os jogadores conectados ao mundo/servidor.
                    override fun show() {
                        super.show()
                        elements.clear()
                        val me = Client.mc.player?.uuid
                        val players = Client.mc.connection?.onlinePlayers.orEmpty()
                            .filter { it.profile.id != me }
                            .sortedBy { it.profile.name.lowercase() }
                        if (players.isEmpty()) {
                            +IconLabelElement(IconCore.NONE, "Ninguém mais online").apply { disabled = true }
                        } else players.forEach { info ->
                            +IconLabelElement(IconCore.FRIEND, info.profile.name)
                        }
                        if (!selected) elementsSequence.forEach { it.hide() }
                    }

                    override fun hide() {
                        super.hide()
                        elements.clear()
                    }
                }
            },
            tlCategory(IconCore.MESSAGE, index++) {
                category(IconCore.MESSAGE, "Abrir chat") {
                    onClick { _, _ ->
                        Client.mc.setScreen(net.minecraft.client.gui.screens.ChatScreen(""))
                        true
                    }
                }
                category(IconCore.OPTION, "Comando") {
                    onClick { _, _ ->
                        Client.mc.setScreen(net.minecraft.client.gui.screens.ChatScreen("/"))
                        true
                    }
                }
            },
            tlCategory(IconCore.NAVIGATION, index++) {
                category(IconCore.QUEST, "Missões") {
                    onClick { _, _ ->
                        Client.mc.player?.let {
                            Client.mc.setScreen(net.minecraft.client.gui.screens.advancements.AdvancementsScreen(it.connection.advancements))
                        }
                        true
                    }
                }
                +object : CategoryButton(IconLabelElement(IconCore.FIELD_MAP, "Mapa"), this, null) {
                    // Refeito a cada abertura do Navegação: posição, bioma, mundo e dia atuais.
                    override fun show() {
                        super.show()
                        elements.clear()
                        val p = Client.mc.player ?: return
                        val pos = p.blockPosition()
                        val biome = p.level().getBiome(pos).unwrapKey().map { it.location().path.replace('_', ' ') }.orElse("?")
                        +IconLabelElement(IconCore.NAVIGATION, "X ${pos.x}  Y ${pos.y}  Z ${pos.z}")
                        +IconLabelElement(IconCore.FIELD_MAP, "Bioma: $biome")
                        +IconLabelElement(IconCore.DUNGEON_MAP, "Mundo: " + p.level().dimension().location().path.replace('_', ' '))
                        +IconLabelElement(IconCore.SPRINTING, "Dia ${p.level().dayTime / 24000L + 1}")
                        if (!selected) elementsSequence.forEach { it.hide() }
                    }
                }
            },
            tlCategory(IconCore.SETTINGS, index) {
                category(IconCore.OPTION, I18n.get("sao.element.options")) {
                    category(IconCore.OPTION, I18n.get("guiOptions")) {
                        onClick { _, _ ->
                            Client.mc.setScreen(OptionsScreen(controllingGUI!!, Client.mc.options))
                            true
                        }
                    }
                    OptionCore.tlOptions.forEach {
                        +optionCategory(it)
                    }
                }
                category(IconCore.HELP, I18n.get("sao.element.menu")) {
                    onClick { _, _ ->
                        Client.mc.setScreen(PauseScreen(true))
                        true
                    }
                }
                category(IconCore.LOGOUT, if (OptionCore.LOGOUT()) I18n.get("sao.element.logout") else "") {
                    onClick { _, _ ->
                        if (OptionCore.LOGOUT()) {
                            val gui = controllingGUI
                            val confirm = be.bluexin.mcui.themes.miniscript.ConfirmSource.provider
                            if (confirm != null) {
                                confirm.open(I18n.get("sao.element.logout"), "Deseja mesmo sair do mundo?", "Sair") {
                                    (gui as? IngameMenu)?.loggingOut = true
                                    leaveWorld()
                                }
                                return@onClick true
                            }
                            gui?.openGui(
                                PopupYesNo(
                                    I18n.get("sao.element.logout"),
                                    "Deseja mesmo sair do mundo?",
                                    ""
                                )
                            )?.plusAssign {
                                if (it == PopupYesNo.Result.YES) {
                                    (gui as? IngameMenu)?.loggingOut = true
                                    leaveWorld()
                                }
                            }
                            true
                        } else false
                    }
                }
            }
        )
    }

    fun CategoryButton.addItemCategories(filter: IItemFilter) {
        if (filter.isCategory) {
            category(filter.icon, filter.displayName) {
                filter.subFilters.forEach { subFilter -> addItemCategories(subFilter) }
            }
        } else {
            +object : CategoryButton(IconLabelElement(filter.icon, filter.displayName), this, null) {
                override fun show() {
                    super.show()
                    this.elements.clear()
                    itemList(Client.mc.player!!.inventoryMenu, filter)
                }

                override fun hide() {
                    super.hide()
                    elements.clear()
                }
            }
        }
    }

    fun tlCategory(icon: IIcon, index: Int, body: (CategoryButton.() -> Unit)? = null): CategoryButton {
        return CategoryButton(IconElement(icon, vec(0, 25 * index)), null, body)
    }

    /** Same as the vanilla pause menu "Save and Quit to Title" / "Disconnect" button. */
    private fun leaveWorld() {
        val mc = Client.mc
        val local = mc.isLocalServer
        val realms = mc.isConnectedToRealms
        mc.level?.disconnect()
        if (local) mc.clearLevel(net.minecraft.client.gui.screens.GenericDirtMessageScreen(Component.translatable("menu.savingLevel")))
        else mc.clearLevel()
        val title = net.minecraft.client.gui.screens.TitleScreen()
        mc.setScreen(
            when {
                local -> title
                realms -> com.mojang.realmsclient.RealmsMainScreen(title)
                else -> net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(title)
            }
        )
    }

    fun CategoryButton.setWip() {
        disabled = true
        addDescription(I18n.get("saoui.wip"))
    }

    enum class Type {
        MAINMENU,
        INGAMEMENU;
    }
}

/**
 * Quando nenhum jogador aparece perto como jogador no cliente (outro jogador com skin/morph de outro mod),
 * procura, entre os conectados, quem tem uma entidade dentro do alcance com o mesmo UUID ou o mesmo nome.
 * O servidor confere a distância real.
 */
private fun onlineOthers(): List<String> {
    val conn = Client.mc.connection ?: return emptyList()
    val me = Client.mc.player ?: return emptyList()
    val level = Client.mc.level ?: return emptyList()
    val range = be.bluexin.mcui.themes.miniscript.PartyMenuSource.INVITE_RANGE
    val around = level.getEntities(me, me.boundingBox.inflate(range)) { it.distanceToSqr(me) <= range * range }
    val ids = around.map { it.uuid }.toSet()
    val names = around.mapNotNull { it.customName?.string ?: it.displayName?.string }.toSet()
    return conn.onlinePlayers.map { it.profile }
        .filter { it.name != me.gameProfile.name && (it.id in ids || it.name in names) }
        .map { it.name }
}
