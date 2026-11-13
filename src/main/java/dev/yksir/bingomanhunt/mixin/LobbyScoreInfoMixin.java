package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.LobbyTrackingOption;
import me.jfenn.bingo.common.menu.MenuComponent;
import me.jfenn.bingo.common.options.BingoOptions;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.menu.ScoreInfoKt", remap = false)
public abstract class LobbyScoreInfoMixin {
    @ModifyArgs(method = "registerScoreInfo", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerToggleButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;Lorg/joml/Vector3d;DDLme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/common/menu/Property;Lme/jfenn/bingo/common/menu/MutableProperty;Ljava/util/List;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)V"))
    private static void manhunt$compactRows(Args args, MenuComponent component, Vector3d origin, double width, BingoOptions options) {
        if (!LobbyTrackingOption.enabled()) return;
        Vector3d previous = args.get(1);
        long row = Math.round((origin.y - 0.4 - previous.y) / 0.525);
        args.set(1, new Vector3d(previous.x, origin.y - 0.4 - row * 0.42, previous.z));
        args.set(3, 0.32);
    }
    @Inject(method = "registerScoreInfo", at = @At("RETURN"))
    private static void manhunt$trackingToggle(@Coerce Object component, Vector3d origin, double width, @Coerce Object options, CallbackInfo ci) {
        LobbyTrackingOption.register(component, origin, width);
    }
}
