package dev.theredstonee.zensaiclient.core.halloween;

import dev.theredstonee.zensaiclient.core.config.ConfigPart;
import dev.theredstonee.zensaiclient.core.config.ZensaiConfig;

/**
 * Lokaler Halloween-Zustand in {@code zensaiclient.json} (Teil {@code halloween}, wird nicht synchronisiert): ob „Flackern
 * &amp; Rauschen“ im Client selbst umgeschaltet wurde (sonst gilt der Launcher) und welche Hinweise schon kamen.
 */
public final class HalloweenLocal implements ConfigPart {
	/** null = nie selbst umgeschaltet. */
	private Boolean flicker;
	private boolean scareInfoShown;
	private boolean flickerHintShown;
	private int revision;

	/**
	 * „Flackern &amp; Rauschen“ (Filmkorn + Blitz): eigene Wahl im Client, sonst der Launcher, sonst an (Vertrag:
	 * Standard an).
	 */
	public boolean flicker() {
		Boolean own = flicker;
		if (own != null) return own;
		Boolean launcher = Halloween.launcherFlicker();
		return launcher == null || launcher;
	}

	/** Im Client umgeschaltet (gilt ab jetzt statt des Launchers). */
	public void setFlicker(boolean on) {
		flicker = on;
		revision++;
	}

	/** Hat der Spieler „Flackern &amp; Rauschen“ hier schon selbst gewählt? */
	public boolean flickerChosen() {
		return flicker != null;
	}

	public boolean scareInfoShown() {
		return scareInfoShown;
	}

	public void markScareInfoShown() {
		if (scareInfoShown) return;
		scareInfoShown = true;
		revision++;
	}

	public boolean flickerHintShown() {
		return flickerHintShown;
	}

	public void markFlickerHintShown() {
		if (flickerHintShown) return;
		flickerHintShown = true;
		revision++;
	}

	/** Steigt mit jeder Änderung (Speichern auslösen). */
	public int revision() {
		return revision;
	}

	@Override
	public void read(ZensaiConfig config) {
		ZensaiConfig.HalloweenData d = config.halloween;
		flicker = d == null ? null : d.flicker;
		scareInfoShown = d != null && Boolean.TRUE.equals(d.scareInfoShown);
		flickerHintShown = d != null && Boolean.TRUE.equals(d.flickerHintShown);
		revision++;
	}

	@Override
	public void write(ZensaiConfig config) {
		if (flicker == null && !scareInfoShown && !flickerHintShown) {
			config.halloween = null;
			return;
		}
		ZensaiConfig.HalloweenData d = new ZensaiConfig.HalloweenData();
		d.flicker = flicker;
		d.scareInfoShown = scareInfoShown ? Boolean.TRUE : null;
		d.flickerHintShown = flickerHintShown ? Boolean.TRUE : null;
		config.halloween = d;
	}
}
