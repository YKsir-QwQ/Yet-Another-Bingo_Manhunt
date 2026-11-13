package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import me.jfenn.bingo.common.menu.MenuComponent;
import me.jfenn.bingo.common.options.OptionsService;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Retain all six original feature controls and fit the vanilla gamerule in a fourth row. */
@Mixin(targets = "me.jfenn.bingo.common.menu.FeaturesKt", remap = false)
public abstract class LobbyFeaturesMixin {
    @ModifyArgs(method = "registerFeatures", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerIconButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;Lorg/joml/Vector3d;Ljava/lang/String;Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/common/menu/Property;Ljava/util/List;Lme/jfenn/bingo/common/menu/Property;DDLkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)V"))
    private static void manhunt$featureRows(Args args, MenuComponent component, Vector3d origin, OptionsService service) {
        Vector3d position = args.get(1);
        double row = Math.rint((origin.y - position.y - 1.2) / 0.7);
        args.set(1, new Vector3d(position.x, origin.y - 0.95 - row * 0.5, position.z));
        args.set(8, 0.4);
    }
    @Inject(method = "registerFeatures", at = @At("RETURN"))
    private static void manhunt$locatorBar(@Coerce Object component, Vector3d origin, @Coerce Object service, CallbackInfo ci) {
        NativeLobbyUi.button(component, new Vector3d(origin).add(0, -2.45, 0), 2.5, 0.4,
                () -> Component.translatable("bingo_manhunt.vanilla_locator_bar"),
                () -> ManhuntRuntime.current() == null || ManhuntRuntime.current().locatorBarEnabled(), false,
                player -> ManhuntRuntime.current().toggleLocatorBar());
    }
}
