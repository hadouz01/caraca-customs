package com.caraca.customs.mixin.plugin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Mixin config plugin that only applies the Xaero's Minimap compatibility mixins
 * when that optional mod is installed, the Fair-Play version included.
 *
 * @author hadouz01
 * @since 1.10.6
 */
public class XaeroMinimapMixinPlugin implements IMixinConfigPlugin {

    private static final String XAERO_MINIMAP_ID = "xaerominimap";
    private static final String XAERO_MINIMAP_FAIR_ID = "xaerominimapfair";

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        FabricLoader loader = FabricLoader.getInstance();
        return loader.isModLoaded(XAERO_MINIMAP_ID) || loader.isModLoaded(XAERO_MINIMAP_FAIR_ID);
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
