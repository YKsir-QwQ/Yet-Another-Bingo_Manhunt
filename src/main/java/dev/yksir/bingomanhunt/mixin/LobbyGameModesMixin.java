package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.LobbyManhuntOption;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets = "me.jfenn.bingo.common.menu.GameModesKt", remap = false)
public abstract class LobbyGameModesMixin {
    @ModifyArgs(method = "registerGameModes", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerTileButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;Lorg/joml/Vector3d;Ljava/lang/String;Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/common/menu/Property;FLjava/util/List;Lme/jfenn/bingo/common/menu/Property;Lme/jfenn/bingo/common/menu/Property;Ljava/lang/String;Lme/jfenn/bingo/platform/IDisplayEntity$Brightness;DDLkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)V"))
    private static void manhunt$makeRoom(Args args) {
        Vector3d previous = args.get(1);
        args.set(1, new Vector3d(previous).add(0.65, 0, 0));
        args.set(2, null);
        args.set(11, 1.2);
    }
    @Inject(method = "registerGameModes", at = @At("RETURN"))
    private static void manhunt$entry(@Coerce Object component, Vector3d origin, @Coerce Object state, @Coerce Object options, CallbackInfo ci) {
        LobbyManhuntOption.register(component, origin);
    }
}
