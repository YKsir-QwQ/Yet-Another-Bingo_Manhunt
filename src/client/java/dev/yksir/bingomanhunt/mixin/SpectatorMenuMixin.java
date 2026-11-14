package dev.yksir.bingomanhunt.mixin;

import java.util.*;
import dev.yksir.bingomanhunt.client.ManhuntClient;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.spectator.categories.TeleportToPlayerMenuCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(TeleportToPlayerMenuCategory.class)
public abstract class SpectatorMenuMixin {
    @ModifyVariable(method = "<init>(Ljava/util/Collection;)V", at = @At("HEAD"), argsOnly = true)
    private static Collection<PlayerInfo> manhunt$teamOnly(Collection<PlayerInfo> players) {
        var view = ManhuntClient.view;
        if (view == null || !view.spectator() || !"eliminated".equals(view.role()) || !"PLAYING".equals(view.phase())) return players;
        Set<String> allowed = new HashSet<>();
        if (view.spectatorTargets() != null) for (var target : view.spectatorTargets()) allowed.add(target.id());
        return players.stream().filter(player -> allowed.contains(player.getProfile().id().toString())).toList();
    }
}
