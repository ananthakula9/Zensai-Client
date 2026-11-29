package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.core.account.AccountManager;
import dev.theredstonee.zensaiclient.core.i18n.I18n;
import dev.theredstonee.zensaiclient.core.ui.account.AccountsHost;
import dev.theredstonee.zensaiclient.core.ui.account.AccountsUi;
import net.minecraft.client.gui.GuiScreen;

/**
 * Der Kontobildschirm (Kontowechsel ohne Neustart). Inhalt und Bedienung stehen versionsunabhängig in
 * {@link AccountsUi}; hier hängt er nur an einem Minecraft-Bildschirm.
 */
public final class AccountsScreen {
	private AccountsScreen() {
	}

	/** Gibt es die Kontoverwaltung (beim Start angelegt)? */
	public static boolean available() {
		return AccountManager.get() != null;
	}

	/** Kontobildschirm; {@code parent} = wohin „Schließen“ führt. */
	public static GuiScreen create(final GuiScreen parent) {
		final AccountManager manager = AccountManager.get();
		final ZensaiMenuHost back = new ZensaiMenuHost(parent);
		AccountsHost host = new AccountsHost() {
			@Override
			public void playClick() {
				back.playClick();
			}

			@Override
			public void closeScreen() {
				back.closeScreen();
			}

			@Override
			public String userAgent() {
				return manager == null ? "Zensai-Client" : manager.userAgent();
			}
		};
		AccountsUi ui = new AccountsUi(host, manager);
		return new ZensaiUiScreen(I18n.tr("accounts.title"), ui);
	}
}
