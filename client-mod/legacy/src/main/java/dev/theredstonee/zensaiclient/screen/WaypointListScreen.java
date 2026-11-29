package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.i18n.I18n;
import dev.theredstonee.zensaiclient.core.map.MapEngine;
import dev.theredstonee.zensaiclient.core.waypoint.WaypointsUi;
import net.minecraft.client.gui.GuiScreen;

/**
 * Wegpunkte im Spiel ({@link WaypointsUi} aus {@code core.waypoint}); hier nur die Anbindung an diese Version.
 * Liste und Dialog sehen in allen Versionen gleich aus.
 */
public final class WaypointListScreen extends ZensaiUiScreen {
	public WaypointListScreen(GuiScreen parent) {
		this(parent, false);
	}

	private WaypointListScreen(GuiScreen parent, boolean onlyDialog) {
		super(I18n.tr("waypoints.title"), ui(parent, onlyDialog));
	}

	/** Nur der Dialog „Neuer Wegpunkt“ am eigenen Standort (Taste im Spiel). */
	public static WaypointListScreen newHere(GuiScreen parent) {
		return new WaypointListScreen(parent, true);
	}

	private static WaypointsUi ui(final GuiScreen parent, boolean onlyDialog) {
		WaypointsUi.Host host = new WaypointsUi.Host() {
			@Override
			public void closeScreen() {
				Mc.setScreen(parent);
			}

			@Override
			public void playClick() {
				new ZensaiMenuHost(null).playClick();
			}

			@Override
			public boolean isOpenKey(int rawKey) {
				ZensaiClient client = ZensaiClient.get();
				return client != null && client.modules().waypointListKey.get().equals(new ZensaiMenuHost(null).keyNameOf(rawKey));
			}
		};
		return onlyDialog ? WaypointsUi.dialogOnly(MapEngine.get(), host) : new WaypointsUi(MapEngine.get(), host);
	}
}
