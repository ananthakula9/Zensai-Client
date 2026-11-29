package dev.theredstonee.zensaiclient;

import dev.theredstonee.zensaiclient.core.input.MouseScaler;
import dev.theredstonee.zensaiclient.dev.HookStats;
import net.minecraft.util.MouseHelper;

/**
 * Ersetzt {@code Minecraft.mouseHelper}: teilt die Mausbewegung während des Zooms durch den
 * Zoom-Faktor (langsamere Maus). Ohne Zoom bleiben die Werte unverändert.
 */
final class ZoomMouseHelper extends MouseHelper {
	private final ZensaiClient client;
	private final MouseScaler scaler = new MouseScaler();

	ZoomMouseHelper(ZensaiClient client) {
		this.client = client;
	}

	@Override
	public void mouseXYChange() {
		super.mouseXYChange();
		HookStats.mouse++;
		scaler.scale(deltaX, deltaY, client.mouseDivisor());
		deltaX = scaler.x();
		deltaY = scaler.y();
	}
}
