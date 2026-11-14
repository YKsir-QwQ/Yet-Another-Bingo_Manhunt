package dev.yksir.bingomanhunt.mixin;
import dev.yksir.bingomanhunt.*;
import net.minecraft.network.chat.Component;
import me.jfenn.bingo.platform.IPlayerHandle;
import me.jfenn.bingo.platform.text.IText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets = "me.jfenn.bingo.common.game.GameService", remap = false)
public abstract class GameServiceMixin {
    @ModifyVariable(method = "start", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean manhunt$allowUnchosenSpectators(boolean original) { return ManhuntSpawns.active() || original; }
    @Inject(method = "end", at = @At("HEAD"), cancellable = true)
    private void manhunt$timeout(@Coerce Object reason, CallbackInfo ci) {
        BingoBridge.resolveHardcoreTimeout(reason);
        if (BingoBridge.timeout(reason)) ci.cancel();
    }
    @Inject(method = "end", at = @At("RETURN"))
    private void manhunt$endVoiceGroups(@Coerce Object reason, CallbackInfo ci) { ManhuntVoiceChat.end(); }
    @Redirect(method = "start", at = @At(value = "INVOKE", target =
            "Lme/jfenn/bingo/platform/IPlayerHandle;sendTitle(Lme/jfenn/bingo/platform/text/IText;Lme/jfenn/bingo/platform/text/IText;)V"))
    private void manhunt$startingTitle(IPlayerHandle player, IText title, IText subtitle) {
        ManhuntOpeningText.send(player, title, subtitle);
    }
    @Inject(method = "start", at = @At("HEAD"), cancellable = true)
    private void manhunt$validate(boolean ignoreWarnings, boolean allowSpectators, CallbackInfoReturnable<Boolean> cir) {
        String error = BingoBridge.validateStart();
        if (error != null) {
            ManhuntRuntime.current().server.getPlayerList().broadcastSystemMessage(Component.literal(error), false);
            cir.setReturnValue(false);
        }
    }
    @Inject(method = "start", at = @At("RETURN"))
    private void manhunt$participants(boolean ignoreWarnings, boolean allowSpectators, CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())) BingoBridge.rememberParticipants();
    }
}
