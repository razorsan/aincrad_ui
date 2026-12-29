package be.bluexin.mcui.forge.aincrad;

import be.bluexin.mcui.config.OptionCore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * "Use SAO Font": a fonte do SAO (textures/ascii.png do SAOUI original) vira um pacote de recursos
 * embutido que troca a fonte padrão do jogo. A opção liga e desliga esse pacote.
 */
public final class SaoFont {
    static final String PACK_ID = "mcui_sao_font";
    private static boolean synced;

    private SaoFont() {}

    static void init(IEventBus modBus) {
        modBus.addListener(SaoFont::addPack);
        MinecraftForge.EVENT_BUS.addListener(SaoFont::onScreen);
        OptionCore.onCustomFont = SaoFont::apply;
    }

    private static void addPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        Path path = ModList.get().getModFileById("mcui").getFile().findResource("resourcepacks", "sao_font");
        Pack pack = Pack.readMetaAndCreate(PACK_ID, Component.literal("Fonte SAO"), false,
                id -> new PathPackResources(id, path, true), PackType.CLIENT_RESOURCES, Pack.Position.TOP, PackSource.BUILT_IN);
        if (pack != null) event.addRepositorySource(consumer -> consumer.accept(pack));
    }

    /** Liga ou desliga o pacote e recarrega os recursos (só quando muda). */
    static void apply(boolean on) {
        Minecraft mc = Minecraft.getInstance();
        PackRepository repo = mc.getResourcePackRepository();
        if (repo.getPack(PACK_ID) == null) return;
        List<String> ids = new ArrayList<>(repo.getSelectedIds());
        if (ids.contains(PACK_ID) == on) return;
        if (on) ids.add(PACK_ID);
        else ids.remove(PACK_ID);
        repo.setSelected(ids);
        mc.options.updateResourcePacks(repo);
    }

    /** Na primeira tela, a opção passa a refletir o pacote (que pode ter sido mexido na tela de pacotes). */
    private static void onScreen(ScreenEvent.Opening event) {
        if (synced) return;
        synced = true;
        boolean selected = Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(PACK_ID);
        if (selected != OptionCore.CUSTOM_FONT.isEnabled()) OptionCore.CUSTOM_FONT.flip();
    }
}
