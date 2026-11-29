package dev.theredstonee.zensaiclient.mixin;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.ui.Gfx;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nur Minecraft 1.14: Die Fabric API hat dort noch keinen HUD-Callback – das Zensai-HUD
 * wird deshalb am Ende von Gui#render gezeichnet. (Nur in 1.14 in zensaiclient.mixins.json eingetragen.)
 */
@Mixin(Gui.class)
public abstract class HudMixin {
	@Inject(method = "render", at = @At("TAIL"), require = 1)
	private void zensaiclient$renderHud(CallbackInfo ci) {
		ZensaiClient client = ZensaiClient.get();
		//? if <1.15
		/*if (client != null) client.renderHud(Gfx.of());*/
	}
}
