package dev.theredstonee.zensaiclient.dev;

import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.core.config.ZensaiConfig;
import dev.theredstonee.zensaiclient.core.hud.Crosshair;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.screen.CrosshairEditorScreen;
import dev.theredstonee.zensaiclient.screen.HudEditorScreen;
import dev.theredstonee.zensaiclient.screen.PackScreen;
import dev.theredstonee.zensaiclient.screen.ZensaiMenuScreen;
import dev.theredstonee.zensaiclient.screen.ZensaiTitleScreen;
import dev.theredstonee.zensaiclient.screen.WaypointListScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import java.util.function.Supplier;
//? if >=1.21.11 && <26.1 {
/*import net.minecraft.world.level.gamerules.GameRules;
*///?} elif <1.21.11
import net.minecraft.world.level.GameRules;

/**
 * Entwickler-Selbsttest, nur aktiv mit {@code -Dzensaiclient.autotest=true}
 * ({@code ./gradlew :<version>:runClient -PtrsAutotest}): Zensai-Startbildschirm und Menü, Testwelt laden,
 * Screenshots von HUD (inkl. Rüstung/Effekte/Koordinaten/…, eigenes Fadenkreuz), Zoom, Nacht ohne/mit
 * Fullbright, Treffer-Farbe, Freelook, Menü, Fadenkreuz-Editor, Resourcepacks, HUD-Editor, Wegpunkte
 * (Welt + Liste), Menü mit Text-Einstellungen, Chat (Zeitstempel/Zusammenfassen) und Auto-GG/Text-Hotkey,
 * dann beenden.
 * Screenshots landen in {@code run/neoforge-<minecraft>/screenshots/zensaiclient-neoforge-<minecraft>-*.png}.
 */
public final class AutoTest {
	/** Minecraft-Version für Dateinamen: Screenshots/Testwelten mehrerer Versionen kommen sich nicht in die Quere. */
	private static final String MC_VERSION = ZensaiClient.modVersion("minecraft");
	/** Eigene Testwelt je Version (kein Öffnen einer neueren Welt in einer älteren Version). */
	private static final String WORLD = "trs-autotest-" + MC_VERSION;

	private int step;
	private int wait;
	private int titlePhase;
	private int reopenCount;
	/** Ticks, die in der geladenen Welt schon ein Bildschirm offen ist (Schritt 3). */
	private int screenWait;
	/** Modul-Zustand vor dem Test – wird am Ende wiederhergestellt (die Config bleibt sauber). */
	private ZensaiConfig before;

	private final CapeTest capeTest = new CapeTest();
	private final EmoteTest emoteTest = new EmoteTest();
	private final EffectsTest effectsTest = new EffectsTest();
	private final PartnerServersTest partnerTest = new PartnerServersTest("zensaiclient-neoforge-" + MC_VERSION + "-");

	private AutoTest() {
	}

	public static void installIfRequested() {
		if (!Boolean.getBoolean("zensaiclient.autotest")) return;
		ZensaiClient.LOGGER.info("[Autotest] aktiv");
		AutoTest test = new AutoTest();
		ZensaiClient.onEndTick(test::tick);
	}

