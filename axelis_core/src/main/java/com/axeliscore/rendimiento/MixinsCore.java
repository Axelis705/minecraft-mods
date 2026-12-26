package com.axeliscore.rendimiento;

import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Decide qué enganches del Core se ponen ({@code axelis_core.mixins.json}): si otro mod ya hace lo mismo, o en esta versión no hace falta, no
 * se ponen. Todos son opcionales: si uno no encuentra su lugar, el juego sigue igual, sin esa mejora.
 */
public final class MixinsCore implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String objetivo, String mixin) {
        if (mixin.endsWith(".CriaturasMixin") || mixin.endsWith(".BloquesMixin")) {
            return !hay("entityculling");
        }
        if (mixin.endsWith(".UniformesMixin") || mixin.endsWith(".ProgramasMixin")) {
            //#if MC >= 1.21.2
            //$$ return false;
            //#else
            return !hay("immediatelyfast");
            //#endif
        }
        if (mixin.endsWith(".HojasMixin") || mixin.endsWith(".HojasEmbeddiumMixin")) {
            //#if MC >= 1.21.2
            //$$ return false;
            //#else
            return !hay("cullleaves") && !hay("moreculling") && !hay("cull_less_leaves");
            //#endif
        }
        return true;
    }

    private static boolean hay(String modid) {
        //#if MC >= 26.1
        //$$ return LoadingModList.getModFileById(modid) != null;
        //#else
        return LoadingModList.get() != null && LoadingModList.get().getModFileById(modid) != null;
        //#endif
    }

    @Override
    public void onLoad(String paquete) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> mios, Set<String> otros) {
    }

    @Override
    public List<String> getMixins() {
        // el de Embeddium solo si está: si no, el juego avisa en el registro de que no encuentra sus clases
        //#if MC >= 26.3
        //$$ if (!net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient()) {
        //$$     return null;                 // un servidor no dibuja nada
        //$$ }
        //$$ return List.of("MundoMixin", "SistemaMixin", "JuegoMixin", "ProyeccionMixin");
        //#else
        return hay("embeddium") ? List.of("HojasEmbeddiumMixin") : null;
        //#endif
    }

    @Override
    public void preApply(String objetivo, ClassNode clase, String mixin, IMixinInfo info) {
    }

    @Override
    public void postApply(String objetivo, ClassNode clase, String mixin, IMixinInfo info) {
    }
}
