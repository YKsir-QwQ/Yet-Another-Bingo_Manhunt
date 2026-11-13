package dev.yksir.bingomanhunt.mixin;

import dev.yksir.bingomanhunt.*;
import java.util.List;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.IPlayerManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "me.jfenn.bingo.common.scoring.ScoreUpdateService", remap = false)
public abstract class ScoreNotificationPrivacyMixin {
    @Redirect(method = "sendItemCaptured", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/platform/IPlayerManager;getPlayers()Ljava/util/List;"))
    private List<IPlayerHandle> manhunt$hideCapture(IPlayerManager manager, @Coerce Object profile,
            @Coerce Object team, @Coerce Object objective, @Coerce Object card) {
        var players = manager.getPlayers();
        if (!BingoBridge.HUNTERS.equals(BingoBridge.teamId(team))) return players;
        return players.stream().filter(player -> !BingoPrivacy.prey(player.getUuid())).toList();
    }
}