	private void tick(Minecraft mc) {
		// -PtrsAutotestOnly=partnerservers: Partner-Server in der Serverliste (mit scripts/mock-partner-api.mjs)
		if ("partnerservers".equals(System.getProperty("zensaiclient.autotest.only"))) {
			partnerTest.tick(mc);
			return;
		}
		// Verliert das Fenster den Fokus oder drückt jemand Esc, öffnet Vanilla das Pausenmenü –
		// für saubere Screenshots wieder schließen und hängende Tasten lösen.
		// Ohne Lizenz (Demo-Modus, z. B. Rauchtest über den Launcher) öffnet sich zusätzlich der Demo-Hinweis.
		if (step >= 3 && step < 24 && (Mc.screen() instanceof PauseScreen || isDemoIntro(Mc.screen()))) {
			Mc.setScreen(null);
			KeyMapping.releaseAll();
		}
		if (wait > 0) {
			wait--;
			return;
		}
		ZensaiModules modules = ZensaiClient.get().modules();
		switch (step) {
			case 0 -> {
				if (Mc.overlay() != null || Mc.screen() == null) return; // Ressourcen laden noch
				mc.options.pauseOnLostFocus = false;
				mc.options.onboardAccessibility = false;
				before = modules.registry.capture();
				modules.titleScreen.setEnabled(true);
				mc.getTutorial().setStep(TutorialSteps.NONE);
				seedServers(mc);
				ZensaiClient.LOGGER.info("[Autotest] Startbildschirm erreicht: {}", Mc.screen().getClass().getSimpleName());
				if (!(Mc.screen() instanceof ZensaiTitleScreen)) Mc.setScreen(new ZensaiTitleScreen());
				next(20);
			}
			case 1 -> {
				if (!ensureScreen(ZensaiTitleScreen.class, ZensaiTitleScreen::new)) return;
				if (titleStep(mc, (ZensaiTitleScreen) Mc.screen())) return;
				Mc.setScreen(new ZensaiMenuScreen(Mc.screen()));
				next(20);
			}
			case 2 -> {
				shot(mc, "zensaiclient-menu-title");
				Mc.setScreen(null);
				startWorld(mc);
				next(0);
			}
			case 3 -> {
				if (mc.level == null || mc.player == null) return;
				if (Mc.screen() != null) {
					// Ladebildschirm – oder ein unerwarteter Bildschirm (z. B. Hinweise im echten Launcher):
					// nach 10 s melden und schließen, statt ewig zu warten.
					if (++screenWait == 200) {
						ZensaiClient.LOGGER.warn("[Autotest] Bildschirm in der Welt: {} (pausiert: {}) – schließe ihn",
								Mc.screen().getClass().getName(), mc.isPaused());
						Mc.setScreen(null);
						KeyMapping.releaseAll();
						screenWait = 0;
					}
					return;
				}
				ZensaiClient.LOGGER.info("[Autotest] Welt geladen");
				KeyMapping.releaseAll();
				// Echte Rüstung/Effekte für die neuen HUD-Module
				command(mc, "item replace entity @p armor.head with iron_helmet");
				command(mc, "item replace entity @p armor.chest with diamond_chestplate");
				command(mc, "item replace entity @p armor.feet with golden_boots");
				command(mc, "item replace entity @p weapon.mainhand with diamond_sword");
				command(mc, "effect give @p speed 300 1 true");
				command(mc, "effect give @p night_vision 120 0 true");
				command(mc, "time set day");
				for (var m : new dev.theredstonee.zensaiclient.core.module.Module[]{modules.armor, modules.effects, modules.coords,
						modules.clock, modules.memory, modules.packs, modules.toggleSprint, modules.crosshair}) {
					m.setEnabled(true);
				}
				ZensaiClient.get().sprintToggle().set(true);
				modules.crosshairShape.set(Crosshair.Shape.CROSS_DOT);
				modules.crosshairColor.set(0xFFB84D);
				// Chat-Meldungen und Toasts der Befehle ausblenden lassen (Chat verblasst nach 10 s)
				// -PtrsAutotestOnly=effects: nur die Effekt-Anzeige
				if ("effects".equals(System.getProperty("zensaiclient.autotest.only"))) {
					step = 30;
					wait = 40;
					return;
				}
				next(230);
			}
			case 4 -> {
				shot(mc, "zensaiclient-hud");
				ZensaiClient.get().setForceZoom(true);
				next(30);
			}
			case 5 -> {
				shot(mc, "zensaiclient-zoom");
				ZensaiClient.get().setForceZoom(false);
				command(mc, "effect clear @p night_vision");
				command(mc, "time set midnight");
				modules.fullbright.setEnabled(false);
				next(40);
			}
			case 6 -> {
				shot(mc, "zensaiclient-night");
				modules.fullbright.setEnabled(true);
				next(20);
			}
			case 7 -> {
				shot(mc, "zensaiclient-fullbright");
				modules.fullbright.setEnabled(false);
				// Treffer-Farbe: Schwein vor den Spieler setzen (friedlich → keine Monster) und treffen
				modules.hitColor.setEnabled(true);
				command(mc, "time set day");
				command(mc, "execute at @p rotated ~ 0 run summon pig ^ ^ ^3 {NoAI:1b,Invulnerable:0b}");
				next(30);
			}
			case 8 -> {
				command(mc, "damage @e[type=pig,limit=1,sort=nearest] 1");
				next(2);
			}
			case 9 -> {
				shot(mc, "zensaiclient-hitcolor");
				ZensaiClient.get().pvp().forceFreelook(150F);
				next(20);
			}
			case 10 -> {
				shot(mc, "zensaiclient-freelook");
				ZensaiClient.get().pvp().forceFreelook(Float.NaN);
				Mc.setScreen(new ZensaiMenuScreen(null).select(modules.crosshair));
				next(20);
			}
			case 11 -> {
				if (!ensureScreen(ZensaiMenuScreen.class, () -> new ZensaiMenuScreen(null).select(modules.crosshair))) return;
				shot(mc, "zensaiclient-menu");
				Mc.setScreen(new CrosshairEditorScreen(null));
				next(20);
			}
			case 12 -> {
				if (!ensureScreen(CrosshairEditorScreen.class, () -> new CrosshairEditorScreen(null))) return;
				shot(mc, "zensaiclient-crosshair-editor");
				Mc.setScreen(new PackScreen(null));
				next(20);
			}
			case 13 -> {
				if (!ensureScreen(PackScreen.class, () -> new PackScreen(null))) return;
				shot(mc, "zensaiclient-packs");
				Mc.setScreen(new ZensaiMenuScreen(null).showProfiles());
				next(20);
			}
			case 14 -> {
				if (!ensureScreen(ZensaiMenuScreen.class, () -> new ZensaiMenuScreen(null).showProfiles())) return;
				shot(mc, "zensaiclient-profiles");
				Mc.setScreen(new HudEditorScreen(null).selectFirst());
				next(20);
			}
			case 15 -> {
				if (!ensureScreen(HudEditorScreen.class, () -> new HudEditorScreen(null).selectFirst())) return;
				shot(mc, "zensaiclient-hud-editor");
				Mc.setScreen(null);
				// Wegpunkte + Minimap + PvP-Anzeigen einschalten und einen Wegpunkt anlegen
				modules.waypoints.setEnabled(true);
				modules.minimap.setEnabled(true);
				modules.reach.setEnabled(true);
				modules.combo.setEnabled(true);
				modules.speed.setEnabled(true);
				ZensaiClient.get().waypoints().create("Basis", 0x3DDC84);
				// 20 Blöcke nach Norden und zurückschauen (yaw 0 = Süden) → Wegpunkt im Blick
				command(mc, "tp @p ~ ~ ~-20 0 0");
				next(40);
			}
			case 16 -> {
				shot(mc, "zensaiclient-waypoints");
				Mc.setScreen(new WaypointListScreen(null));
				next(20);
			}
			case 17 -> {
				if (!ensureScreen(WaypointListScreen.class, () -> new WaypointListScreen(null))) return;
				shot(mc, "zensaiclient-waypoint-liste");
				// Menü mit Text-Einstellungen (Auto-GG)
				Mc.setScreen(new ZensaiMenuScreen(null).select(modules.autoGg));
				next(20);
			}
			case 18 -> {
				if (!ensureScreen(ZensaiMenuScreen.class, () -> new ZensaiMenuScreen(null).select(modules.autoGg))) return;
				shot(mc, "zensaiclient-menu-text");
				Mc.setScreen(null);
				// Chat: Zeitstempel an, dreimal dieselbe Nachricht → wird zusammengefasst
				modules.chat.setEnabled(true);
				modules.chatTimestamps.set(true);
				modules.chatStack.set(true);
				chat(mc, "Zensai Client: Chat-Test");
				chat(mc, "Wiederholte Nachricht");
				chat(mc, "Wiederholte Nachricht");
				chat(mc, "Wiederholte Nachricht");
				next(10);
			}
			case 19 -> {
				shot(mc, "zensaiclient-chat");
				// Auto-GG und Text-Hotkey senden echten Chat (prüft den Sende-Weg je Version)
				modules.autoGg.setEnabled(true);
				modules.autoGgText.set("gg (Zensai-Autotest)");
				modules.autoGgDelay.set(0.5);
				modules.textHotkeys.setEnabled(true);
				modules.hotkeyTexts[0].set("Text-Hotkey 1 (Zensai-Autotest)");
				chat(mc, "Winner: Zensai Client");
				ZensaiClient.get().chat().onHotkey(0);
				next(30);
			}
			case 20 -> {
				shot(mc, "zensaiclient-autogg");
				modules.autoGg.setEnabled(false);
				modules.textHotkeys.setEnabled(false);
				copyChatLine(mc);
				next(5);
			}
			case 21 -> {
				// Zensai-Umhang, Umhang-Physik und Abzeichen (mit lokaler API-Attrappe, siehe -PtrsApi)
				CapeTest.Actions actions = new CapeTest.Actions() {
					@Override
					public void shot(String name) {
						AutoTest.shot(mc, name);
					}

					@Override
					public void command(String command) {
						AutoTest.command(mc, command);
					}
				};
				if (capeTest.step(mc, modules, actions)) return;
				// Emote-Rad und Emotes (gleiche Attrappe)
				if (emoteTest.step(mc, modules, actions)) return;
				next(5);
			}
			case 30 -> {
				// Effekt-Anzeige: Screenshots zensaiclient-<mc>-effects-*.png
				if (effectsTest.step(mc, modules, new CapeTest.Actions() {
					@Override
					public void shot(String name) {
						AutoTest.shot(mc, name);
					}

					@Override
					public void command(String command) {
						AutoTest.command(mc, command);
					}
				})) return;
				step = 22;
			}
			case 22 -> {
				ZensaiClient.LOGGER.info("[Autotest] Hook-Aufrufe: {}", HookStats.summary());
				ZensaiClient.LOGGER.info("[Autotest] fertig, verlasse Welt und beende das Spiel");
				ZensaiClient.get().sprintToggle().set(false);
				if (before != null) modules.registry.apply(before);
				ZensaiClient.get().saveConfig();
				disconnect(mc);
				next(20);
			}
			default -> {
				if (step == 23) mc.stop();
				step = 24;
			}
		}
	}

