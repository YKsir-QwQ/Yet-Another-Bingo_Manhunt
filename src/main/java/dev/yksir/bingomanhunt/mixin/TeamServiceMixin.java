package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.*;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.team.TeamService", remap = false)
public abstract class TeamServiceMixin {
    @Inject(method = "joinTeam", at = @At("HEAD"), cancellable = true)
    private void manhunt$fixedFaction(@Coerce Object player, @Coerce Object team, CallbackInfo ci) {
        if (BingoBridge.match() != null) { ci.cancel(); return; }
        if (ManhuntSpawns.active() && !java.util.Set.of(BingoBridge.HUNTERS, BingoBridge.PREY).contains(BingoBridge.teamId(team))) {
            BingoAccess.call(player, "sendMessage", NativeLobbyUi.text(Component.translatable("bingo_manhunt.team.choose")));
            ci.cancel();
        }
    }
    @Inject(method = "joinSpectators", at = @At("HEAD"), cancellable = true)
    private void manhunt$onlyTwoFactions(@Coerce Object player, CallbackInfo ci) {
        if (ManhuntSpawns.active()) ci.cancel();
    }
}
