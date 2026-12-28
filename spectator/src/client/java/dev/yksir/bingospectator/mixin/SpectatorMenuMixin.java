package dev.yksir.bingospectator.mixin;

import java.util.*;
import dev.yksir.bingospectator.client.SpectatorClient;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.spectator.categories.TeleportToPlayerMenuCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(TeleportToPlayerMenuCategory.class)
public abstract class SpectatorMenuMixin {
    @ModifyVariable(method = "<init>(Ljava/util/Collection;)V", at = @At("HEAD"), argsOnly = true)
    private static Collection<PlayerInfo> bingoSpectator$teamOnly(Collection<PlayerInfo> players) {
        var view = SpectatorClient.view;
        if (!view.active()) return players;
        Set<UUID> allowed = new HashSet<>();
        for (var target : view.targets()) allowed.add(target.id());
        return players.stream().filter(player -> allowed.contains(player.getProfile().id())).toList();
    }
}
