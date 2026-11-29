package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.core.module.Module;
import dev.theredstonee.zensaiclient.core.ui.menu.ModMenu;
import net.minecraft.client.gui.screens.Screen;

/**
 * Das Zensai-Menü (Rechte Umschalttaste). Der Inhalt – Kacheln, Suche, Kategorien, Einstellungen,
 * Profile – steht versionsunabhängig in {@link ModMenu}; hier hängt er nur an einem
 * Minecraft-Bildschirm.
 */
public final class ZensaiMenuScreen extends ZensaiUiScreen {
	private final ModMenu menu;

	public ZensaiMenuScreen(Screen parent) {
		this(new ModMenu(new ZensaiMenuHost(parent)));
	}

	private ZensaiMenuScreen(ModMenu menu) {
		super("Zensai Client", menu);
		this.menu = menu;
	}

	/** Öffnet das Menü direkt bei einem Modul (z. B. aus dem Autotest). */
	public ZensaiMenuScreen select(Module module) {
		menu.select(module);
		return this;
	}

	/** Öffnet das Menü direkt bei den HUD-Profilen. */
	public ZensaiMenuScreen showProfiles() {
		menu.showProfiles();
		return this;
	}
}
