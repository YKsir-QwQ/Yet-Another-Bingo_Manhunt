package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.network.chat.Component;

@Mixin(targets = "me.jfenn.bingo.common.menu.GoalKt", remap = false)
public abstract class LobbyGoalMixin {
    @Unique private static int manhunt$goalStart;
    @Inject(method = "registerCardGoal", at = @At("HEAD"))
    private static void manhunt$start(@Coerce Object component, Vector3d origin, @Coerce Object state, @Coerce Object options, @Coerce Object text, CallbackInfo ci) { manhunt$goalStart = NativeLobbyUi.entityCount(component); }
    @Inject(method = "registerCardGoal", at = @At("RETURN"))
    private static void manhunt$separateGoals(@Coerce Object component, Vector3d origin, @Coerce Object state, @Coerce Object options, @Coerce Object text, CallbackInfo ci) {
        NativeLobbyUi.branch(component, manhunt$goalStart, ManhuntSpawns::active, page -> {
            NativeLobbyUi.title(page, new Vector3d(origin).add(0, -0.4, 0), 2.0, Component.translatable("bingo_manhunt.goal"));
            for (int i = 0; i < 2; i++) {
                String role = i == 0 ? "hunter" : "prey";
                NativeLobbyUi.textOnlyButton(page, LobbyLayout.goalPosition(origin, i), 2.0, LobbyLayout.GOAL_HEIGHT,
                        () -> Component.translatable("bingo_manhunt." + role).append(": ").append(ManhuntUiText.goalLabel(role.equals("hunter") ? ManhuntRuntime.current().data.hunterGoal : ManhuntRuntime.current().data.preyGoal)),
                        () -> false, player -> ManhuntRuntime.current().openOptions(NativeLobbyUi.player(player), role), java.util.List::of, 0.4f);
            }
        });
    }
}
