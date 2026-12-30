package dev.yksir.bingomanhunt;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;

final class TestRegistries {
    private TestRegistries() {}
    static HolderLookup.Provider world() {
        // From 26.3 onward, world and reloadable registries use separate lookups.
        try {
            VanillaRegistries.class.getMethod("createWorldLookup");
            return (HolderLookup.Provider) BingoAccess.staticCall(VanillaRegistries.class.getName(), "createWorldLookup");
        } catch (NoSuchMethodException oldApi) {
            return (HolderLookup.Provider) BingoAccess.staticCall(VanillaRegistries.class.getName(), "createLookup");
        }
    }
}
