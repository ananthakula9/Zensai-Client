package dev.theredstonee.zensaiclient.mixin;

import dev.theredstonee.zensaiclient.ZensaiClient;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//? if >=1.21.9 {
/*import net.minecraft.client.input.MouseButtonEvent;
*///?}

/**
 * Strg+Klick auf eine Chat-Zeile kopiert sie in die Zwischenablage; Klick auf markierte Koordinaten bzw.
 * „[Als Link teilen]“ geht an {@link dev.theredstonee.zensaiclient.qol.ChatLinks} (ab 1.16).
 */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
	//? if >=1.21.11 {
	/*@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 1)
	private void zensaiclient$copyLine(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		int b = event.button() == dev.theredstonee.zensaiclient.compat.Keys.MOUSE_LEFT ? 0
				: event.button() == dev.theredstonee.zensaiclient.compat.Keys.MOUSE_RIGHT ? 1 : -1;
		if (!dev.theredstonee.zensaiclient.qol.QolHooks.copyAllowed(b, zensaiclient$control())) return;
		if (zensaiclient$copy(event.x(), event.y())) cir.setReturnValue(true);
	}

	// Ab 1.21.11 sucht Vanilla beim Klick nur Stile mit Klick-Aktion – Stile, die nur einen Einfüge-Text tragen (unsere
	// Marker: „[Add]“, Koordinaten, „[Als Link teilen]“), nur mit Umschalt (includeInsertions(insertionClickMode())).
	// Ohne das kam ein normaler Klick nie bei handleComponentClicked an. Stile mit Einfüge-Text immer finden: Vanilla
	// macht mit ihnen ohne Umschalt weiterhin nichts (handleComponentClicked(…, false) ohne Klick-Aktion = false).
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "mouseClicked", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;includeInsertions(Z)Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;"),
			require = 1)
	private boolean zensaiclient$findMarkers(boolean includeInsertions) {
		return true;
	}

	@Inject(method = "handleComponentClicked(Lnet/minecraft/network/chat/Style;Z)Z", at = @At("HEAD"), cancellable = true, require = 1)
	private void zensaiclient$chatLink(net.minecraft.network.chat.Style style, boolean insert, CallbackInfoReturnable<Boolean> cir) {
		if (!zensaiclient$shift() && dev.theredstonee.zensaiclient.qol.ChatLinks.onClick(style)) cir.setReturnValue(true);
	}
	*///?} elif >=1.21.9 {
	/*@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 1)
	private void zensaiclient$copyLine(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
		int b = event.button() == dev.theredstonee.zensaiclient.compat.Keys.MOUSE_LEFT ? 0
				: event.button() == dev.theredstonee.zensaiclient.compat.Keys.MOUSE_RIGHT ? 1 : -1;
		if (dev.theredstonee.zensaiclient.qol.QolHooks.copyAllowed(b, zensaiclient$control())
				&& zensaiclient$copy(event.x(), event.y())) {
			cir.setReturnValue(true);
			return;
		}
		if (b == 0 && !zensaiclient$shift() && dev.theredstonee.zensaiclient.qol.ChatLinks.onClick(
				dev.theredstonee.zensaiclient.compat.ChatLines.chat().getClickedComponentStyleAt(event.x(), event.y()))) {
			cir.setReturnValue(true);
		}
	}
	*///?} elif >=1.16 {
	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 1)
	private void zensaiclient$copyLine(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
		if (dev.theredstonee.zensaiclient.qol.QolHooks.copyAllowed(button, zensaiclient$control())
				&& zensaiclient$copy(mouseX, mouseY)) {
			cir.setReturnValue(true);
			return;
		}
		if (button == 0 && !zensaiclient$shift() && dev.theredstonee.zensaiclient.qol.ChatLinks.onClick(
				dev.theredstonee.zensaiclient.compat.ChatLines.chat().getClickedComponentStyleAt(mouseX, mouseY))) {
			cir.setReturnValue(true);
		}
	}
	//?} else {
	/*@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 1)
	private void zensaiclient$copyLine(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
		if (!dev.theredstonee.zensaiclient.qol.QolHooks.copyAllowed(button, zensaiclient$control())) return;
		if (zensaiclient$copy(mouseX, mouseY)) cir.setReturnValue(true);
	}
	*///?}

	/** Strg+Klick: Zeile kopieren (true = verbraucht). */
	private static boolean zensaiclient$copy(double x, double y) {
		ZensaiClient client = ZensaiClient.get();
		return client != null && client.chat().onChatClick(x, y, true);
	}

	/** Strg (bzw. Cmd auf macOS) gedrückt? */
	private static boolean zensaiclient$control() {
		//? if >=1.21.9 {
		/*return net.minecraft.client.Minecraft.getInstance().hasControlDown();
		*///?} else
		return net.minecraft.client.gui.screens.Screen.hasControlDown();
	}

	/** Umschalt gedrückt (dann fügt Vanilla den Einfüge-Text ein)? */
	private static boolean zensaiclient$shift() {
		//? if >=1.21.9 {
		/*return net.minecraft.client.Minecraft.getInstance().hasShiftDown();
		*///?} else
		return net.minecraft.client.gui.screens.Screen.hasShiftDown();
	}
}
