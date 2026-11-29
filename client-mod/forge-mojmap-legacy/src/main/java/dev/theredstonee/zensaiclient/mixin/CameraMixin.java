package dev.theredstonee.zensaiclient.mixin;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.core.camera.FreelookState;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import dev.theredstonee.zensaiclient.cinematic.CinematicHooks;
import dev.theredstonee.zensaiclient.core.cinematic.CameraPose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Freelook: solange aktiv, nimmt die Kamera die Freelook-Winkel statt des Blicks der Spielfigur.
 * Die Kamera-Position (dritte Person) folgt automatisch, weil Camera#setup sie aus der Rotation berechnet.
 */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	protected abstract void setPosition(double x, double y, double z);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Redirect(method = "setup",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"), require = 1)
	private float zensaiclient$freelookYaw(Entity entity, float partialTick) {
		FreelookState f = ZensaiClient.get().pvp().freelook();
		return f.active() ? f.yaw() : entity.getViewYRot(partialTick);
	}

	@Redirect(method = "setup",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"), require = 1)
	private float zensaiclient$freelookPitch(Entity entity, float partialTick) {
		FreelookState f = ZensaiClient.get().pvp().freelook();
		return f.active() ? f.pitch() : entity.getViewXRot(partialTick);
	}

	/**
	 * Kamera-Fahrten: am Ende von Camera#setup Position und Blick der Fahrt setzen und die Kamera als „losgelöst“ markieren
	 * (die eigene Figur wird gezeichnet, keine Hand in der ersten Person).
	 */
	@Inject(method = "setup", at = @At("TAIL"), require = 0)
	private void zensaiclient$cinematic(CallbackInfo ci) {
		CameraPose pose = CinematicHooks.frame();
		if (pose == null) return;
		setPosition(pose.x, pose.y, pose.z);
		setRotation(pose.yaw, pose.pitch);
		detached = true;
	}
}
