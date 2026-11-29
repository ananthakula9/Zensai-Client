package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.core.module.Module;
import dev.theredstonee.zensaiclient.core.ui.menu.ModMenu;
import net.minecraft.client.gui.GuiScreen;

/**
 * Das Zensai-Menü (Rechte Umschalttaste) unter 1.13.2. Der Inhalt – Kacheln, Suche, Kategorien,
 * Einstellungen, Profile – steht versionsunabhängig in {@link ModMenu}.
 */
public final class ZensaiMenuScreen extends ZensaiUiScreen {
	private final ModMenu menu;

	public ZensaiMenuScreen(GuiScreen parent) {
		this(new ModMenu(new ZensaiMenuHost(parent)));
	}

	private ZensaiMenuScreen(ModMenu menu) {
		super(menu);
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