	/** Legt für den Test zwei Server in servers.dat an, falls die Liste leer ist (Schnellbeitritt-Leiste). */
	private static void seedServers(Minecraft mc) {
		ServerList list = new ServerList(mc);
		list.load();
		if (list.size() > 0) return;
		//? if >=1.20.2 {
		list.add(new ServerData("Zensai Testserver", "localhost:25565", ServerData.Type.OTHER), false);
		list.add(new ServerData("Hypixel", "mc.hypixel.net", ServerData.Type.OTHER), false);
		//?} else {
		/*list.add(new ServerData("Zensai Testserver", "localhost:25565", false), false);
		list.add(new ServerData("Hypixel", "mc.hypixel.net", false), false);
		*///?}
		list.save();
	}

	/**
	 * Prüft das Kopieren per Strg+Klick: klickt rechnerisch auf die unterste Chat-Zeile
	 * und schreibt das Ergebnis der Zwischenablage ins Log.
	 */
	private static void copyChatLine(Minecraft mc) {
		double scale = Mc.chatScale();
		int lineHeight = Mc.chatLineHeight();
		double mouseY = Mc.window().getGuiScaledHeight() - 40 - scale * lineHeight / 2.0;
		boolean copied = ZensaiClient.get().chat().onChatClick(20, mouseY, true);
		String clipboard = copied ? mc.keyboardHandler.getClipboard() : "(nicht kopiert)";
		ZensaiClient.LOGGER.info("[Autotest] Strg+Klick auf Chat-Zeile: {}", clipboard);
	}

