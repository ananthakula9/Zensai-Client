package dev.theredstonee.zensaiclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.dev.HookStats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.client.Camera;
//? if <26.1
import net.minecraft.client.renderer.GameRenderer;

/**
 * Zoom: teilt das Sichtfeld der Welt durch den aktuellen Zoom-Faktor; während einer Kamera-Fahrt gilt deren Sichtfeld.
 * Bis 1.21.11: GameRenderer#getFov (double bis 1.21.1, float ab 1.21.2; nur mit useFovSetting,
 * damit die Hand nicht mitzoomt). Ab 26.1: Camera#calculateFov (reines Welt-Sichtfeld).
 */
//? if >=26.1 {
/*@Mixin(Camera.class)
*///?} else
@Mixin(GameRenderer.class)
public abstract class FovMixin {
	//? if >=26.1 {
	/*@ModifyReturnValue(method = "calculateFov", at = @At("RETURN"), require = 1)
	private float zensaiclient$applyZoom(float fov) {
		HookStats.fov++;
		dev.theredstonee.zensaiclient.core.cinematic.CameraPose cinematic = dev.theredstonee.zensaiclient.cinematic.CinematicHooks.frame();
		if (cinematic != null && cinematic.fov > 0) return cinematic.fov;
		double factor = ZensaiClient.get().updateZoom();
		float result = factor == 1.0 ? fov : (float) (fov / factor);
		ZensaiClient.get().setWorldFov(result);
		return result;
	}
	*///?} elif >=1.21.2 {
	/*@ModifyReturnValue(method = "getFov", at = @At("RETURN"), require = 1)
	private float zensaiclient$applyZoom(float fov, Camera camera, float partialTick, boolean useFovSetting) {
		HookStats.fov++;
		if (!useFovSetting) return fov;
		dev.theredstonee.zensaiclient.core.cinematic.CameraPose cinematic = dev.theredstonee.zensaiclient.cinematic.CinematicHooks.frame();
		if (cinematic != null && cinematic.fov > 0) return cinematic.fov;
		double factor = ZensaiClient.get().updateZoom();
		float result = factor == 1.0 ? fov : (float) (fov / factor);
		ZensaiClient.get().setWorldFov(result);
		return result;
	}
	*///?} else {
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"), require = 1)
	private double zensaiclient$applyZoom(double fov, Camera camera, float partialTick, boolean useFovSetting) {
		HookStats.fov++;
		// Nur das Welt-Sichtfeld zoomen, nicht die Hand.
		if (!useFovSetting) return fov;
		// Kamera-Fahrt: Sichtfeld der Fahrt (ohne Zoom).
		dev.theredstonee.zensaiclient.core.cinematic.CameraPose cinematic = dev.theredstonee.zensaiclient.cinematic.CinematicHooks.frame();
		if (cinematic != null && cinematic.fov > 0) return cinematic.fov;
		double factor = ZensaiClient.get().updateZoom();
		double result = factor == 1.0 ? fov : fov / factor;
		ZensaiClient.get().setWorldFov(result);
		return result;
	}
	//?}
}
