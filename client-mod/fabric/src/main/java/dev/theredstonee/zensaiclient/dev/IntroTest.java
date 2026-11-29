package dev.theredstonee.zensaiclient.dev;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.config.ZensaiConfig;
import dev.theredstonee.zensaiclient.core.intro.IntroGate;
import dev.theredstonee.zensaiclient.core.intro.IntroUi;
import dev.theredstonee.zensaiclient.core.intro.KeyBind;
import dev.theredstonee.zensaiclient.core.module.ModulePacks;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.core.ui.menu.ModMenu;
import dev.theredstonee.zensaiclient.screen.ZensaiMenuScreen;
import dev.theredstonee.zensaiclient.screen.ZensaiTitleScreen;
import dev.theredstonee.zensaiclient.screen.ZensaiUiScreen;
import net.minecraft.client.Minecraft;

/**
 * Selbsttest Einführung ({@code -PtrsAutotestOnly=intro}): setzt die Einführung zurück, öffnet den Startbildschirm
 * (die Einführung muss von selbst erscheinen), Screenshot je Schritt, wählt das Paket „PvP“, schließt ab; danach das
 * Zensai-Menü mit „NEU“-Markierungen (Stand künstlich auf 0.3.0 gesetzt), eine Einstellungsseite mit neuer Zeile und die
 * Seite „Modul-Pakete“. Stellt am Ende die Config wieder her und beendet das Spiel.
 */
public final class IntroTest {
	private int phase;
	private int wait;
	private int waited;
	private ZensaiConfig before;

	public static void install() {
		IntroTest test = new IntroTest();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(test::tick);
	}

	private static IntroUi intro() {
		if (Mc.screen() instanceof ZensaiUiScreen && ((ZensaiUiScreen) Mc.screen()).ui() instanceof IntroUi) {
			return (IntroUi) ((ZensaiUiScreen) Mc.screen()).ui();
		}
		return null;
	}

	private void tick(Minecraft mc) {
		if (wait > 0) {
			wait--;
			return;
		}
		ZensaiModules modules = ZensaiClient.get().modules();
		switch (phase) {
			case 0:
				if (Mc.overlay() != null || Mc.screen() == null) return;
				mc.options.pauseOnLostFocus = false;
				before = modules.registry.capture();
				modules.titleScreen.setEnabled(true);
				modules.clientState.resetIntro();
				modules.clientState.news().set("0.3.0", null);
				IntroGate.reset();
				Mc.setScreen(new ZensaiTitleScreen());
				phase++;
				wait = 5;
				return;
			case 1: {
				// Die Einführung erscheint von selbst (höchstens ~5 s Warten auf den ersten Sync).
				IntroUi ui = intro();
				if (ui == null) {
					if (waited++ < 200) return;
					ZensaiClient.LOGGER.error("[Autotest] Einführung: erschien NICHT von selbst");
					phase = 20;
					return;
				}
				ZensaiClient.LOGGER.info("[Autotest] Einführung: erschien nach {} Ticks, Zensai-Tasten={}", waited, ui.trsKeys().size());
				java.util.List<KeyBind> all = new dev.theredstonee.zensaiclient.screen.ZensaiMenuHost(null).keyBindings();
				for (KeyBind b : ui.trsKeys()) {
					StringBuilder with = new StringBuilder();
					for (KeyBind o : b.conflicts(all)) with.append(o.id).append(' ');
					ZensaiClient.LOGGER.info("[Autotest] Einführung: Taste {} = {} (Konflikte: {})", b.id, b.key(), with.toString().trim());
				}
				phase++;
				wait = 20;
				return;
			}
			case 2:
				AutoTest.shot(mc, "zensaiclient-intro-1-look");
				intro().goTo(1);
				phase++;
				wait = 15;
				return;
			case 3:
				AutoTest.shot(mc, "zensaiclient-intro-2-perf");
				intro().goTo(2);
				phase++;
				wait = 15;
				return;
			case 4:
				AutoTest.shot(mc, "zensaiclient-intro-3-keys");
				intro().goTo(3);
				intro().packs().select(ModulePacks.PVP);
				phase++;
				wait = 15;
				return;
			case 5:
				AutoTest.shot(mc, "zensaiclient-intro-4-packs");
				intro().finish();
				phase++;
				wait = 30;
				return;
			case 6:
				AutoTest.shot(mc, "zensaiclient-intro-done");
				ZensaiClient.LOGGER.info("[Autotest] Einführung: erledigt={} wie={} paket={} reach={} keystrokes={} minimap={}",
						modules.clientState.introDone(), modules.clientState.introHow(), modules.clientState.introPack(),
						modules.reach.isEnabled(), modules.keystrokes.isEnabled(), modules.minimap.isEnabled());
				ZensaiMenuScreen grid = new ZensaiMenuScreen(new ZensaiTitleScreen());
				((ModMenu) grid.ui()).showCategory(dev.theredstonee.zensaiclient.core.module.Category.REDSTONE);
				Mc.setScreen(grid);
				phase++;
				wait = 20;
				return;
			case 7:
				AutoTest.shot(mc, "zensaiclient-menu-new");
				ZensaiMenuScreen page = new ZensaiMenuScreen(new ZensaiTitleScreen());
				((ModMenu) page.ui()).select(modules.trsOnline).scrollSettings(400);
				Mc.setScreen(page);
				phase++;
				wait = 20;
				return;
			case 8:
				AutoTest.shot(mc, "zensaiclient-menu-new-settings");
				ZensaiClient.LOGGER.info("[Autotest] NEU: trsOnline noch neu={} (Kachel), sync-Zeile gesehen={}",
						modules.clientState.news().hasNew(modules.trsOnline), modules.clientState.news().seen().contains("trsOnline.sync"));
				ZensaiMenuScreen menu = new ZensaiMenuScreen(new ZensaiTitleScreen());
				((ModMenu) menu.ui()).showPacks().packsPage().select(ModulePacks.REDSTONE);
				Mc.setScreen(menu);
				phase++;
				wait = 20;
				return;
			case 9:
				AutoTest.shot(mc, "zensaiclient-menu-packs");
				phase = 20;
				return;
			case 20:
				ZensaiClient.LOGGER.info("[Autotest] Einführung fertig");
				if (before != null) {
					modules.registry.apply(before);
					ZensaiClient.get().saveConfig();
				}
				phase++;
				wait = 20;
				return;
			case 21:
				phase++;
				mc.stop();
				return;
			default:
		}
	}
}
