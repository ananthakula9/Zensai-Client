package dev.theredstonee.zensaiclient;

import dev.theredstonee.zensaiclient.core.i18n.I18n;

import dev.theredstonee.zensaiclient.compat.Keys;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.config.ConfigStore;
import dev.theredstonee.zensaiclient.core.input.ClickCounter;
import dev.theredstonee.zensaiclient.core.input.ToggleState;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.core.ui.Theme;
import dev.theredstonee.zensaiclient.core.zoom.ZoomState;
import dev.theredstonee.zensaiclient.dev.AutoTest;
import dev.theredstonee.zensaiclient.feature.PvpFeatures;
import dev.theredstonee.zensaiclient.hud.HudManager;
import dev.theredstonee.zensaiclient.screen.ZensaiMenuScreen;
import dev.theredstonee.zensaiclient.screen.ZensaiTitleScreen;
import dev.theredstonee.zensaiclient.screen.WaypointListScreen;
import dev.theredstonee.zensaiclient.ui.Gfx;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
// Logging: SLF4J ab 1.17, davor nur Log4j (gleiche {}-Platzhalter).
//? if >=1.17 {
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
//?} else {
/*import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
*///?}

import java.io.IOException;
//? if >=1.21.6 {
/*import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
*///?} elif >=1.15
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//? if >=1.21.11 {
/*import net.minecraft.resources.Identifier;
*///?} elif >=1.21.6 {
/*import net.minecraft.resources.ResourceLocation;
*///?}

/** Einstiegspunkt des Zensai Clients (nur Client). */
public final class ZensaiClient implements ClientModInitializer {
	public static final String MOD_ID = "zensaiclient";
	//? if >=1.17 {
	public static final Logger LOGGER = LoggerFactory.getLogger("Zensai Client");
	//?} else
	//public static final Logger LOGGER = LogManager.getLogger("Zensai Client");

	private static ZensaiClient instance;

	private final ZensaiModules modules = new ZensaiModules();
	private final ClickCounter leftClicks = new ClickCounter();
	private final ClickCounter rightClicks = new ClickCounter();
	private final ZoomState zoom = new ZoomState();
	/** Filmische Kamera nur während des Zooms (stellt den Wert des Spielers danach wieder her). */
	private final dev.theredstonee.zensaiclient.core.util.FlagOverride zoomCinematic =
			new dev.theredstonee.zensaiclient.core.util.FlagOverride();
	private ConfigStore config;
	private HudManager hud;
	private final PvpFeatures pvp = new PvpFeatures(modules);
	private final dev.theredstonee.zensaiclient.feature.ChatFeatures chat =
			new dev.theredstonee.zensaiclient.feature.ChatFeatures(modules);
	/** Redstone-Werkzeuge: Signalstärke, Takt-Messer, Signal-Overlay (Logik in core.redstone). */
	private final dev.theredstonee.zensaiclient.core.redstone.RedstoneTools redstone =
			new dev.theredstonee.zensaiclient.core.redstone.RedstoneTools(modules);
	private long redstoneErrorLogged;
	private dev.theredstonee.zensaiclient.feature.Waypoints waypoints;
	/** Tastendruck-Erkennung für die Modul-Tasten (Wegpunkte, Text-Hotkeys). */
	private final dev.theredstonee.zensaiclient.core.input.KeyPresses moduleKeys =
			new dev.theredstonee.zensaiclient.core.input.KeyPresses(dev.theredstonee.zensaiclient.compat.Keys::isDown);
	/** Zuletzt benutztes Welt-Sichtfeld (für die Wegpunkt-Projektion), aus dem FOV-Mixin. */
	private double worldFov = 70;
	/** Einmalig den Vanilla-Titelbildschirm zulassen ("Klassisch" auf dem Zensai-Startbildschirm). */
	private boolean vanillaTitleOnce;
	/** Nur für den Autotest: Zoom ohne Tastendruck erzwingen. */
	private boolean forceZoom;

	public static ZensaiClient get() {
		return instance;
	}

