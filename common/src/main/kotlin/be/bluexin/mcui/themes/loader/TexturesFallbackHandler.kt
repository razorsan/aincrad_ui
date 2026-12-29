/*
 * Copyright (C) 2016-2024 Arnaud 'Bluexin' Solé
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package be.bluexin.mcui.themes.loader

import be.bluexin.mcui.Constants
import be.bluexin.mcui.GLCore
import be.bluexin.mcui.effects.StatusEffect
import be.bluexin.mcui.themes.meta.ThemeDefinition
import be.bluexin.mcui.util.append
import net.minecraft.resources.ResourceLocation
import org.koin.core.annotation.Single
import java.util.*

/**
 * Right now this only handles status effects, for compatibility purposes.
 */
@Single
class TexturesFallbackHandler {

    private fun logMissingAndUse(type: String, default: ResourceLocation, theme: ThemeDefinition): ResourceLocation {
        Constants.LOG.info("Theme {} missing custom {}, defaulting to SAO", theme.id, type)
        return default
    }

    fun init(theme: ThemeDefinition) {
        val textureRoot = theme.texturesRoot

        /*gui = GLCore.takeTextureIfExists(textureRoot.append("gui.png"))
            ?: logMissingAndUse("gui", defaultGui, theme)
        slot = GLCore.takeTextureIfExists(textureRoot.append("slot.png"))
            ?: logMissingAndUse("slot", defaultSlot, theme)
        entities = GLCore.takeTextureIfExists(textureRoot.append("entities.png"))
            ?: logMissingAndUse("entity health bars", defaultEntities, theme)
        particleLarge = GLCore.takeTextureIfExists(textureRoot.append("particlelarge.png"))
            ?: logMissingAndUse("death particles", defaultParticleLarge, theme)*/

        ThemeTextures.gui = GLCore.takeTextureIfExists(textureRoot.append("gui.png")) ?: ThemeTextures.SAO_GUI
        ThemeTextures.slot = GLCore.takeTextureIfExists(theme.themeRoot.append("/textures/slot.png")) ?: ThemeTextures.SAO_SLOT
        ThemeTextures.entities = GLCore.takeTextureIfExists(textureRoot.append("entities.png")) ?: ThemeTextures.SAO_ENTITIES

        val missingEffects = StatusEffect.entries.filter {
            !GLCore.checkTexture(textureRoot.append("status_icons/${it.name.lowercase(Locale.getDefault())}.png"))
        }
        statusIcons = if (missingEffects.isEmpty()) {
            textureRoot.append("status_icons/")
        } else logMissingAndUse(
            "status icons ${missingEffects.map(StatusEffect::name)}",
            defaultStatusIcons, theme
        )
    }
    private val defaultStatusIcons = ResourceLocation(Constants.LEGACY_MOD_ID, "textures/sao/status_icons/")

    /**
     * Status effect icons texture root for the currently active HUD. [init] is only invoked when a
     * HUD becomes active (see ThemeManager::resolveActiveHud), so this defaults to the SAO icons
     * for the no-HUD / misconfiguration case instead of crashing on first access.
     */
    var statusIcons: ResourceLocation = defaultStatusIcons
        private set
}

/**
 * Textures of the active theme used by the (hardcoded) menus: the round menu button and the label rows.
 * Themes that ship their own gui.png / slot.png change the menu's shapes; others keep SAO's.
 */
object ThemeTextures {
    @JvmField
    val SAO_GUI = ResourceLocation("saoui", "textures/sao/gui.png")
    val SAO_SLOT = ResourceLocation("saoui", "themes/sao/textures/slot.png")

    val SAO_ENTITIES = ResourceLocation("saoui", "textures/sao/entities.png")

    @JvmStatic
    var gui: ResourceLocation = SAO_GUI
        internal set

    @JvmStatic
    var slot: ResourceLocation = SAO_SLOT
        internal set

    /** Barra de vida curva e cristal dos mobs. */
    @JvmStatic
    var entities: ResourceLocation = SAO_ENTITIES
        internal set
}
