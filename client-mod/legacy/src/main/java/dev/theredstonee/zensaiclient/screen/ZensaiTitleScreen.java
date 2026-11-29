package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.ui.title.TitleHost;
import dev.theredstonee.zensaiclient.core.ui.title.TitleUi;
import dev.theredstonee.zensaiclient.ui.Gfx;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraftforge.fml.client.GuiModList;

/**
 * Zensai-Startbildschirm (ersetzt den Vanilla-Titelbildschirm, abschaltbar im Modul "Startbildschirm").
 * Aussehen und Bedienung stehen versionsunabhängig in {@link TitleUi}; hier nur die Ziele der Knöpfe.
 * Diese Versionen zeichnen jedes Rechteck einzeln – daher die sparsame Hintergrund-Animation.
 */
public final class ZensaiTitleScreen extends ZensaiUiScreen {
	private final TitleUi title;

	public ZensaiTitleScreen() {
		this(new Host());
	}

	private ZensaiTitleScreen(Host host) {
		super("Zensai Client", new TitleUi(host));
		host.screen = this;
		this.title = (TitleUi) ui();
	}

	/** Die Oberfläche (Selbsttest: Auswahl, Messung). */
	public TitleUi titleUi() {
		return title;
	}

	@Override
	protected boolean customBackground() {
		return true;
	}

	@Override
	protected void drawBackground(Gfx g, float partialTick) {
		// Den Hintergrund zeichnet TitleUi (Redstone-Schaltung).
	}

	@Override
	public boolean shouldCloseOnEsc() {
		return false;
	}

	/** Ziele der Knöpfe. */
	private static final class Host implements TitleHost {
		private final String versionLine = "Minecraft " + Mc.version() + " · Forge · Zensai Client " + ZensaiClient.get().version();
		ZensaiTitleScreen screen;

		@Override
		public void singleplayer() {
			Mc.setScreen(Mc.worldSelectScreen(screen));
		}

		@Override
		public void multiplayer() {
			Mc.setScreen(new GuiMultiplayer(screen));
		}

		@Override
		public void options() {
			Mc.setScreen(new GuiOptions(screen, Mc.mc().gameSettings));
		}

		@Override
		public void trsMenu() {
			Mc.setScreen(new ZensaiMenuScreen(screen));
		}

		/** Einführung beim ersten Start (über dem Startbildschirm). */
		@Override
		public boolean openIntro() {
			new ZensaiMenuHost(screen).openIntro();
			return true;
		}

		@Override
		public boolean openAccounts() {
			if (!AccountsScreen.available()) return false;
			Mc.setScreen(AccountsScreen.create(screen));
			return true;
		}

		@Override
		public boolean openWardrobe() {
			if (!WardrobeScreen.available()) return false;
			Mc.setScreen(WardrobeScreen.create(screen));
			return true;
		}

		/** Forge bringt immer eine Mod-Liste mit. */
		@Override
		public boolean openFriends() {
			if (!MenuScreens.friendsAvailable()) return false;
			Mc.setScreen(MenuScreens.friends(screen));
			return true;
		}

		@Override
		public boolean openClips() {
			Mc.setScreen(MenuScreens.clips(screen));
			return true;
		}

		@Override
		public boolean hasMods() {
			return true;
		}

		@Override
		public void mods() {
			Mc.setScreen(new GuiModList(screen));
		}

		@Override
		public void quit() {
			Mc.mc().shutdown();
		}

		@Override
		public void classicTitle() {
			ZensaiClient.get().openVanillaTitle();
		}

		@Override
		public String versionLine() {
			return versionLine;
		}

		@Override
		public void playClick() {
			screen.clickSound();
		}

		/** Den Erzähler gibt es erst ab 1.12 – hier bleibt es still. */
		@Override
		public void narrate(String text) {
		}

		@Override
		public boolean animated() {
			return ZensaiClient.get().modules().titleAnimated.get();
		}

		@Override
		public boolean simpleAnimation() {
			return true;
		}

		/** Eigener Skin/Umhang für die Figur auf der Drehscheibe (kommt aus den Zensai-Online-Funktionen). */
		@Override
		public dev.theredstonee.zensaiclient.core.skin.PlayerLook look() {
			dev.theredstonee.zensaiclient.core.online.OnlineFeatures<Object> f = dev.theredstonee.zensaiclient.online.LegacyOnline.features();
			return f == null ? null : f.look();
		}

		@Override
		public String playerName() {
			return Mc.mc().getSession().getUsername();
		}
	}
}
