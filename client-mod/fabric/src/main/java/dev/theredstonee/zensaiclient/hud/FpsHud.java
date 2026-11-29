package dev.theredstonee.zensaiclient.hud;

import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.module.HudModule;

/** Bilder pro Sekunde. */
public final class FpsHud extends TextHudElement {
	public FpsHud(HudModule module) {
		super(module);
	}

	@Override
	protected long valueKey(boolean preview) {
		return Mc.fps();
	}

	@Override
	protected String format(long key) {
		return key + " FPS";
	}
}
