package dev.theredstonee.zensaiclient.dev;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.core.clips.ClipStatus;
import dev.theredstonee.zensaiclient.core.clips.Clips;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import net.minecraft.client.Minecraft;

/**
 * Selbsttest Clips & Aufnahme (Teil des Autotests, allein mit {@code -PtrsAutotestOnly=clips}): drückt die
 * echten Tasten F9 (Clip) und F10 (Aufnahme an/aus) und macht Screenshots des HUD-Elements. Ohne Launcher
 * zeigt es den Hinweis, mit Launcher (oder Attrappe) Puffer, roten Punkt und "Clip gespeichert".
 */
public final class ClipsTest {
	private int phase;
	private int wait;

	private static void log(String what) {
		ClipStatus s = Clips.get().status();
		dev.theredstonee.zensaiclient.core.clips.ClipNotice n = Clips.get().currentNotice();
		ZensaiClient.LOGGER.info("[Autotest] Clips {}: verbunden={} verfügbar={} grund={} puffer={} aufnahme={} clip={}s meldung={}", what,
				s.connected, s.available, s.reason, s.buffer, s.recording, s.clipSeconds, n == null ? "-" : n.text());
	}

	/**
	 * Wie ein Tastendruck, aber ohne Fensterfokus (im echten Launcher-Start liegt das Spielfenster evtl.
	 * im Hintergrund): Minecraft zählt einen Klick für alle Belegungen dieser Taste – die Mod liest ihn wie immer
	 * über consumeClick.
	 */
	private static void press(String keyName) {
		net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey(keyName));
	}

	/** Ein Tick; true = noch nicht fertig. */
	public boolean step(Minecraft mc, ZensaiModules modules, CapeTest.Actions actions) {
		if (mc.player == null) return false;
		if (wait > 0) {
			wait--;
			return true;
		}
		switch (phase++) {
			case 0:
				modules.clips.setEnabled(true);
				modules.clips.resetLayout();
				log("Start");
				// Auf den Puffer warten (Launcher braucht einige Sekunden bis zum ersten Segment).
				wait = 20;
				return true;
			case 1:
				// Clips im Launcher aus, Launcher kann sie einschalten: F9 zeigt das Angebot, ein zweites F9 schaltet ein.
				if (Clips.get().status().offersEnable() && offerStep < 2) {
					if (offerStep == 0) {
						log("aus – F9 (Angebot)");
						press("key.keyboard.f9");
					} else {
						actions.shot("zensaiclient-clips-offer");
						log("F9 noch einmal (einschalten)");
						press("key.keyboard.f9");
					}
					offerStep++;
					phase--;
					wait = 20;
					return true;
				}
				if (offerStep == 2 && !shotEnabling) {
					shotEnabling = true;
					actions.shot("zensaiclient-clips-enabling");
				}
				if (!Clips.get().status().buffer && waited++ < 60) {
					phase--;
					wait = 20;
					return true;
				}
				log("vor F9");
				actions.shot("zensaiclient-clips-buffer");
				press("key.keyboard.f9");
				// Der Launcher speichert nach dem Ende des laufenden Segments (bis ~3 s).
				wait = 50;
				return true;
			case 2:
				log("nach F9");
				actions.shot("zensaiclient-clips-saved");
				press("key.keyboard.f10");
				wait = 100;
				return true;
			case 3:
				log("Aufnahme");
				actions.shot("zensaiclient-clips-recording");
				press("key.keyboard.f10");
				wait = 50;
				return true;
			case 4:
				log("nach Stopp");
				actions.shot("zensaiclient-clips-recording-saved");
				return false;
			default:
				return false;
		}
	}

	private int waited;
	/** 0 = noch nicht gedrückt, 1 = Angebot gezeigt, 2 = Einschalten angefragt. */
	private int offerStep;
	private boolean shotEnabling;
}
