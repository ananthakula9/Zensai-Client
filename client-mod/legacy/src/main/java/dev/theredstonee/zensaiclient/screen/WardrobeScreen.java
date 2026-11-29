package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.core.account.AccountManager;
import dev.theredstonee.zensaiclient.core.i18n.I18n;
import dev.theredstonee.zensaiclient.core.online.OnlineFeatures;
import dev.theredstonee.zensaiclient.core.ui.wardrobe.WardrobeHost;
import dev.theredstonee.zensaiclient.core.ui.wardrobe.WardrobeUi;
import net.minecraft.client.gui.GuiScreen;

import java.nio.file.Path;

/**
 * Garderobe (Skins, Outfits, Umhänge, Emotes, Skin-Editor) – die Oberfläche steht komplett in
 * {@code core.ui.wardrobe}; hier nur die Anbindung an diese Version.
 */
public final class WardrobeScreen {
	/** Zuletzt geöffnete Garderobe (für den Selbsttest). */
	public static WardrobeUi last;

	private WardrobeScreen() {
	}

	/** Gibt es die Garderobe (Konfig-Ordner bekannt)? */
	public static boolean available() {
		return I18n.configDir() != null;
	}

	/** Garderobe; {@code parent} = wohin „Schließen“ führt (null = zurück ins Spiel). */
	public static GuiScreen create(final GuiScreen parent) {
		final ZensaiMenuHost back = new ZensaiMenuHost(parent);
		WardrobeHost host = new WardrobeHost() {
			@Override
			public void playClick() {
				back.playClick();
			}

			@Override
			public void closeScreen() {
				back.closeScreen();
			}

			@Override
			public Path configDir() {
				return I18n.configDir();
			}

			@Override
			public String userAgent() {
				AccountManager m = AccountManager.get();
				return m == null ? "Zensai-Client" : m.userAgent();
			}

			@Override
			public OnlineFeatures<?> features() {
				return dev.theredstonee.zensaiclient.online.LegacyOnline.features();
			}
		};
		WardrobeUi ui = new WardrobeUi(host);
		last = ui;
		return new ZensaiUiScreen(I18n.tr("wardrobe.title"), ui);
	}
}
