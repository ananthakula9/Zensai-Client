package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.ZensaiKeys;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.i18n.I18n;
import dev.theredstonee.zensaiclient.core.map.MapEngine;
import dev.theredstonee.zensaiclient.core.map.WorldMapUi;
import dev.theredstonee.zensaiclient.ui.Gfx;

/**
 * Vollbild-Weltkarte ({@link WorldMapUi} aus {@code core.map}); hier nur die Anbindung. Zeichnet den ganzen
 * Bildschirm selbst (kein Vanilla-Weichzeichner). Dieselbe Datei in allen Mojmap-Bäumen.
 */
public final class WorldMapScreen extends ZensaiUiScreen {
	private WorldMapScreen(WorldMapUi ui) {
		super(I18n.tr("map.title"), ui);
	}

	/** Öffnet die Weltkarte (null, solange die Karte nicht läuft). */
	public static WorldMapScreen create() {
		MapEngine engine = MapEngine.get();
		if (engine == null) return null;
		WorldMapUi.Host host = new WorldMapUi.Host() {
			@Override
			public void closeScreen() {
				Mc.setScreen(null);
			}

			@Override
			public void playClick() {
				new ZensaiMenuHost(null).playClick();
			}

			@Override
			public boolean isMapKey(int rawKey) {
				return ZensaiKeys.worldMap != null && rawKey == ZensaiKeys.boundKey(ZensaiKeys.worldMap);
			}
		};
		return new WorldMapScreen(new WorldMapUi(engine, host));
	}

	@Override
	protected boolean customBackground() {
		return true;
	}

	@Override
	protected void drawBackground(Gfx g, float partialTick) {
		// Die Karte deckt alles ab.
	}
}
