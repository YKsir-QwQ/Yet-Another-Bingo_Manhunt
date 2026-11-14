package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import java.util.*;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "me.jfenn.bingo.common.menu.SpawnDistanceKt", remap = false)
public abstract class LobbyHardcoreMixin {
    @Inject(method = "registerSpawnDistance", at = @At("RETURN"))
    private static void manhunt$hardcore(@Coerce Object component, Vector3d origin, double width, @Coerce Object options, CallbackInfo ci) {
        NativeLobbyUi.title(component, new Vector3d(origin).add(0, -1.55, 0), width, Component.translatable("bingo_manhunt.extra_modes"));
        NativeLobbyUi.textOnlyButton(component, new Vector3d(origin).add(0, -2.15, 0), width, 0.43,
                () -> Component.translatable("bingo_manhunt.hardcore"), () -> ManhuntRuntime.current().data.hardcore,
                player -> ManhuntRuntime.current().configure(Map.of("hardcore", Boolean.toString(!ManhuntRuntime.current().data.hardcore))),
                () -> List.of(Component.translatable("bingo_manhunt.hardcore").withColor(0xff5555), Component.translatable("bingo_manhunt.hardcore.hint")), LobbyLayout.MODE_TEXT_SCALE);
        NativeLobbyUi.textOnlyButton(component, new Vector3d(origin).add(0, -2.72, 0), width, 0.43,
                () -> Component.translatable("bingo_manhunt.attach_spectating"), () -> ManhuntRuntime.current().data.attachSpectating,
                player -> ManhuntRuntime.current().configure(Map.of("attachSpectating", Boolean.toString(!ManhuntRuntime.current().data.attachSpectating))),
                () -> List.of(Component.translatable("bingo_manhunt.attach_spectating").withColor(0x55ff55),
                        Component.translatable("bingo_manhunt.attach_spectating.hint"),
                        Component.translatable("bingo_manhunt.attach_spectating.warning").withColor(0xff5555)), 0.56f);
    }
}
