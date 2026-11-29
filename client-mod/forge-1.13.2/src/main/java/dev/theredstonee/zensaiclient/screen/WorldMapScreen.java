package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.ZensaiKeys;
import dev.theredstonee.zensaiclient.core.map.MapEngine;
import dev.theredstonee.zensaiclient.core.map.WorldMapUi;
import dev.theredstonee.zensaiclient.core.waypoint.WaypointsUi;
import net.minecraft.client.Minecraft;

/** Vollbild-Weltkarte ({@link WorldMapUi} aus {@code core.map}) für Forge 1.13.2; hier nur die Anbindung. */
public final class WorldMapScreen extends ZensaiUiScreen {
	private WorldMapScreen(WorldMapUi ui) {
		super(ui);
	}

	/** Öffnet die Weltkarte (null, solange die Karte nicht läuft). */
	public static WorldMapScreen create() {
		MapEngine engine = MapEngine.get();
		if (engine == null) return null;
		WorldMapUi.Host host = new WorldMapUi.Host() {
			@Override
			public void closeScreen() {
				Minecraft.getInstance().displayGuiScreen(null);
			}

			@Override
			public void playClick() {
				new ZensaiMenuHost(null).playClick();
			}

			@Override
			public boolean isMapKey(int rawKey) {
				return ZensaiKeys.worldMap != null && rawKey == ZensaiKeys.worldMap.getKey().getKeyCode();
			}
		};
		return new WorldMapScreen(new WorldMapUi(engine, host));
	}

	public static ZensaiUiScreen createWaypoints() {
		MapEngine engine = MapEngine.get();
		if (engine == null) return null;
		return new ZensaiUiScreen(new WaypointsUi(engine, new WaypointsUi.Host() {
			@Override public void closeScreen() { Minecraft.getInstance().displayGuiScreen(null); }
			@Override public void playClick() { new ZensaiMenuHost(null).playClick(); }
			@Override public boolean isOpenKey(int rawKey) {
				return ZensaiKeys.waypointList != null && rawKey == ZensaiKeys.waypointList.getKey().getKeyCode();
			}
		}));
	}

	@Override
	protected boolean vanillaBackground() {
		// Die Karte deckt alles ab.
		return false;
	}
}
