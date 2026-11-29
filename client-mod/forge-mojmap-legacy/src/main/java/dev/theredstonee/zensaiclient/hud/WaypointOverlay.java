package dev.theredstonee.zensaiclient.hud;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.core.waypoint.WaypointHud;
import dev.theredstonee.zensaiclient.ui.Gfx;
import dev.theredstonee.zensaiclient.ui.GfxCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

/** Wegpunkte in der Welt: Das Zeichnen steckt in {@link WaypointHud}, hier nur Kamera und Zeichenfläche dieser Version. */
public final class WaypointOverlay {
	private final ZensaiModules modules;
	private final WaypointHud hud = new WaypointHud();

	public WaypointOverlay(ZensaiModules modules) {
		this.modules = modules;
	}

	public void render(Gfx g, Font font) {
		if (!modules.waypoints.isEnabled()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		hud.draw(GfxCanvas.of(g, font), modules, ZensaiClient.get().waypoints().visible(), ZensaiClient.get().waypoints().target(), Mc.cameraX(), Mc.cameraY(),
				Mc.cameraZ(), Mc.cameraYaw(), Mc.cameraPitch(), ZensaiClient.get().worldFov(), g.width(), g.height());
	}
}
