package dev.theredstonee.zensaiclient.ui;

import dev.theredstonee.zensaiclient.core.i18n.I18n;

import net.minecraft.client.gui.FontRenderer;

/** Markenfarben (ARGB) und kleine Zeichenhilfen im Zensai-Stil. */
public final class Brand {
	/** Mittelnacht-Violett – Hintergrund. */
	public static final int BG = 0xFF0B0610;
	/** Mittelnacht-Violett – Flächen/Karten. */
	public static final int SURFACE = 0xFF140C1C;
	public static final int SURFACE_HOVER = 0xFF1A1024;
	public static final int BORDER = 0xFF2F1F42;
	/** Zensai-Violett – Akzent. */
	public static final int RED = 0xFF8A2BE2;
	public static final int RED_HOVER = 0xFF9D4EDD;
	/** Lavendel – "aktiv/an". */
	public static final int AMBER = 0xFFC77DFF;
	public static final int OFF = 0xFF2A1C3A;
	public static final int TEXT = 0xFFF5F0FB;
	public static final int TEXT_DIM = 0xFF9B8AB5;
	/** Halbtransparenter HUD-Hintergrund. */
	public static final int HUD_BG = 0x900B0610;
	public static final int HUD_BG_PRESSED = 0xE08A2BE2;
	public static final int SCRIM = 0xB0050308;

	private Brand() {
	}

	/** Rahmen mit 1 px Stärke. */
	public static void outline(Gfx g, int x, int y, int w, int h, int color) {
		g.outline(x, y, w, h, color);
	}

	/** An/Aus-Pille; liefert die Breite. */
	public static int pill(Gfx g, FontRenderer font, int x, int y, boolean on, boolean hover) {
		String label = on ? I18n.tr("common.on") : I18n.tr("common.off");
		int w = 26;
		int h = 11;
		int bg = on ? AMBER : (hover ? 0xFF4A4A5A : OFF);
		g.fill(x, y, x + w, y + h, bg);
		// Kleiner "Schalter"-Knopf
		int knobX = on ? x + w - 4 : x + 1;
		g.fill(knobX, y + 1, knobX + 3, y + h - 1, on ? 0xFFE4CCFF : 0xFF6A6A7A);
		int tx = on ? x + 3 : x + 6;
		g.text(font, label, tx, y + 2, on ? BG : TEXT, false);
		return w;
	}

	/** Umrandeter Text-Button. */
	public static void button(Gfx g, FontRenderer font, int x, int y, int w, int h, String label, boolean primary, boolean hover) {
		if (primary) {
			g.fill(x, y, x + w, y + h, hover ? RED_HOVER : RED);
		} else {
			g.fill(x, y, x + w, y + h, hover ? SURFACE_HOVER : SURFACE);
			outline(g, x, y, w, h, hover ? TEXT_DIM : BORDER);
		}
		g.centered(font, label, x + w / 2, y + (h - 8) / 2, primary ? 0xFFFFFFFF : TEXT);
	}
}
