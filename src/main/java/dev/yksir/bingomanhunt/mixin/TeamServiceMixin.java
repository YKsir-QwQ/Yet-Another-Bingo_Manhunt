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
            BingoAccess.call(player, "sendMessage", NativeLobbyUi.text(Component.literal("猎人游戏仅有猎人与猎物两队，请在大厅选项上选择阵营")));
            ci.cancel();
        }
    }
    @Inject(method = "joinSpectators", at = @At("HEAD"), cancellable = true)
    private void manhunt$noEscape(@Coerce Object player, CallbackInfo ci) {
        var match = BingoBridge.match();
        java.util.UUID id = (java.util.UUID) BingoAccess.call(player, "getUuid");
        if (match != null && (match.hunters().contains(id) || match.prey().contains(id))) ci.cancel();
    }
}