	/** Schreibt eine Nachricht in den Chat (wie eine Servernachricht – geht durch die Zensai-Chat-Hooks). */
	private static void chat(Minecraft mc, String text) {
		dev.theredstonee.zensaiclient.compat.ChatLines.addMessage(Component.literal(text));
	}

	/** Führt einen Befehl als Server (Berechtigungsstufe 4) aus. */
	private static void command(Minecraft mc, String command) {
		MinecraftServer server = mc.getSingleplayerServer();
		if (server == null) return;
		server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}

	/**
	 * Tastatureingaben des Benutzers können das Spielfenster erreichen und einen Bildschirm schließen.
	 * Ist der erwartete Bildschirm nicht offen, wird er (höchstens 5-mal) neu geöffnet und kurz gewartet.
	 */
	private boolean ensureScreen(Class<? extends Screen> type, Supplier<Screen> factory) {
		if (type.isInstance(Mc.screen()) || reopenCount >= 5) return true;
		reopenCount++;
		ZensaiClient.LOGGER.warn("[Autotest] {} wurde geschlossen (Eingabe?) – öffne erneut", type.getSimpleName());
		KeyMapping.releaseAll();
		Mc.setScreen(factory.get());
		wait = 10;
		return false;
	}

	/** Demo-Hinweis (DemoIntroScreen; Paket wechselt ab 26.1) – über den Klassennamen erkannt. */
	private static boolean isDemoIntro(Screen screen) {
		return screen != null && screen.getClass().getSimpleName().equals("DemoIntroScreen");
	}

