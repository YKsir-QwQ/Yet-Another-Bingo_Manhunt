package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import net.minecraft.network.chat.Component;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep the six original controls at their original height so their icons and captions align. */
@Mixin(targets = "me.jfenn.bingo.common.menu.FeaturesKt", remap = false)
public abstract class LobbyFeaturesMixin {
    @Inject(method = "registerFeatures", at = @At("RETURN"))
    private static void manhunt$locatorBar(@Coerce Object component, Vector3d origin, @Coerce Object service, CallbackInfo ci) {
        int from = NativeLobbyUi.entityCount(component);
        NativeLobbyUi.button(component, new Vector3d(origin).add(0.65, -3.15, 0), 1.2, 0.42,
                () -> Component.translatable("bingo_manhunt.vanilla_locator_bar"),
                () -> ManhuntRuntime.current() == null || ManhuntRuntime.current().locatorBarEnabled(), false,
                player -> ManhuntRuntime.current().toggleLocatorBar());
        chestButton(component, new Vector3d(origin).add(-0.65, -3.15, 0), 1.2);
        NativeLobbyUi.branch(component, from, ManhuntSpawns::active, page -> {
            NativeLobbyUi.button(page, new Vector3d(origin).add(-0.65, -3.15, 0), 1.2, 0.42,
                    () -> Component.translatable("bingo_manhunt.team_tp"), () -> ManhuntRuntime.current().data.teamTeleport, false,
                    player -> ManhuntRuntime.current().configure(java.util.Map.of("teamTeleport", Boolean.toString(!ManhuntRuntime.current().data.teamTeleport))),
                    () -> java.util.List.of(Component.translatable("bingo_manhunt.team_tp").withColor(0x55ff55), Component.translatable("bingo_manhunt.team_tp.hint")), 0.4f);
            chestButton(page, new Vector3d(origin).add(0.3, -3.15, 0), 0.6);
            NativeLobbyUi.button(page, new Vector3d(origin).add(0.95, -3.15, 0), 0.6, 0.42,
                    () -> Component.translatable("bingo_manhunt.vanilla_locator_bar_short"), () -> ManhuntRuntime.current().locatorBarEnabled(), false,
                    player -> ManhuntRuntime.current().toggleLocatorBar(), java.util.List::of, 0.4f);
        });
    }
    private static void chestButton(Object component, Vector3d position, double width) {
        NativeLobbyUi.button(component, position, width, 0.42,
                () -> Component.translatable("bingo_manhunt.team_chest"), () -> ManhuntRuntime.current().data.teamChest, false,
                player -> ManhuntRuntime.current().configure(java.util.Map.of("teamChest", Boolean.toString(!ManhuntRuntime.current().data.teamChest))),
                () -> java.util.List.of(Component.translatable("bingo_manhunt.team_chest").withColor(0x55ff55), Component.translatable("bingo_manhunt.team_chest.hint")), 0.4f);
    }
}
