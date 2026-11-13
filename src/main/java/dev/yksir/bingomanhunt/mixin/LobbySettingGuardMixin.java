package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import kotlin.jvm.functions.Function1;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.common.menu.Property;
import me.jfenn.bingo.platform.text.IText;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "me.jfenn.bingo.common.menu.ButtonKt", remap = false)
public abstract class LobbySettingGuardMixin {
    @ModifyVariable(method = "registerButtonInteraction", at = @At("HEAD"), argsOnly = true, name = "tooltipProp")
    private static Property<List<IText>> manhunt$disabledHint(Property<List<IText>> tooltip) {
        if (!LobbySettingGuard.sharedControl()) return tooltip;
        String hintKey = LobbySettingGuard.disabledHintKey();
        return (owner, property) -> {
            List<IText> original = tooltip.getValue(owner, property);
            if (!ManhuntSpawns.active()) return original;
            var lines = original == null ? new ArrayList<IText>() : new ArrayList<>(original);
            lines.add((IText) NativeLobbyUi.text(Component.translatable("bingo_manhunt.disabled_in_manhunt").withColor(0xff5555)));
            lines.add((IText) NativeLobbyUi.text(Component.translatable("bingo_manhunt." + hintKey).withColor(0xff6666)));
            return lines;
        };
    }
    @ModifyVariable(method = "registerButtonInteraction", at = @At("HEAD"), argsOnly = true, name = "permissionGetter")
    private static Function1<IPlayerHandle, Boolean> manhunt$guardSharedSetting(Function1<IPlayerHandle, Boolean> permission) {
        if (!LobbySettingGuard.sharedControl()) return permission;
        return player -> !ManhuntSpawns.active() && (permission == null ? BingoBridge.mayConfigure(player.getUuid()) : permission.invoke(player));
    }
}
