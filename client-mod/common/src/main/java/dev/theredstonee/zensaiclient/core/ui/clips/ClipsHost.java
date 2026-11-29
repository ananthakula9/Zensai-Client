package dev.theredstonee.zensaiclient.core.ui.clips;

import java.nio.file.Path;

/** Was der Bildschirm „Clips &amp; Bilder“ ({@link ClipsUi}) von Minecraft braucht. */
public interface ClipsHost {
	void playClick();

	/** Zurück zum vorherigen Bildschirm. */
	void closeScreen();

	/** Spielordner der Instanz ({@code screenshots/} liegt darin). */
	Path gameDir();

	/** Konfigurationsordner ({@code zensaiclient/clips.json}). */
	Path configDir();

	/** Text in die Zwischenablage (Link eines geteilten Bildes); false = geht hier nicht. */
	default boolean copy(String text) {
		return false;
	}
}