	@Override
	public void onInitializeClient() {
		instance = this;
		// Benchmark „Vanilla“ (-PtrsBenchVanilla): Zensai Client bleibt ganz aus, nur der Messablauf läuft.
		if (Boolean.getBoolean("zensaiclient.bench.vanilla")) {
			LOGGER.info("Zensai Client aus (Benchmark Vanilla)");
			AutoTest.installIfRequested();
			return;
		}
		// Farben des Launchers (config/zensaiclient/launcher-theme.json) – fehlt sie, gilt das Standard-Thema.
		Theme.loadFrom(FabricLoader.getInstance().getConfigDir());
		dev.theredstonee.zensaiclient.core.i18n.I18n.init(FabricLoader.getInstance().getConfigDir());
		dev.theredstonee.zensaiclient.core.clips.Clips.init(FabricLoader.getInstance().getConfigDir());
		// Grafik-Modus „Schön“/„Max FPS“ (config/zensaiclient/fps-mode.json).
		dev.theredstonee.zensaiclient.core.perf.FpsConfigMode.init(FabricLoader.getInstance().getConfigDir());
		config = new ConfigStore(FabricLoader.getInstance().getConfigDir().resolve("zensaiclient.json"));
		ConfigStore.Status status = config.load(modules.registry);
		if (status == ConfigStore.Status.RECOVERED) {
			LOGGER.warn("Config war beschädigt – Standardwerte geladen, Sicherung: {}", config.brokenFile());
		}

		// Menü-Stil für Vanilla-Menüs (Pause, Serverliste, Laden, Optionen, Welten).
		dev.theredstonee.zensaiclient.core.menus.MenuStyle.install(modules);
		ZensaiKeys.register();
		// Sozial-Benachrichtigungen (Toasts): Ton, Vollbild, Schnelltaste.
		dev.theredstonee.zensaiclient.social.SocialHooks.install(modules);
		// MiyakoMC (persönlich, nur seine UUID): Intro-Video beim ersten Start (nur moderner Fabric-Pfad).
		dev.theredstonee.zensaiclient.core.halloween.Miyako.get().dir(
				FabricLoader.getInstance().getConfigDir().resolve("zensaiclient").resolve("miyako"));
		dev.theredstonee.zensaiclient.halloween.MiyakoHooks.install();
		// Zoom-/Freelook-Taste sind Vanilla-Belegungen – im Zensai-Menü ändern sie dieselbe Belegung.
		modules.zoomKey.link(ZensaiKeys.link(ZensaiKeys.zoom));
		modules.freelookKey.link(ZensaiKeys.link(ZensaiKeys.freelook));
		modules.worldMapKey.link(ZensaiKeys.link(ZensaiKeys.worldMap));
		modules.notes.openKey.link(ZensaiKeys.link(ZensaiKeys.notes));
		modules.cinematic.addKey.link(ZensaiKeys.link(ZensaiKeys.cinematicAdd));
		modules.cinematic.playKey.link(ZensaiKeys.link(ZensaiKeys.cinematicPlay));
		modules.cinematic.removeKey.link(ZensaiKeys.link(ZensaiKeys.cinematicRemove));
		modules.cinematic.clearKey.link(ZensaiKeys.link(ZensaiKeys.cinematicClear));
		modules.cinematic.freecamKey.link(ZensaiKeys.link(ZensaiKeys.cinematicFreecam));
		// Karten (Minimap + Weltkarte): Kartenspeicher unter config/zensaiclient/maps.
		// Komfort-/PvP-Paket (Erwähnungen, Filter, Auto-Reconnect, Warnungen, Zähler, Streamer-Modus …).
		dev.theredstonee.zensaiclient.qol.QolHooks.init(modules);
		// Komfort-Paket 2: Tooltips, Server-Profile, Panorama.
		dev.theredstonee.zensaiclient.comfort.ComfortHooks.init(modules);
		// Screenshot-Werkzeuge: Vorschau nach F2, Chat-Aktionen, Bild-Editor, Essential-Vorschau ersetzen.
		dev.theredstonee.zensaiclient.screenshot.ScreenshotHooks.install(modules);
		dev.theredstonee.zensaiclient.core.map.MapEngine.init(modules, FabricLoader.getInstance().getConfigDir());
		// Notizen je Welt (config/zensaiclient/notes): Seite im Zensai-Menü, Taste, angeheftete Notiz im HUD.
		dev.theredstonee.zensaiclient.core.notes.Notes.init(modules, FabricLoader.getInstance().getConfigDir(), message -> LOGGER.info(message));
		// Kamera-Fahrten (config/zensaiclient-cinematic.json, Tasten in den Steuerungen).
		dev.theredstonee.zensaiclient.cinematic.CinematicHooks.init(modules, FabricLoader.getInstance().getConfigDir());
		waypoints = new dev.theredstonee.zensaiclient.feature.Waypoints(modules,
				FabricLoader.getInstance().getConfigDir().resolve("zensaiclient-waypoints.json"));
		dev.theredstonee.zensaiclient.feature.AutoRefillHooks.init(modules);
		hud = new HudManager(modules);
		// Kosten-Messung (-Dzensaiclient.bench.noHud): HUD gar nicht erst einhängen.
		if (!Boolean.getBoolean("zensaiclient.bench.noHud")) registerHud();
		ClientTickEvents.END_CLIENT_TICK.register(mc -> trsTick(this::onTick, mc));
		// Vor der Spieler-Bewegung: Toggle-Tasten, Freelook, Treffer-Farbe, PvP-Zähler.
		ClientTickEvents.START_CLIENT_TICK.register(mc -> trsTick(pvp::tick, mc));
		// Kamera-Fahrten: Tasten, Ende der Fahrt, Vorschau – und während der Fahrt alle Eingaben loslassen.
		ClientTickEvents.START_CLIENT_TICK.register(mc -> trsTick(dev.theredstonee.zensaiclient.cinematic.CinematicHooks::tick, mc));
		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			saveConfig();
			waypoints.save();
			if (dev.theredstonee.zensaiclient.core.notes.Notes.get() != null) dev.theredstonee.zensaiclient.core.notes.Notes.get().save();
			if (dev.theredstonee.zensaiclient.core.map.MapEngine.get() != null) dev.theredstonee.zensaiclient.core.map.MapEngine.get().shutdown();
		});
		String version = FabricLoader.getInstance().getModContainer(MOD_ID)
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
		String minecraft = FabricLoader.getInstance().getModContainer("minecraft")
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
		// Zensai API (Abzeichen, Zensai-Umhänge, Presence) + Umhang-Physik; nichts davon blockiert den Start.
		dev.theredstonee.zensaiclient.online.OnlineHooks.init(FabricLoader.getInstance().getConfigDir(), modules, version,
				minecraft, "fabric", message -> LOGGER.info(message));
		// Konten: Wechsel ohne Neustart (mit Zensai Launcher dessen Konten, sonst eigene Anmeldung je Instanz).
		dev.theredstonee.zensaiclient.core.account.AccountManager.init(new dev.theredstonee.zensaiclient.online.SessionSwap(
				FabricLoader.getInstance().getConfigDir(), "Zensai-Client/" + version + " (Minecraft " + minecraft + "; fabric)", message -> LOGGER.info(message)));
		// Bug melden (Zensai-Menü): Mod-Liste, Log und Screenshots aus dem Spielordner, Senden über die Zensai API.
		dev.theredstonee.zensaiclient.core.bugreport.BugReports.init(FabricLoader.getInstance().getConfigDir(), version, minecraft, "fabric");
		// Leistung (Dynamische FPS, Culling, Partikel, Welt-Details, FPS-Boost); Leistungs-Mods übernehmen ihre Teile.
		dev.theredstonee.zensaiclient.perf.PerfHooks.init(modules, id -> FabricLoader.getInstance().isModLoaded(id),
				dev.theredstonee.zensaiclient.core.perf.PerfCompat.FABRIC, minecraft, message -> LOGGER.info(message), true);
		// Optionale Erweiterungen (core.ext; im Open-Source-Build keine): starten, sonst Seiten „nicht verfügbar“.
		dev.theredstonee.zensaiclient.core.ext.ZensaiExtensions.clientInit(new dev.theredstonee.zensaiclient.core.ext.ExtContext.Client(modules,
				FabricLoader.getInstance().getConfigDir().toFile(), id -> FabricLoader.getInstance().isModLoaded(id), minecraft, "fabric",
				message -> LOGGER.info(message), true));
		// Netzwerk-Optimierung + Ping-Messung (Handler an der Client-Verbindung, siehe core.net).
		dev.theredstonee.zensaiclient.net.NetHooks.init(modules, message -> LOGGER.info(message));
		// Zensai Server Rules: Server sperrt/erzwingt Module (Kanäle zensaiclient:rules/hello, Logik in core.serverrules).
		dev.theredstonee.zensaiclient.net.ServerRulesNet.init(modules, version, minecraft, message -> LOGGER.info(message));
		// Eingebaute Optimierungen (Jar-in-Jar): welche Fassung lädt Fabric gerade?
		dev.theredstonee.zensaiclient.core.perf.BundledMods.setLoaded(id -> FabricLoader.getInstance().getModContainer(id)
				.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse(null));
		AutoTest.installIfRequested();

		LOGGER.info("Zensai Client {} initialisiert – {} Module, Config {} ({})",
				version, modules.registry.all().size(), status, config.file());
	}

	/**
	 * HUD einhängen: Fabric-HUD-Ebenen ab 1.21.6 (dort ersetzt Zensai auch die Fadenkreuz-Ebene),
	 * davor der klassische HUD-Callback (Vanilla-Fadenkreuz blendet dann CrosshairMixin aus).
	 *
	 * <p>Nicht {@code addLast}: Fabric hängt solche Ebenen an die Untertitel, und die zeichnet Minecraft ab 1.21.9
	 * verzögert – mit offenem Inventar/Truhe/Ofen erst nach dem abgedunkelten Menü-Hintergrund. Das ganze Zensai-HUD
	 * (Hunger-Anzeige, Anzeigen) lag dann hell über dem Hintergrund statt wie die Vanilla-Leisten darunter. Direkt
	 * nach der Spielerliste bleibt es über allen Vanilla-Anzeigen, aber im normalen HUD-Durchgang.
	 */
	private void registerHud() {
		//? if >=1.21.6 {
		/*HudElementRegistry.attachElementAfter(VanillaHudElements.PLAYER_LIST, id("hud"), (g, delta) -> hud.render(Gfx.of(g)));
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> (g, delta) -> {
			if (hud.crosshair().replacesVanilla()) hud.crosshair().drawInGame(Gfx.of(g));
			//? if >=26.1 {
			else vanilla.extractRenderState(g, delta);
			//?} else
			else vanilla.render(g, delta);
		});
		*///?} elif >=1.16 {
		HudRenderCallback.EVENT.register((g, delta) -> hud.render(Gfx.of(g)));
		//?} elif >=1.15 {
		/*HudRenderCallback.EVENT.register(delta -> hud.render(Gfx.of()));
		*///?}
		// 1.14 hat keinen HUD-Callback: dort ruft HudMixin (Gui#render) renderHud() auf.
	}

	/** HUD zeichnen – aus dem HUD-Callback bzw. in 1.14 aus HudMixin. */
	public void renderHud(Gfx g) {
		hud.render(g);
	}

	/**
	 * Aus dem Mixin in setScreen: ersetzt den Vanilla-Titelbildschirm durch den Zensai-Startbildschirm,
	 * solange das Modul "Startbildschirm" an ist.
	 */
	public Screen replaceScreen(Screen screen) {
		if (screen == null || screen.getClass() != TitleScreen.class) return screen;
		if (vanillaTitleOnce) {
			vanillaTitleOnce = false;
			return screen;
		}
		return modules.titleScreen.isEnabled() ? new ZensaiTitleScreen() : screen;
	}

	/** Öffnet einmalig den Vanilla-Titelbildschirm. */
	public void openVanillaTitle() {
		vanillaTitleOnce = true;
		Mc.setScreen(new TitleScreen());
	}

	//? if >=1.21.11 {
	/*public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
	*///?} elif >=1.21.6 {
	/*public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
	*///?}

	/** Meldungen der Clips in der Aktionsleiste. */
	private static final dev.theredstonee.zensaiclient.core.clips.Clips.ActionBar CLIP_MESSAGES = new dev.theredstonee.zensaiclient.core.clips.Clips.ActionBar() {
		@Override
		public void show(String text) {
			Mc.actionBar(Mc.text(text));
		}

		@Override
		public String keyLabel(boolean record) {
			return Mc.keyName(record ? ZensaiKeys.toggleRecording : ZensaiKeys.saveClip);
		}
	};

	/** Tick-Arbeit des Zensai Clients – optional gemessen (core.perf.Probes). */
	private static void trsTick(java.util.function.Consumer<Minecraft> handler, Minecraft mc) {
		long probe = dev.theredstonee.zensaiclient.core.perf.Probes.begin();
		try {
			handler.accept(mc);
		} finally {
			dev.theredstonee.zensaiclient.core.perf.Probes.end(
					dev.theredstonee.zensaiclient.core.perf.Probes.TRS_TICK, probe);
		}
	}

	private void onTick(Minecraft mc) {
		migrateKeys(mc);
		dev.theredstonee.zensaiclient.menus.KeySearchUi.poll();
		// Touch-Modus (mobile Engine): feste Overlay-Tasten + Bildschirmtastatur; sonst nichts.
		dev.theredstonee.zensaiclient.touch.TouchHooks.tick();
		while (ZensaiKeys.hudProfile.consumeClick()) {
			String name = modules.profiles.cycle();
			Mc.actionBar(Mc.text(I18n.tr("toast.hudProfile", name)));
			saveConfig();
		}
		while (ZensaiKeys.menu.consumeClick()) {
			if (Mc.screen() == null) Mc.setScreen(new ZensaiMenuScreen(null));
		}
		while (ZensaiKeys.redstoneOverlay.consumeClick()) {
			modules.redstoneOverlay.toggle();
			Mc.actionBar(Mc.text(I18n.tr("toast.redstoneOverlay", modules.redstoneOverlay.isEnabled() ? I18n.tr("common.enabled") : I18n.tr("common.disabled"))));
			saveConfig();
		}
		// Clips & Aufnahme: aufgenommen wird im Launcher, hier nur die Tasten melden.
		while (ZensaiKeys.saveClip.consumeClick()) dev.theredstonee.zensaiclient.core.clips.Clips.get().saveClip();
		while (ZensaiKeys.toggleRecording.consumeClick()) dev.theredstonee.zensaiclient.core.clips.Clips.get().toggleRecording();
		dev.theredstonee.zensaiclient.core.clips.Clips.get().tick(modules.clips.isEnabled(), CLIP_MESSAGES);
		while (ZensaiKeys.fullbright.consumeClick()) {
			Mc.actionBar(Mc.text(modules.toggleGamma()));
			saveConfig();
		}
		while (ZensaiKeys.gammaCycle.consumeClick()) {
			Mc.actionBar(Mc.text(modules.cycleGamma()));
			saveConfig();
		}
		while (ZensaiKeys.autoRefill.consumeClick()) {
			modules.autoRefill.toggle();
			Mc.actionBar(Mc.text(I18n.tr("toast.autoRefill", modules.autoRefill.isEnabled() ? I18n.tr("common.enabled") : I18n.tr("common.disabled"))));
			saveConfig();
		}
		// Emote-Rad: Taste halten öffnet es, Loslassen (im Rad abgefragt) spielt das gezeigte Emote.
		while (ZensaiKeys.emoteWheel.consumeClick()) {
			if (Mc.screen() == null && mc.player != null && dev.theredstonee.zensaiclient.online.EmoteHooks.enabled()) {
				Mc.setScreen(new dev.theredstonee.zensaiclient.screen.EmoteWheelScreen());
			}
		}
		// Garderobe (Taste standardmäßig unbelegt)
		while (ZensaiKeys.worldMap.consumeClick()) {
			if (mc.player != null && modules.worldMap.isEnabled() && Mc.screen() == null) {
				dev.theredstonee.zensaiclient.screen.WorldMapScreen screen = dev.theredstonee.zensaiclient.screen.WorldMapScreen.create();
				if (screen != null) Mc.setScreen(screen);
			}
		}
		if (modules.keyDefaults.needsWorldMapKeyCheck() && mc.options != null) {
			modules.keyDefaults.markWorldMapKeyChecked();
			if (ZensaiKeys.resolveWorldMapConflict()) LOGGER.info("Weltkarten-Taste M war doppelt belegt – freigegeben");
			saveConfig();
		}
		while (ZensaiKeys.wardrobe.consumeClick()) {
			if (Mc.screen() == null && dev.theredstonee.zensaiclient.screen.WardrobeScreen.available()) {
				Mc.setScreen(dev.theredstonee.zensaiclient.screen.WardrobeScreen.create(null));
			}
		}
		// Notizen (Taste standardmäßig unbelegt): Zensai-Menü direkt auf der Notiz-Seite der aktuellen Welt.
		if (ZensaiKeys.notes != null) {
			while (ZensaiKeys.notes.consumeClick()) {
				if (Mc.screen() == null && modules.notes.notes.isEnabled()) {
					dev.theredstonee.zensaiclient.core.notes.Notes.requestOpen();
					Mc.setScreen(new ZensaiMenuScreen(null));
				}
			}
		}
		if (dev.theredstonee.zensaiclient.core.notes.Notes.get() != null) dev.theredstonee.zensaiclient.core.notes.Notes.get().tick(System.currentTimeMillis());
		// Sozial (Taste standardmäßig unbelegt) und Schnellantwort zum neuesten Toast (Y).
		while (ZensaiKeys.social.consumeClick()) dev.theredstonee.zensaiclient.social.SocialHooks.onSocialKey();
		while (ZensaiKeys.quickReply.consumeClick()) dev.theredstonee.zensaiclient.social.SocialHooks.onQuickReplyKey();
		// Wegpunkt- und Hotkey-Tasten gehören den Modulen (Tastenbelegung im Zensai-Menü).
		if (Mc.screen() == null) {
			if (moduleKeys.pressed(modules.waypointAddKey) && mc.player != null && modules.waypoints.isEnabled()) {
				Mc.setScreen(WaypointListScreen.newHere(null));
			}
			if (moduleKeys.pressed(modules.waypointQuickKey) && mc.player != null && modules.waypoints.isEnabled()) {
				waypoints.createQuick();
			}
			if (moduleKeys.pressed(modules.waypointListKey) && modules.waypoints.isEnabled()) {
				Mc.setScreen(new WaypointListScreen(null));
			}
			for (int i = 0; i < modules.hotkeyKeys.length; i++) {
				if (moduleKeys.pressed(modules.hotkeyKeys[i])) chat.onHotkey(i);
			}
		} else {
			moduleKeys.releaseAll();
		}
		waypoints.tick(mc);
		dev.theredstonee.zensaiclient.feature.AutoRefillHooks.tick();
		chat.tick(mc);
		dev.theredstonee.zensaiclient.qol.QolHooks.tick(mc);
		dev.theredstonee.zensaiclient.halloween.HalloweenHooks.tick(mc);
		if (dev.theredstonee.zensaiclient.comfort.ComfortHooks.tick(mc)) saveConfig();
		dev.theredstonee.zensaiclient.screenshot.ScreenshotHooks.tick();
		hud.tick();
		tickRedstone();
		dev.theredstonee.zensaiclient.online.OnlineHooks.tick(mc);
		dev.theredstonee.zensaiclient.online.EmoteHooks.tick(mc);
		dev.theredstonee.zensaiclient.perf.PerfHooks.tick(mc);
		dev.theredstonee.zensaiclient.net.NetHooks.tick(mc);
		dev.theredstonee.zensaiclient.net.ServerRulesNet.tick(mc);
	}

	/** Redstone-Werkzeuge; ein Fehler darf nie das Spiel stören (höchstens einmal je Minute geloggt). */
	private void tickRedstone() {
		try {
			dev.theredstonee.zensaiclient.compat.RedstoneProbe.tick(redstone);
		} catch (RuntimeException e) {
			redstone.reset();
			long now = System.currentTimeMillis();
			if (now - redstoneErrorLogged > 60_000) {
				redstoneErrorLogged = now;
				LOGGER.warn("Redstone-Werkzeuge: {}", e.toString());
			}
		}
	}

	/**
	 * Einmalige Umstellung alter Standard-Tasten: Zoom lag auf C, was ab Minecraft 1.12 mit
	 * "Hotbar speichern" kollidiert. Umgestellt wird nur, wenn die Taste noch auf dem alten
	 * Standard liegt – selbst belegte Tasten bleiben unangetastet.
	 */
	private void migrateKeys(Minecraft mc) {
		if (!modules.keyDefaults.needsZoomKeyMigration() || mc.options == null) return;
		if (ZensaiKeys.migrateZoomKey()) {
			mc.options.save();
			LOGGER.info("Zoom-Taste von C auf V umgestellt (C ist ab 1.12 'Hotbar speichern')");
		}
		modules.keyDefaults.markMigrated();
		saveConfig();
	}

	/** Speichert die Einstellungen (Fehler nur loggen). */
	public void saveConfig() {
		try {
			config.saveLater(modules.registry);
		} catch (IOException e) {
			LOGGER.error("Config konnte nicht gespeichert werden: {}", config.file(), e);
		}
	}

	// --- Hooks aus den Mixins ---

	/** Mausklick im Spiel (nicht in Menüs) → CPS-Zähler. */
	public void onMouseClick(int button) {
		if (Mc.screen() != null) return;
		long now = System.currentTimeMillis();
		if (button == Keys.MOUSE_LEFT) {
			leftClicks.record(now);
			// Angreifen/Abbauen beendet das eigene Emote (wie Bewegung).
			dev.theredstonee.zensaiclient.online.EmoteHooks.onAttack();
		}
		if (button == Keys.MOUSE_RIGHT) rightClicks.record(now);
	}

	/**
	 * Pro Frame aus getFov: aktualisiert den Zoom und liefert den FOV-Divisor. Das Fernrohr (ab 1.17)
	 * hat Vorrang; die filmische Kamera gilt auf Wunsch nur, solange gezoomt wird.
	 */
	public double updateZoom() {
		boolean wanted = modules.zoom.isEnabled()
				&& (forceZoom || (ZensaiKeys.zoom.isDown() && Mc.screen() == null));
		double factor = zoom.frame(wanted, Mc.scoping(), modules.zoomFactor.get(), modules.zoomSmooth.get(), System.nanoTime());
		boolean smooth = zoomCinematic.update(Mc.smoothCamera(), zoom.isActive() && modules.zoomCinematic.get());
		if (smooth != Mc.smoothCamera()) Mc.setSmoothCamera(smooth);
		return factor;
	}

	/** Mausrad während des Zooms; true = Ereignis verbraucht (Hotbar bleibt). */
	public boolean onScroll(double amount) {
		if (!zoom.isActive() || !modules.zoomScroll.get() || Mc.screen() != null) {
			// Freie Kamera: Mausrad ändert ihre Geschwindigkeit (statt der Hotbar).
			return dev.theredstonee.zensaiclient.cinematic.CinematicHooks.scroll(amount);
		}
		zoom.scroll(amount);
		return true;
	}

	/** Maus-Divisor während des Zooms (1 = unverändert), proportional zur Zoomstufe. */
	public double mouseDivisor() {
		return zoom.mouseDivisor(modules.zoomSlowMouse.get());
	}

	public boolean fullbright() {
		return modules.fullbright.isEnabled();
	}

	/** Gamma für die Lightmap (vorhanden = benutzen, leer = Vanilla); vom LightmapMixin je Frame gelesen. */
	public java.util.OptionalDouble gammaOverride() {
		return modules.gammaOverride();
	}

	// --- Zugriff ---

	public ZensaiModules modules() {
		return modules;
	}

	public HudManager hud() {
		return hud;
	}

	public ClickCounter leftClicks() {
		return leftClicks;
	}

	public ClickCounter rightClicks() {
		return rightClicks;
	}

	public PvpFeatures pvp() {
		return pvp;
	}

	public dev.theredstonee.zensaiclient.feature.ChatFeatures chat() {
		return chat;
	}

	public dev.theredstonee.zensaiclient.feature.Waypoints waypoints() {
		return waypoints;
	}

	public dev.theredstonee.zensaiclient.core.redstone.RedstoneTools redstone() {
		return redstone;
	}

	/** Zuletzt gezeichnetes Sichtfeld der Welt (Grad) – Grundlage der Wegpunkt-Projektion. */
	public double worldFov() {
		return worldFov;
	}

	/** Aus dem FOV-Mixin: das tatsächlich benutzte Sichtfeld merken. */
	public void setWorldFov(double fov) {
		if (fov > 1 && fov < 180) worldFov = fov;
	}

	public ToggleState sprintToggle() {
		return pvp.sprint();
	}

	public ToggleState sneakToggle() {
		return pvp.sneak();
	}

	public void setForceZoom(boolean forceZoom) {
		this.forceZoom = forceZoom;
	}
}
