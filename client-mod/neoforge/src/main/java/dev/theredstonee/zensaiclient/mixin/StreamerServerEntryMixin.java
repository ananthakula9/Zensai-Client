package dev.theredstonee.zensaiclient.mixin;

import dev.theredstonee.zensaiclient.core.streamer.StreamerMode;
import dev.theredstonee.zensaiclient.qol.QolHooks;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Streamer-Modus: Servernamen, die wie eine Adresse aussehen („play.example.net“), werden in der Serverliste nur für
 * das Zeichnen verborgen – der gespeicherte Name bleibt unverändert (vor dem Zeichnen getauscht, danach zurück).
 */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
public abstract class StreamerServerEntryMixin {
	@Shadow
	@Final
	private ServerData serverData;

	@Unique
	private String zensaiclient$name;

	@Unique
	private void zensaiclient$hide() {
		zensaiclient$show();
		if (serverData != null && QolHooks.hideServerName(serverData.name)) {
			zensaiclient$name = serverData.name;
			serverData.name = StreamerMode.HIDDEN_ADDRESS;
		}
	}

	@Unique
	private void zensaiclient$show() {
		if (zensaiclient$name != null && serverData != null) serverData.name = zensaiclient$name;
		zensaiclient$name = null;
	}

	//? if >=26.1 {
	/*@Inject(method = "extractContent(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZF)V", at = @At("HEAD"), require = 0)
	private void zensaiclient$before(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered,
			float partialTick, CallbackInfo ci) {
		zensaiclient$hide();
	}

	@Inject(method = "extractContent(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZF)V", at = @At("RETURN"), require = 0)
	private void zensaiclient$after(net.minecraft.client.gui.GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered,
			float partialTick, CallbackInfo ci) {
		zensaiclient$show();
	}
	*///?} elif >=1.21.9 {
	/*@Inject(method = "renderContent(Lnet/minecraft/client/gui/GuiGraphics;IIZF)V", at = @At("HEAD"), require = 0)
	private void zensaiclient$before(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, boolean hovered, float partialTick,
			CallbackInfo ci) {
		zensaiclient$hide();
	}

	@Inject(method = "renderContent(Lnet/minecraft/client/gui/GuiGraphics;IIZF)V", at = @At("RETURN"), require = 0)
	private void zensaiclient$after(net.minecraft.client.gui.GuiGraphics g, int mouseX, int mouseY, boolean hovered, float partialTick,
			CallbackInfo ci) {
		zensaiclient$show();
	}
	*///?} elif >=1.20 {
	@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIIIIIIZF)V", at = @At("HEAD"), require = 0)
	private void zensaiclient$before(net.minecraft.client.gui.GuiGraphics g, int index, int top, int left, int width, int height,
			int mouseX, int mouseY, boolean hovered, float partialTick, CallbackInfo ci) {
		zensaiclient$hide();
	}

	@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIIIIIIZF)V", at = @At("RETURN"), require = 0)
	private void zensaiclient$after(net.minecraft.client.gui.GuiGraphics g, int index, int top, int left, int width, int height,
			int mouseX, int mouseY, boolean hovered, float partialTick, CallbackInfo ci) {
		zensaiclient$show();
	}
	//?} elif >=1.16 {
	/*@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;IIIIIIIZF)V", at = @At("HEAD"), require = 0)
	private void zensaiclient$before(com.mojang.blaze3d.vertex.PoseStack pose, int index, int top, int left, int width, int height,
			int mouseX, int mouseY, boolean hovered, float partialTick, CallbackInfo ci) {
		zensaiclient$hide();
	}

	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;IIIIIIIZF)V", at = @At("RETURN"), require = 0)
	private void zensaiclient$after(com.mojang.blaze3d.vertex.PoseStack pose, int index, int top, int left, int width, int height,
			int mouseX, int mouseY, boolean hovered, float partialTick, CallbackInfo ci) {
		zensaiclient$show();
	}
	*///?} else {
	/*@Inject(method = "render(IIIIIIIZF)V", at = @At("HEAD"), require = 0)
	private void zensaiclient$before(int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered,
			float partialTick, CallbackInfo ci) {
		zensaiclient$hide();
	}

	@Inject(method = "render(IIIIIIIZF)V", at = @At("RETURN"), require = 0)
	private void zensaiclient$after(int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovered,
			float partialTick, CallbackInfo ci) {
		zensaiclient$show();
	}
	*///?}
}
