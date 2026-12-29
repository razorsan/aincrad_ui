package be.bluexin.mcui.deprecated.api.elements.registry

import be.bluexin.mcui.deprecated.api.elements.CategoryButton
import be.bluexin.mcui.deprecated.api.elements.IconLabelElement
import be.bluexin.mcui.deprecated.api.screens.IIcon
import be.bluexin.mcui.themes.miniscript.SocialSource
import be.bluexin.mcui.util.IconCore
import java.util.function.Supplier

/**
 * Uma entrada da aba Social montada pelas pontes (MineColonies, MCA). Some quando o mod não está instalado.
 * As linhas são refeitas a cada abertura: informações (sem clique) e ações que abrem as telas do mod.
 */
fun CategoryButton.socialSourceMenu(icon: IIcon, label: String, source: Supplier<List<SocialSource.Row>>?) {
    if (source == null) return
    +object : CategoryButton(IconLabelElement(icon, label), this, null) {
        override fun show() {
            super.show()
            elements.clear()
            // Dentro do .apply { } dos itens, "this" é o item; o clique precisa refazer ESTE menu.
            val menu = this
            val rows = SocialSource.rows(source)
            if (rows.isEmpty()) {
                +IconLabelElement(IconCore.NONE, "Nada por aqui ainda").apply { disabled = true }
            } else rows.forEach { row ->
                val action = row.action
                +IconLabelElement(
                    if (action == null) IconCore.NONE else icon,
                    row.label,
                    description = row.description.toMutableList()
                ).apply {
                    if (action == null) disabled = true
                    else onClick { _, _ ->
                        action.run()
                        // no próximo tick, para não mexer na lista durante o clique
                        if (row.refresh) net.minecraft.client.Minecraft.getInstance().tell {
                            // como o reInit() do CategoryButton: fecha sem animação, refaz a lista e reabre
                            val wasOpen = menu.highlighted
                            if (wasOpen) menu.close(true)
                            menu.show()
                            if (wasOpen) menu.open(true)
                        }
                        true
                    }
                }
            }
            // Listas longas abrem rolando a partir da primeira linha (o nome da colônia), não com ela no meio.
            scroll = 0
            if (!selected) elementsSequence.forEach { it.hide() }
        }

        override fun hide() {
            super.hide()
            elements.clear()
        }
    }
}
