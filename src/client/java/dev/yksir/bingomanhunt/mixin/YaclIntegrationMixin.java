package dev.yksir.bingomanhunt.mixin;

import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.yksir.bingomanhunt.client.ManhuntYaclConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "me.jfenn.bingo.client.integrations.YetAnotherConfigLibIntegrationImpl", remap = false)
public abstract class YaclIntegrationMixin {
    @Redirect(method = "buildConfigScreen", at = @At(value = "INVOKE", target =
            "Ldev/isxander/yacl3/api/YetAnotherConfigLib$Builder;build()Ldev/isxander/yacl3/api/YetAnotherConfigLib;"))
    private YetAnotherConfigLib manhunt$category(YetAnotherConfigLib.Builder builder) {
        return builder.category(ManhuntYaclConfig.category()).category(ManhuntYaclConfig.roleCategory("hunter"))
                .category(ManhuntYaclConfig.roleCategory("prey")).build();
    }
}