	/**
	 * Startbildschirm: Ruhe-Screenshot, eine Lampe per Tastatur-Auswahl an (wie Hover), dann die
	 * Kosten der Hintergrund-Animation messen (mit und ohne Schaltung). true = noch nicht fertig.
	 */
	private boolean titleStep(Minecraft mc, ZensaiTitleScreen screen) {
		dev.theredstonee.zensaiclient.core.ui.title.TitleUi title = screen.title();
		switch (titlePhase++) {
			case 0:
				shot(mc, "zensaiclient-title");
				title.focus(0);
				wait = 10;
				return true;
			case 1:
				shot(mc, "zensaiclient-title-hover");
				title.focus(-1);
				wait = 100;
				return true;
			case 2:
				ZensaiClient.LOGGER.info("[Autotest] Startbildschirm: Szene " + Math.round(title.sceneMicros()) + " µs, Bildschirm "
						+ Math.round(title.frameMicros()) + " µs (CPU), Bildzeit " + String.format(java.util.Locale.ROOT, "%.2f", title.frameMillis())
						+ " ms, " + mc.getFps() + " fps, sparsam=" + title.sparseScene());
				title.setSceneEnabled(false);
				wait = 100;
				return true;
			case 3:
				ZensaiClient.LOGGER.info("[Autotest] Startbildschirm ohne Schaltung: Bildschirm " + Math.round(title.frameMicros())
						+ " µs (CPU), Bildzeit " + String.format(java.util.Locale.ROOT, "%.2f", title.frameMillis()) + " ms, " + mc.getFps() + " fps");
				title.setSceneEnabled(true);
				return false;
			default:
				return false;
		}
	}

	private void next(int ticks) {
		step++;
		wait = ticks;
	}

	private static void startWorld(Minecraft mc) {
		if (mc.getLevelSource().levelExists(WORLD)) {
			ZensaiClient.LOGGER.info("[Autotest] öffne Testwelt '{}'", WORLD);
			//? if >=1.20.5 {
			mc.createWorldOpenFlows().openWorld(WORLD, () -> Mc.setScreen(new TitleScreen()));
			//?} elif >=1.20.3 {
			/*mc.createWorldOpenFlows().checkForBackupAndLoad(WORLD, () -> Mc.setScreen(new TitleScreen()));
			*///?} else
			/*mc.createWorldOpenFlows().loadLevel(new TitleScreen(), WORLD);*/
		} else {
			ZensaiClient.LOGGER.info("[Autotest] erstelle Testwelt '{}'", WORLD);
			//? if >=26.1 {
			/*LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE,
					new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
			*///?} elif >=1.21.2 {
			/*LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
					new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
			*///?} else {
			LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
					new GameRules(), WorldDataConfiguration.DEFAULT);
			//?}
			mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, WorldOptions.defaultWithRandomSeed(),
					//? if >=1.20.3 {
					WorldPresets::createNormalWorldDimensions, new TitleScreen());
					//?} else
					/*WorldPresets::createNormalWorldDimensions);*/
		}
	}

	private static void disconnect(Minecraft mc) {
		//? if >=1.21.6 {
		/*if (mc.level != null) mc.level.disconnect(Component.literal("Zensai-Autotest"));
		mc.disconnectWithSavingScreen();
		*///?} elif >=1.20.2 {
		if (mc.level != null) mc.level.disconnect();
		mc.disconnect();
		//?} else {
		/*if (mc.level != null) mc.level.disconnect();
		mc.clearLevel();
		*///?}
	}


	private static void shot(Minecraft mc, String name) {
		// run/neoforge-<minecraft>/screenshots/zensaiclient-neoforge-<minecraft>-<name>.png
		Screenshot.grab(mc.gameDirectory, name.replace("zensaiclient-", "zensaiclient-neoforge-" + MC_VERSION + "-") + ".png", Mc.mainRenderTarget(),
				//? if >=1.21.6
				//1,
				msg -> ZensaiClient.LOGGER.info("[Autotest] {}", msg.getString()));
	}
}
