package dev.theredstonee.zensaiclient.hud;

import dev.theredstonee.zensaiclient.core.i18n.I18n;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.core.module.HudModule;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.core.pvp.ComboTracker;
import dev.theredstonee.zensaiclient.core.pvp.ReachTracker;
import dev.theredstonee.zensaiclient.core.pvp.SpeedTracker;

/** HUD-Anzeigen fürs PvP: Reichweite des letzten Treffers, Combo und Geschwindigkeit. */
public final class PvpHuds {
	private PvpHuds() {
	}

	/** Entfernung des letzten Treffers. */
	public static final class Reach extends LinesHudElement {
		private final ZensaiModules modules;

		public Reach(HudModule module, ZensaiModules modules) {
			super(module);
			this.modules = modules;
		}

		@Override
		protected void build(boolean preview) {
			ReachTracker reach = ZensaiClient.get().pvp().reach();
			int decimals = modules.reachDecimals.getInt();
			long hold = (long) (modules.reachHold.get() * 1000);
			if (preview && !reach.valid(System.currentTimeMillis(), hold)) {
				line("3.04 m");
				return;
			}
			if (reach.valid(System.currentTimeMillis(), hold)) {
				line(ReachTracker.format(reach.distance(), decimals));
			}
		}
	}

	/** Treffer in Folge. */
	public static final class Combo extends LinesHudElement {
		private final ZensaiModules modules;

		public Combo(HudModule module, ZensaiModules modules) {
			super(module);
			this.modules = modules;
		}

		@Override
		protected void build(boolean preview) {
			ComboTracker combo = ZensaiClient.get().pvp().combo();
			int count = combo.combo();
			if (preview && count == 0) count = 3;
			if (count <= 0) return;
			String text = I18n.tr("hud.combo", count);
			if (modules.comboBest.get() && combo.best() > 0) text += "  " + I18n.tr("hud.comboBest", combo.best());
			line(text);
		}
	}

	/** Geschwindigkeit in Blöcken pro Sekunde. */
	public static final class Speed extends LinesHudElement {
		public Speed(HudModule module) {
			super(module);
		}

		@Override
		protected void build(boolean preview) {
			double bps = ZensaiClient.get().pvp().speed().blocksPerSecond();
			line(SpeedTracker.format(preview && bps == 0 ? 4.32 : bps));
		}
	}
}
