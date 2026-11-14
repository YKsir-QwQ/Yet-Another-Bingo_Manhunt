package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets = "me.jfenn.bingo.common.menu.MenuPageKt", remap = false)
public abstract class LobbySpectatorOptionMixin {
    @ModifyArgs(method = "createRootPage$lambda$0", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerTileButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;Lorg/joml/Vector3d;Ljava/lang/String;Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/common/menu/Property;FLjava/util/List;Lme/jfenn/bingo/common/menu/Property;Lme/jfenn/bingo/common/menu/Property;Ljava/lang/String;Lme/jfenn/bingo/platform/IDisplayEntity$Brightness;DDLkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)V"))
    private static void manhunt$spectator(Args args) {
        Vector3d start = args.get(1); double width = args.get(11);
        NativeLobbyUi.action(args.get(0), new Vector3d(start).add(0, -0.5, 0), width, 0.4, null,
                () -> Component.translatable("bingo_manhunt.join_spectator"), true,
                player -> BingoBridge.selectSpectator((java.util.UUID) BingoAccess.call(player, "getUuid")),
                () -> java.util.List.of(Component.translatable("bingo_manhunt.join_spectator.hint")), NativeLobbyUi.NATIVE_TEXT_SCALE);
    }
    @ModifyArgs(method = "createRootPage$lambda$0", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerTileButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;Lorg/joml/Vector3d;Ljava/lang/String;Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/common/menu/Property;FLjava/util/List;Lme/jfenn/bingo/common/menu/Property;Lme/jfenn/bingo/common/menu/Property;Ljava/lang/String;Lme/jfenn/bingo/platform/IDisplayEntity$Brightness;DDLkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)V"))
    private static void manhunt$moveReset(Args args) { args.set(1, new Vector3d((Vector3d) args.get(1)).add(0, -0.55, 0)); }
}
