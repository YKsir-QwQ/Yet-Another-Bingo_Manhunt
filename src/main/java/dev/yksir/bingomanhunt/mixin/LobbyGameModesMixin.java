package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import java.util.List;
import java.util.Map;
import kotlin.Unit;
import kotlin.jvm.functions.Function1;
import me.jfenn.bingo.platform.IPlayerHandle;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(targets = "me.jfenn.bingo.common.menu.GameModesKt", remap = false)
public abstract class LobbyGameModesMixin {
    @ModifyArgs(method = "registerGameModes", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerIconButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;Lorg/joml/Vector3d;Ljava/lang/String;Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/common/menu/Property;Ljava/util/List;Lme/jfenn/bingo/common/menu/Property;DD" + LobbyControls.PERMISSION + "Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)V"))
    private static void manhunt$replaceLockout(Args args) {
        if (!(args.get(0) instanceof LobbyNativePages.MatchOptions page)) return;
        var title = Component.translatable("bingo_manhunt.dizzy_name");
        args.set(2, ""); // The custom glyph uses its own font.
        args.set(3, NativeLobbyUi.text(title));
        args.set(5, List.of(NativeLobbyUi.text(title.copy().withColor(0x55ff55)),
                NativeLobbyUi.text(Component.translatable("bingo_manhunt.dizzy.hint"))));
        args.set(6, page.computedProperty(() -> ManhuntRuntime.current().data.dizzy));
        args.set(10, (Function1<IPlayerHandle, Unit>) player -> {
            var runtime = ManhuntRuntime.current();
            runtime.configure(Map.of("dizzy", Boolean.toString(!runtime.data.dizzy)));
            return Unit.INSTANCE;
        });
        NativeLobbyUi.label(page, new Vector3d((Vector3d) args.get(1)).add(0, .2, 0),
                () -> ManhuntUiText.dizzyGlyph().withColor(ManhuntRuntime.current().data.dizzy ? 0 : 0xaaaaaa), 1.6f);
    }
    @ModifyArgs(method = "registerGameModes", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/common/menu/ButtonKt;registerTileButton$default(Lme/jfenn/bingo/common/menu/MenuComponent;Lorg/joml/Vector3d;Ljava/lang/String;Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/common/menu/Property;FLjava/util/List;Lme/jfenn/bingo/common/menu/Property;Lme/jfenn/bingo/common/menu/Property;Ljava/lang/String;Lme/jfenn/bingo/platform/IDisplayEntity$Brightness;DD" + LobbyControls.PERMISSION + "Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)V"))
    private static void manhunt$makeRoom(Args args) {
        if (args.get(0) instanceof LobbyNativePages.MatchOptions page) {
            // The features are already on this page. Use the full-width tile for Hardcore.
            var title = Component.translatable("bingo_manhunt.hardcore");
            args.set(2, null);
            args.set(3, NativeLobbyUi.text(title));
            args.set(6, List.of(NativeLobbyUi.text(title.copy().withColor(0xff5555)),
                    NativeLobbyUi.text(Component.translatable("bingo_manhunt.hardcore.hint"))));
            args.set(8, page.computedProperty(() -> ManhuntRuntime.current().data.hardcore));
            args.set(14, (Function1<IPlayerHandle, Unit>) player -> {
                var runtime = ManhuntRuntime.current();
                runtime.configure(Map.of("hardcore", Boolean.toString(!runtime.data.hardcore)));
                return Unit.INSTANCE;
            });
            // Kotlin default arguments: provide our tooltip and active property explicitly.
            args.set(15, (int) args.get(15) & ~((1 << 5) | (1 << 7)));
            return;
        }
        Vector3d previous = args.get(1);
        args.set(1, new Vector3d(previous).add(0.65, 0, 0));
        args.set(2, null);
        args.set(11, 1.2);
    }
    @Inject(method = "registerGameModes", at = @At("RETURN"))
    private static void manhunt$entry(@Coerce Object component, Vector3d origin, @Coerce Object state, @Coerce Object options, CallbackInfo ci) {
        if (!(component instanceof LobbyNativePages.MatchOptions)) LobbyManhuntOption.register(component, origin);
    }
}
