package dev.theredstonee.zensaiclient;

import dev.theredstonee.zensaiclient.core.i18n.I18n;

import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.config.ConfigStore;
import dev.theredstonee.zensaiclient.core.input.ClickCounter;
import dev.theredstonee.zensaiclient.core.input.ToggleState;
import dev.theredstonee.zensaiclient.core.module.Module;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.core.zoom.ZoomState;
import dev.theredstonee.zensaiclient.dev.AutoTest;
import dev.theredstonee.zensaiclient.dev.HookStats;
import dev.theredstonee.zensaiclient.feature.ChatFeatures;
import dev.theredstonee.zensaiclient.feature.PvpFeatures;
import dev.theredstonee.zensaiclient.feature.Waypoints;
import dev.theredstonee.zensaiclient.hud.HudManager;
import dev.theredstonee.zensaiclient.screen.ZensaiMenuScreen;
import dev.theredstonee.zensaiclient.screen.ZensaiTitleScreen;
import dev.theredstonee.zensaiclient.screen.WaypointListScreen;
import dev.theredstonee.zensaiclient.ui.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiVideoSettings;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MouseHelper;
import dev.theredstonee.zensaiclient.compat.BlockOutline;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import org.lwjgl.input.Mouse;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Einstiegspunkt des Zensai Clients für Legacy-Forge (Minecraft 1.8.9 – 1.12.2, nur Client).
 * <p>
 * Kommt ohne Mixins/Coremod aus – alles läuft über Forge-Events:
 * HUD über {@link RenderGameOverlayEvent.Post}, eigenes Fadenkreuz durch Abbrechen von
 * {@link RenderGameOverlayEvent.Pre} (CROSSHAIRS), Zoom über {@link EntityViewRenderEvent.FOVModifier},
 * Freelook über {@link EntityViewRenderEvent.CameraSetup}, CPS und Zoom-Mausrad über {@link MouseEvent},
 * langsamere Maus über einen eigenen {@link MouseHelper}, Fullbright über einen kurzzeitig ersetzten
 * Gamma-Wert nur während der Lightmap-Berechnung, Zensai-Startbildschirm über {@link GuiOpenEvent}.
 */
@Mod(modid = ZensaiClient.MOD_ID, name = "Zensai Client", version = BuildInfo.VERSION, useMetadata = true, clientSideOnly = true,
		acceptedMinecraftVersions = BuildInfo.ACCEPTED_MINECRAFT)
public final class ZensaiClient {
	/** Suche in der Tastenbelegung (Steuerung); öffentlich für den Autotest. */
	public static final dev.theredstonee.zensaiclient.menus.LegacyKeySearch keySearch = new dev.theredstonee.zensaiclient.menus.LegacyKeySearch();
	/** Fehlerbildschirm mit Neu anmelden, Erneut verbinden …; öffentlich für den Autotest. */
	public static final dev.theredstonee.zensaiclient.menus.LegacyDisconnect disconnect = new dev.theredstonee.zensaiclient.menus.LegacyDisconnect();
	/** Kontowechsel (Spiel-Thread über den Client-Tick). */
	static dev.theredstonee.zensaiclient.core.account.LegacySessionSwap accountSwap;
	public static final String MOD_ID = "zensaiclient";
	public static final Logger LOGGER = LogManager.getLogger("Zensai Client");

	private static ZensaiClient instance;

	private final ZensaiModules modules = new ZensaiModules();
	private final ClickCounter leftClicks = new ClickCounter();
	private final ClickCounter rightClicks = new ClickCounter();
	private final ZoomState zoom = new ZoomState();
	/** Filmische Kamera nur während des Zooms (stellt den Wert des Spielers danach wieder her). */
	private final dev.theredstonee.zensaiclient.core.util.FlagOverride zoomCinematic =
			new dev.theredstonee.zensaiclient.core.util.FlagOverride();
	private final PvpFeatures pvp = new PvpFeatures(modules);
	private final ChatFeatures chat = new ChatFeatures(modules);
	/** Redstone-Werkzeuge: Signalstärke, Takt-Messer, Signal-Overlay (Logik in core.redstone). */
	private final dev.theredstonee.zensaiclient.core.redstone.RedstoneTools redstone =
			new dev.theredstonee.zensaiclient.core.redstone.RedstoneTools(modules);
	private long redstoneErrorLogged;
	/** Tastendruck-Erkennung für die Modul-Tasten (Wegpunkte, Text-Hotkeys). */
	private final dev.theredstonee.zensaiclient.core.input.KeyPresses moduleKeys =
			new dev.theredstonee.zensaiclient.core.input.KeyPresses(dev.theredstonee.zensaiclient.compat.Keys::isDown);
	/** Module im Zensai-Menü (ohne die, die unter Legacy-Forge nicht umsetzbar sind). */
	private final List<Module> menuModules;
	private ConfigStore config;
	private Waypoints waypoints;
	private HudManager hud;
	/** Tatsächlich benutztes senkrechtes Sichtfeld (aus dem FOV-Ereignis) – für die Wegpunkt-Projektion. */
	private double worldFov = 70;
	/** Welt des letzten Ticks – Wechsel verwirft Minimap-Speicher und Chat-Zusammenfassung. */
	private WorldClient lastWorld;
	/** Kein Schadens-Wackeln: ersetzter {@code hurtTime}-Wert, solange {@link #hurtSwapped}. */
	private int savedHurtTime;
	private boolean hurtSwapped;
	private String version = "?";
	/** Nur für den Autotest: Zoom ohne Tastendruck erzwingen. */
	private boolean forceZoom;
	/** Der nächste FOV-Aufruf gehört zur Hand (nicht zoomen). */
	private boolean handPass;
	/** Fullbright: ersetzter Gamma-Wert, solange {@link #gammaSwapped}. */
	private float savedGamma;
	private boolean gammaSwapped;
	/** Einmalig den Vanilla-Titelbildschirm zulassen ("Klassisch" auf dem Zensai-Startbildschirm). */
	private boolean vanillaTitleOnce;

	public ZensaiClient() {
		List<Module> list = new ArrayList<>(modules.registry.all());
		// Treffer-Farbe: in RendererLivingEntity fest einprogrammiert – ohne Coremod nicht änderbar.
		list.remove(modules.hitColor);
		// Niedriges Feuer braucht den Feuer-Overlay-Renderer – ohne Coremod nicht machbar.
		list.remove(modules.lowFire);
		// Titel verschieben/skalieren: Forge zeichnet Titel hier ohne Ereignis (siehe LegacyQol).
		list.remove(modules.qol.titles);
		// Schild-Position: Schilde gibt es erst ab 1.9, das Hand-Ereignis (RenderSpecificHandEvent) erst ab Forge für 1.10.2.
		//? if <1.10.2 {
		list.remove(modules.shieldPosition);
		//?}
		menuModules = Collections.unmodifiableList(list);
	}

	public static ZensaiClient get() {
		return instance;
	}

	private static final boolean BENCH_VANILLA = Boolean.getBoolean("zensaiclient.bench.vanilla");

	@Mod.EventHandler
	public void preInit(FMLPreInitializationEvent event) {
		instance = this;
		version = event.getModMetadata().version;
		// Benchmark „Vanilla“ (-PtrsBenchVanilla): Zensai Client bleibt ganz aus, nur der Messablauf läuft (siehe init).
		if (BENCH_VANILLA) return;
		// Begleiter am Boden: unsichtbarer Anker im Entity-Durchgang (zeichnet Pinguine vor dem Wasser)
		dev.theredstonee.zensaiclient.online.LegacyPets.registerRenderer();
		File file = new File(event.getModConfigurationDirectory(), "zensaiclient.json");
		// Farben des Launchers (config/zensaiclient/launcher-theme.json) – fehlt sie, gilt das Standard-Thema.
		dev.theredstonee.zensaiclient.core.ui.Theme.loadFrom(file.getParentFile().toPath());
		dev.theredstonee.zensaiclient.core.i18n.I18n.init(file.getParentFile().toPath());
		dev.theredstonee.zensaiclient.core.clips.Clips.init(file.getParentFile().toPath());
		// Konten: Wechsel ohne Neustart (mit Zensai Launcher dessen Konten, sonst eigene Anmeldung je Instanz).
		accountSwap = new dev.theredstonee.zensaiclient.core.account.LegacySessionSwap(() -> Minecraft.getMinecraft(),
				net.minecraft.util.Session.class, () -> {
					net.minecraft.util.Session s = Minecraft.getMinecraft().getSession();
					return s == null ? null : new dev.theredstonee.zensaiclient.core.account.SessionData(s.getPlayerID(), s.getUsername(), s.getToken(), null);
				}, () -> Mc.world() != null, file.getParentFile().toPath(), "Zensai-Client/" + version + " (Minecraft " + Mc.version() + "; forge)", message -> LOGGER.info(message));
		dev.theredstonee.zensaiclient.core.account.AccountManager.init(accountSwap);
		// Bug melden (Zensai-Menü): Mod-Liste, Log und Screenshots aus dem Spielordner, Senden über die Zensai API.
		dev.theredstonee.zensaiclient.core.bugreport.BugReports.init(file.getParentFile().toPath(), version, Mc.version(), "forge");
		// Grafik-Modus „Schön“/„Max FPS“ (config/zensaiclient/fps-mode.json).
		dev.theredstonee.zensaiclient.core.perf.FpsConfigMode.init(file.getParentFile().toPath());
		initWaypoints(event.getModConfigurationDirectory());
		// Karten (Minimap + Weltkarte): Kartenspeicher unter config/zensaiclient/maps.
		dev.theredstonee.zensaiclient.core.map.MapEngine.init(modules, event.getModConfigurationDirectory().toPath());
		// Notizen je Welt (config/zensaiclient/notes): Seite im Zensai-Menü, Taste, angeheftete Notiz im HUD.
		dev.theredstonee.zensaiclient.core.notes.Notes.init(modules, event.getModConfigurationDirectory().toPath(), message -> LOGGER.info(message));
		// Kamera-Fahrten (config/zensaiclient-cinematic.json).
		dev.theredstonee.zensaiclient.cinematic.LegacyCinematic.init(modules, event.getModConfigurationDirectory().toPath());
		config = new ConfigStore(file.toPath());
		ConfigStore.Status status = config.load(modules.registry);
		// Menü-Stil für Vanilla-Menüs (Pause, Serverliste, Laden, Optionen, Welten).
		dev.theredstonee.zensaiclient.core.menus.MenuStyle.install(modules);
		if (status == ConfigStore.Status.RECOVERED) {
			LOGGER.warn("Config war beschädigt – Standardwerte geladen, Sicherung: {}", config.brokenFile());
		}
		LOGGER.info("Config {} ({})", status, config.file());
		// Zensai API (Abzeichen, Zensai-Umhänge, Presence) + Umhang-Physik; nichts davon blockiert den Start.
		dev.theredstonee.zensaiclient.online.LegacyOnline.init(event.getModConfigurationDirectory().toPath(), modules,
				version, Mc.version(), message -> LOGGER.info(message));
		// Leistung (Dynamische FPS, Culling, Partikel, Welt-Details, FPS-Boost); Leistungs-Mods übernehmen ihre Teile.
		dev.theredstonee.zensaiclient.perf.LegacyPerf.init(modules, Mc.version(), message -> LOGGER.info(message));
		// Netzwerk-Optimierung + Ping-Messung (Handler an der Client-Verbindung, siehe core.net).
		dev.theredstonee.zensaiclient.net.NetHooks.init(modules, message -> LOGGER.info(message));
		// Zensai Server Rules: Server sperrt/erzwingt Module (Kanäle Zensai|Rules/Zensai|Hello, Logik in core.serverrules).
		dev.theredstonee.zensaiclient.net.ServerRulesNet.init(modules, version, Mc.version(), message -> LOGGER.info(message));
	}

	@Mod.EventHandler
	public void init(FMLInitializationEvent event) {
		if (BENCH_VANILLA) {
			LOGGER.info("Zensai Client aus (Benchmark Vanilla)");
			AutoTest.installIfRequested();
			return;
		}
		ZensaiKeys.register();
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
		installSocialOverlay();
		// Komfort-/PvP-Paket (Erwähnungen, Filter, Auto-Reconnect, Warnungen, Zähler, Streamer-Modus …).
		dev.theredstonee.zensaiclient.qol.LegacyQol.init(modules);
		// Komfort-Paket 2: Tooltips, Server-Profile, Panorama (eigene Kamera-Drehung).
		dev.theredstonee.zensaiclient.comfort.LegacyComfort.init(modules);
		// Screenshot-Werkzeuge: Vorschau nach F2, Chat-Aktionen, Bild-Editor, Essential-Vorschau ersetzen.
		dev.theredstonee.zensaiclient.screenshot.LegacyScreenshots.install(modules);
		dev.theredstonee.zensaiclient.feature.AutoRefillHooks.init(modules);
		hud = new HudManager(modules);
		MinecraftForge.EVENT_BUS.register(this);
		MinecraftForge.EVENT_BUS.register(dev.theredstonee.zensaiclient.qol.LegacyQol.get());
		MinecraftForge.EVENT_BUS.register(dev.theredstonee.zensaiclient.comfort.LegacyComfort.get());
		MinecraftForge.EVENT_BUS.register(new dev.theredstonee.zensaiclient.menus.LegacyMenus());
		MinecraftForge.EVENT_BUS.register(new dev.theredstonee.zensaiclient.menus.LegacyPartners());
		MinecraftForge.EVENT_BUS.register(keySearch);
		MinecraftForge.EVENT_BUS.register(disconnect);
		MinecraftForge.EVENT_BUS.register(new dev.theredstonee.zensaiclient.online.LegacyOnline.NameTags());
		// Creator-Programm: Fan-Symbole über dem Kopf und in der Tabliste.
		MinecraftForge.EVENT_BUS.register(new dev.theredstonee.zensaiclient.online.LegacyFans());
		// Begleiter am Boden (Pinguine): Zeichnen nach der Welt
		MinecraftForge.EVENT_BUS.register(new dev.theredstonee.zensaiclient.online.LegacyPets());
		// Kamera-Fahrten: Tasten, Hilfs-Kamera je Bild, keine Hand.
		MinecraftForge.EVENT_BUS.register(dev.theredstonee.zensaiclient.cinematic.LegacyCinematic.get());
		MinecraftForge.EVENT_BUS.register(dev.theredstonee.zensaiclient.perf.LegacyPerf.get());
		MinecraftForge.EVENT_BUS.register(dev.theredstonee.zensaiclient.net.NetHooks.get());
		// Schild-Position (ab 1.10.2): Schild-Hand der 1. Person selbst zeichnen.
		dev.theredstonee.zensaiclient.render.LegacyShield.install(modules);
		AutoTest.installIfRequested();
		// Legacy-Forge hat kein "Client stoppt"-Ereignis – beim Beenden trotzdem speichern.
		Runtime.getRuntime().addShutdownHook(new Thread(this::saveConfig, "Zensai Client config save"));
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			if (dev.theredstonee.zensaiclient.core.map.MapEngine.get() != null) dev.theredstonee.zensaiclient.core.map.MapEngine.get().shutdown();
			if (dev.theredstonee.zensaiclient.core.notes.Notes.get() != null) dev.theredstonee.zensaiclient.core.notes.Notes.get().save();
		}, "Zensai Client map save"));
	}

	/** Sozial-Benachrichtigungen (Toasts): Ton, Vollbild, Name der Schnelltaste. */
	private void installSocialOverlay() {
		try {
			dev.theredstonee.zensaiclient.core.social.SocialOverlay.install(new dev.theredstonee.zensaiclient.core.social.SocialPlatform() {
				@Override
				public void playToastSound() {
					try {
						Mc.toastSound();
					} catch (RuntimeException ignored) {
						// ohne Ton weiter
					}
				}

				@Override
				public boolean fullscreen() {
					return Mc.fullscreen();
				}

				@Override
				public String quickReplyKey() {
					if (ZensaiKeys.quickReply == null || ZensaiKeys.quickReply.getKeyCode() == org.lwjgl.input.Keyboard.KEY_NONE) return null;
					return net.minecraft.client.settings.GameSettings.getKeyDisplayString(ZensaiKeys.quickReply.getKeyCode());
				}

				@Override
				public int vanillaToastBottom() {
					return vanillaNoticeBottom();
				}

				@Override
				public boolean openSocial() {
					try {
						if (!dev.theredstonee.zensaiclient.screen.MenuScreens.friendsAvailable()) return false;
						Mc.setScreen(dev.theredstonee.zensaiclient.screen.MenuScreens.social(null));
						return true;
					} catch (RuntimeException e) {
						return false;
					}
				}
			}, modules);
		} catch (RuntimeException e) {
			LOGGER.warn("Sozial-Benachrichtigungen nicht verfügbar: " + e);
		}
	}

	private static final dev.theredstonee.zensaiclient.core.social.VanillaToastProbe TOAST_PROBE =
			new dev.theredstonee.zensaiclient.core.social.VanillaToastProbe();
	private static final dev.theredstonee.zensaiclient.core.social.VanillaToastProbe.Achievement ACHIEVEMENT_PROBE =
			new dev.theredstonee.zensaiclient.core.social.VanillaToastProbe.Achievement();

	/**
	 * Unterkante der Vanilla-Meldungen oben rechts (Sozial-Toasts weichen darunter aus): bis 1.11.2 das Erfolgs-Fenster
	 * (fährt senkrecht herein/hinaus, auch der Tutorial-Hinweis „Inventar öffnen“), ab 1.12 die Toasts.
	 */
	static int vanillaNoticeBottom() {
		try {
			Minecraft mc = Minecraft.getMinecraft();
			//? if >=1.12 {
			/*return TOAST_PROBE.bottom(mc.getToastGui());
			*///?} else {
			if (Mc.player() == null) return 0;
			return ACHIEVEMENT_PROBE.bottom(mc.guiAchievement, Minecraft.getSystemTime());
			//?}
		} catch (RuntimeException | LinkageError e) {
			return 0;
		}
	}

	/** Wegpunkt-Datei neben der Config (erst hier, weil das Verzeichnis aus preInit kommt). */
	private void initWaypoints(File configDir) {
		waypoints = new Waypoints(modules, new File(configDir, "zensaiclient-waypoints.json").toPath());
	}

	@Mod.EventHandler
	public void postInit(FMLPostInitializationEvent event) {
		if (BENCH_VANILLA) return;
		Minecraft mc = Minecraft.getMinecraft();
		// Nur den Vanilla-MouseHelper ersetzen – hat ein anderer Mod schon einen eigenen, bleibt der.
		boolean ownMouse = mc.mouseHelper != null && mc.mouseHelper.getClass() == MouseHelper.class;
		if (ownMouse) mc.mouseHelper = new ZoomMouseHelper(this);
		else LOGGER.warn("MouseHelper ist bereits ersetzt ({}) – Zoom verlangsamt die Maus nicht, kein Freelook", mc.mouseHelper);
		LOGGER.info("Zensai Client {} initialisiert (Minecraft {}) – {} Module, Forge-Events registriert, Maus-Hook {}",
				version, Mc.version(), modules.registry.all().size(), ownMouse ? "aktiv" : "inaktiv");
	}

	// --- Forge-Events ---

	/** Meldungen der Clips in der Aktionsleiste. */
	private static final dev.theredstonee.zensaiclient.core.clips.Clips.ActionBar CLIP_MESSAGES = new dev.theredstonee.zensaiclient.core.clips.Clips.ActionBar() {
		@Override
		public void show(String text) {
			Mc.actionBar(text);
		}

		@Override
		public String keyLabel(boolean record) {
			return net.minecraft.client.settings.GameSettings.getKeyDisplayString(
					(record ? ZensaiKeys.toggleRecording : ZensaiKeys.saveClip).getKeyCode());
		}
	};

	@SubscribeEvent
	public void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) return;
		if (accountSwap != null) accountSwap.drain();
		dev.theredstonee.zensaiclient.screenshot.LegacyScreenshots.tick();
		Minecraft mc = Minecraft.getMinecraft();
		dev.theredstonee.zensaiclient.net.ServerRulesNet.tick(mc);
		dev.theredstonee.zensaiclient.ui.BorderlessDisplay.tick(mc);
		dev.theredstonee.zensaiclient.halloween.LegacyHalloween.tick(mc);
		// Touch-Modus (mobile Engine): feste Overlay-Tasten + Bildschirmtastatur; sonst nichts.
		dev.theredstonee.zensaiclient.touch.TouchHooks.tick();
		migrateKeys(mc);
		while (ZensaiKeys.hudProfile.isPressed()) {
			Mc.actionBar(I18n.tr("toast.hudProfile", modules.profiles.cycle()));
			saveConfig();
		}
		while (ZensaiKeys.menu.isPressed()) {
			if (mc.currentScreen == null) mc.displayGuiScreen(new ZensaiMenuScreen(null));
		}
		while (ZensaiKeys.redstoneOverlay.isPressed()) {
			modules.redstoneOverlay.toggle();
			Mc.actionBar(I18n.tr("toast.redstoneOverlay", modules.redstoneOverlay.isEnabled() ? I18n.tr("common.enabled") : I18n.tr("common.disabled")));
			saveConfig();
		}
		// Clips & Aufnahme: aufgenommen wird im Launcher, hier nur die Tasten melden.
		while (ZensaiKeys.saveClip.isPressed()) dev.theredstonee.zensaiclient.core.clips.Clips.get().saveClip();
		while (ZensaiKeys.toggleRecording.isPressed()) dev.theredstonee.zensaiclient.core.clips.Clips.get().toggleRecording();
		dev.theredstonee.zensaiclient.core.clips.Clips.get().tick(modules.clips.isEnabled(), CLIP_MESSAGES);
		while (ZensaiKeys.fullbright.isPressed()) {
			Mc.actionBar(modules.toggleGamma());
			saveConfig();
		}
		while (ZensaiKeys.gammaCycle.isPressed()) {
			Mc.actionBar(modules.cycleGamma());
			saveConfig();
		}
		while (ZensaiKeys.autoRefill.isPressed()) {
			modules.autoRefill.toggle();
			Mc.actionBar(I18n.tr("toast.autoRefill", modules.autoRefill.isEnabled() ? I18n.tr("common.enabled") : I18n.tr("common.disabled")));
			saveConfig();
		}
		// Emote-Rad: Taste halten öffnet es, Loslassen (im Rad abgefragt) spielt das gezeigte Emote.
		while (ZensaiKeys.emoteWheel.isPressed()) {
			if (mc.currentScreen == null && Mc.player() != null && dev.theredstonee.zensaiclient.online.LegacyEmotes.enabled()) {
				mc.displayGuiScreen(new dev.theredstonee.zensaiclient.screen.EmoteWheelScreen());
			}
		}
		// Weltkarte (M)
		while (ZensaiKeys.worldMap.isPressed()) {
			if (mc.currentScreen == null && Mc.player() != null && modules.worldMap.isEnabled()) {
				dev.theredstonee.zensaiclient.screen.WorldMapScreen screen = dev.theredstonee.zensaiclient.screen.WorldMapScreen.create();
				if (screen != null) mc.displayGuiScreen(screen);
			}
		}
		if (modules.keyDefaults.needsWorldMapKeyCheck() && mc.gameSettings != null) {
			modules.keyDefaults.markWorldMapKeyChecked();
			if (ZensaiKeys.resolveWorldMapConflict()) LOGGER.info("Weltkarten-Taste M war doppelt belegt – freigegeben");
			saveConfig();
		}
		// Garderobe (Taste standardmäßig unbelegt)
		while (ZensaiKeys.wardrobe.isPressed()) {
			if (mc.currentScreen == null && dev.theredstonee.zensaiclient.screen.WardrobeScreen.available()) {
				mc.displayGuiScreen(dev.theredstonee.zensaiclient.screen.WardrobeScreen.create(null));
			}
		}
		// Notizen (Taste standardmäßig unbelegt): Zensai-Menü direkt auf der Notiz-Seite der aktuellen Welt.
		while (ZensaiKeys.notes.isPressed()) {
			if (mc.currentScreen == null && modules.notes.notes.isEnabled()) {
				dev.theredstonee.zensaiclient.core.notes.Notes.requestOpen();
				mc.displayGuiScreen(new ZensaiMenuScreen(null));
			}
		}
		if (dev.theredstonee.zensaiclient.core.notes.Notes.get() != null) dev.theredstonee.zensaiclient.core.notes.Notes.get().tick(System.currentTimeMillis());
		// Sozial-Bildschirm (Taste standardmäßig unbelegt) und Schnelltaste zum neuesten Toast (Y).
		while (ZensaiKeys.social.isPressed()) {
			if (mc.currentScreen == null && dev.theredstonee.zensaiclient.screen.MenuScreens.friendsAvailable()) {
				mc.displayGuiScreen(dev.theredstonee.zensaiclient.screen.MenuScreens.social(null));
			}
		}
		while (ZensaiKeys.quickReply.isPressed()) {
			if (mc.currentScreen != null) continue;
			try {
				dev.theredstonee.zensaiclient.core.social.SocialOverlay.QuickAction action =
						dev.theredstonee.zensaiclient.core.social.SocialOverlay.takeQuickAction();
				if (action != null) mc.displayGuiScreen(dev.theredstonee.zensaiclient.screen.MenuScreens.socialAction(action, null));
			} catch (RuntimeException e) {
				LOGGER.warn("Schnellantwort: " + e);
			}
		}
		// Wegpunkt- und Hotkey-Tasten gehören den Modulen (Tastenbelegung im Zensai-Menü).
		if (mc.currentScreen == null) {
			if (moduleKeys.pressed(modules.waypointAddKey) && Mc.player() != null && modules.waypoints.isEnabled()) {
				mc.displayGuiScreen(WaypointListScreen.newHere(null));
			}
			if (moduleKeys.pressed(modules.waypointQuickKey) && Mc.player() != null && modules.waypoints.isEnabled()) {
				waypoints.createQuick();
			}
			if (moduleKeys.pressed(modules.waypointListKey) && modules.waypoints.isEnabled()) {
				mc.displayGuiScreen(new WaypointListScreen(null));
			}
			for (int i = 0; i < modules.hotkeyKeys.length; i++) {
				if (moduleKeys.pressed(modules.hotkeyKeys[i])) chat.onHotkey(i);
			}
		} else {
			moduleKeys.releaseAll();
		}
		checkWorldChange();
		pvp.tick(mc);
		dev.theredstonee.zensaiclient.feature.AutoRefillHooks.tick();
		chat.tick(mc);
		waypoints.tick();
		hud.tick();
		tickRedstone();
		dev.theredstonee.zensaiclient.online.LegacyOnline.tick(mc);
		dev.theredstonee.zensaiclient.online.LegacyEmotes.tick(mc);
	}

	/** Weltwechsel erkennen (Legacy-Forge hat dafür kein eigenes Ereignis). */
	private void checkWorldChange() {
		WorldClient world = Mc.world();
		if (world == lastWorld) return;
		lastWorld = world;
		hud.onWorldChange();
		chat.onWorldChange();
		if (world == null) waypoints.onDisconnect();
	}

	/** Reichweite und Combo: jeder Schlag des eigenen Spielers (reine Anzeige). */
	@SubscribeEvent
	public void onAttackEntity(AttackEntityEvent event) {
		EntityPlayer player = Mc.player();
		//? if >=1.9 {
		/*if (event.getEntityPlayer() == player) pvp.onAttack(player, event.getTarget());
		*///?} else
		if (event.entityPlayer == player) pvp.onAttack(player, event.target);
	}

	/** Chat-Verbesserungen (zuletzt, damit andere Mods die Nachricht unverändert sehen). */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onChatReceived(ClientChatReceivedEvent event) {
		if (event.isCanceled()) return;
		chat.onChatReceived(event);
	}

	/** Eigene Farbe/Stärke für den Rahmen um den anvisierten Block. */
	@SubscribeEvent
	public void onBlockHighlight(DrawBlockHighlightEvent event) {
		if (!modules.blockOutline.isEnabled()) return;
		float alpha = (float) (modules.blockOutlineOpacity.get() / 100.0);
		if (BlockOutline.draw(event, modules.blockOutlineColor.rgb(), alpha, modules.blockOutlineWidth.getFloat())) {
			event.setCanceled(true);
		}
	}

	/** Strg+Klick im Chat kopiert die angeklickte Zeile. */
	@SubscribeEvent
	public void onGuiMouseInput(GuiScreenEvent.MouseInputEvent.Pre event) {
		// Screenshot-Vorschau oben rechts: Klick in jedem Bildschirm.
		if (dev.theredstonee.zensaiclient.screenshot.LegacyScreenshots.onMouse(Mc.eventGui(event))) {
			event.setCanceled(true);
			return;
		}
		if (!(Mc.eventGui(event) instanceof GuiChat)) return;
		if (!Mouse.getEventButtonState()) return;
		// [Bearbeiten] [Link kopieren] [Bild kopieren] hinter „Screenshot gespeichert“.
		if (Mouse.getEventButton() == 0 && !GuiScreen.isShiftKeyDown() && !GuiScreen.isCtrlKeyDown()
				&& dev.theredstonee.zensaiclient.screenshot.LegacyScreenshots.onChatClick()) {
			event.setCanceled(true);
			return;
		}
		// Klick auf markierte Koordinaten → „Als Wegpunkt speichern“ (Umschalt fügt wie in Vanilla nur den Text ein).
		if (Mouse.getEventButton() == 0 && !GuiScreen.isShiftKeyDown() && !GuiScreen.isCtrlKeyDown()
				&& chat.onLinkClick(Mouse.getX(), Mouse.getY())) {
			event.setCanceled(true);
			return;
		}
		// Strg+Linksklick und/oder Rechtsklick (Einstellung „Zeile kopieren mit“).
		if (!dev.theredstonee.zensaiclient.qol.LegacyQol.copyAllowed(Mouse.getEventButton(), GuiScreen.isCtrlKeyDown())) return;
		if (chat.onChatClick(Mouse.getX(), Mouse.getY())) event.setCanceled(true);
	}

	@SubscribeEvent
	public void onRenderTick(TickEvent.RenderTickEvent event) {
		Minecraft mc = Minecraft.getMinecraft();
		if (event.phase == TickEvent.Phase.START) {
			handPass = false;
			dev.theredstonee.zensaiclient.render.ColorPass.frameStart();
			updateZoom(mc);
			// Fullbright: Gamma nur bis zur Lightmap-Berechnung ersetzen (siehe restoreGamma).
			// In den Video-Einstellungen nicht – dort zeigt/ändert der Regler den echten Wert.
			if (modules.fullbright.isEnabled() && Mc.world() != null && !(mc.currentScreen instanceof GuiVideoSettings)) {
				savedGamma = mc.gameSettings.gammaSetting;
				mc.gameSettings.gammaSetting = (float) modules.gammaValue();
				gammaSwapped = true;
				HookStats.lightmap++;
			}
			// Kein Schadens-Wackeln: hurtTime nur für dieses Bild auf 0 (die Kamera kippt dann nicht).
			if (modules.noHurtCam.isEnabled() && Mc.player() != null && Mc.player().hurtTime > 0) {
				savedHurtTime = Mc.player().hurtTime;
				Mc.player().hurtTime = 0;
				hurtSwapped = true;
			}
		} else {
			restoreGamma(mc);
			restoreHurtTime();
			// Farben bei ausgeblendeter Oberfläche (F1): dann gibt es kein Overlay-Ereignis.
			if (Mc.world() != null && Mc.hudHidden() && mc.currentScreen == null) {
				dev.theredstonee.zensaiclient.render.ColorPass.afterLevel(event.renderTickTime);
			}
		}
	}

	private void restoreHurtTime() {
		if (!hurtSwapped) return;
		hurtSwapped = false;
		if (Mc.player() != null) Mc.player().hurtTime = savedHurtTime;
	}

	/**
	 * Lightmap ist berechnet (erstes Ereignis nach {@code updateLightmap} in {@code renderWorld}) →
	 * echten Gamma-Wert sofort zurück. So sieht nichts anderes (Menüs, Speichern der Optionen) je 16.0.
	 */
	@SubscribeEvent(priority = EventPriority.HIGHEST)
	public void onFogColors(EntityViewRenderEvent.FogColors event) {
		restoreGamma(Minecraft.getMinecraft());
	}

	@SubscribeEvent
	public void onFov(EntityViewRenderEvent.FOVModifier event) {
		HookStats.fov++;
		restoreGamma(Minecraft.getMinecraft());
		if (handPass) {
			// Hand nicht mitzoomen.
			handPass = false;
			return;
		}
		// Kamera-Fahrt: Sichtfeld der Fahrt (ohne Zoom).
		float cinematicFov = dev.theredstonee.zensaiclient.cinematic.LegacyCinematic.fov();
		if (cinematicFov > 0) {
			event.setFOV(cinematicFov);
			return;
		}
		double factor = zoom.factor();
		if (factor != 1.0) event.setFOV((float) (event.getFOV() / factor));
		// Tatsächlich benutztes Sichtfeld merken – damit rechnet die Wegpunkt-Projektion.
		float fov = event.getFOV();
		if (fov > 1 && fov < 180) worldFov = fov;
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onRenderHand(RenderHandEvent event) {
		// Direkt danach fragt renderHand() das Sichtfeld ab.
		handPass = true;
	}

	/** Freelook: Kamera mit eigenen Blickwinkeln um die Spielfigur drehen. */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onCameraSetup(EntityViewRenderEvent.CameraSetup event) {
		if (!pvp.freelook().active()) return;
		HookStats.camera++;
		// Vanilla übergibt yaw + 180° (Blickrichtung → Kameradrehung).
		Mc.setCamera(event, pvp.freelook().yaw() + 180.0F, pvp.freelook().pitch());
	}

	@SubscribeEvent
	public void onMouse(MouseEvent event) {
		HookStats.mouseEvent++;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.currentScreen != null) return;
		int button = Mc.mouseButton(event);
		if (Mc.mouseButtonDown(event)) {
			long now = System.currentTimeMillis();
			if (button == 0) {
				leftClicks.record(now);
				// Angreifen/Abbauen beendet das eigene Emote (wie Bewegung).
				dev.theredstonee.zensaiclient.online.LegacyEmotes.onAttack();
			} else if (button == 1) {
				rightClicks.record(now);
			}
		}
		// Reines Mausrad-Ereignis während des Zooms → Zoomstufe statt Hotbar.
		int wheel = Mc.mouseWheel(event);
		if (button == -1 && wheel != 0 && zoom.isActive() && modules.zoomScroll.get()) {
			HookStats.scroll++;
			zoom.scroll(wheel);
			event.setCanceled(true);
		} else if (button == -1 && wheel != 0 && dev.theredstonee.zensaiclient.cinematic.LegacyCinematic.scroll(wheel > 0 ? 1 : -1)) {
			// Freie Kamera: Mausrad ändert ihre Geschwindigkeit (statt der Hotbar).
			event.setCanceled(true);
		}
	}

	/** Farben: Welt und Hand sind gezeichnet, HUD und Menüs kommen erst danach. */
	@SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
	public void onOverlayColors(RenderGameOverlayEvent.Pre event) {
		if (Mc.overlayType(event) != RenderGameOverlayEvent.ElementType.ALL) return;
		dev.theredstonee.zensaiclient.render.ColorPass.afterLevel(Mc.partialTicks(event));
	}

	/** Vanilla-Fadenkreuz bzw. ab 1.9 die Effektsymbole oben rechts ausblenden, solange Zensai sie selbst zeichnet. */
	@SubscribeEvent
	public void onOverlayPre(RenderGameOverlayEvent.Pre event) {
		if (Mc.overlayType(event) == RenderGameOverlayEvent.ElementType.CROSSHAIRS && hud.crosshair().replacesVanilla()) {
			HookStats.crosshair++;
			event.setCanceled(true);
		}
		//? if >=1.9 {
		/*if (Mc.overlayType(event) == RenderGameOverlayEvent.ElementType.POTION_ICONS && modules.effects.isEnabled()) event.setCanceled(true);
		*///?}
	}

	@SubscribeEvent
	public void onOverlay(RenderGameOverlayEvent.Post event) {
		if (Mc.overlayType(event) != RenderGameOverlayEvent.ElementType.ALL) return;
		HookStats.hud++;
		ScaledResolution res = Mc.resolution(event);
		hud.render(Gfx.of(res.getScaledWidth(), res.getScaledHeight()), Mc.partialTicks(event));
		// Halloween: Spuk-Effekte, Jumpscares, Toasts „Kürbis gefunden!“.
		dev.theredstonee.zensaiclient.halloween.LegacyHalloween.hud(res.getScaledWidth(), res.getScaledHeight(), Mc.partialTicks(event));
		dev.theredstonee.zensaiclient.chatheads.ChatHeads.render(res.getScaledHeight());
		// Sozial-Toasts im Spiel (über Bildschirmen zeichnet sie onScreenDrawn).
		if (Mc.screen() == null && !Mc.hudHidden()) drawToasts(res.getScaledWidth(), res.getScaledHeight());
		dev.theredstonee.zensaiclient.screenshot.LegacyScreenshots.hud(res.getScaledWidth(), res.getScaledHeight());
		// Welt-Hosting: rotes Abzeichen „Öffentlicher Link aktiv“.
		if (!Mc.hudHidden()) drawHostingBadge(res.getScaledWidth(), res.getScaledHeight(), -1, -1);
	}

	/** Sozial-Toasts über jedem Bildschirm (nach allem anderen, auch nach dem Redstone-Menü-Stil). */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onScreenDrawn(GuiScreenEvent.DrawScreenEvent.Post event) {
		GuiScreen s = Mc.eventGui(event);
		if (s == null) return;
		if (s instanceof net.minecraft.client.gui.GuiIngameMenu && dev.theredstonee.zensaiclient.menus.LegacyMenus.linkBadgeX() >= 0) {
			drawHostingBadge(s.width, s.height, dev.theredstonee.zensaiclient.menus.LegacyMenus.linkBadgeX(),
					dev.theredstonee.zensaiclient.menus.LegacyMenus.linkBadgeY());
		}
		drawToasts(s.width, s.height);
		dev.theredstonee.zensaiclient.halloween.LegacyHalloween.overScreen(s);
		dev.theredstonee.zensaiclient.screenshot.LegacyScreenshots.afterScreen(s);
	}

	/** Abzeichen „Öffentlicher Link aktiv“: oben mittig (x &lt; 0) oder an fester Stelle (Pausemenü). */
	private static void drawHostingBadge(int width, int height, int x, int y) {
		try {
			if (!dev.theredstonee.zensaiclient.core.hosting.HostingOverlay.linkActive()) return;
			Gfx g = Gfx.of(width, height);
			dev.theredstonee.zensaiclient.ui.GfxCanvas c = dev.theredstonee.zensaiclient.ui.GfxCanvas.of(g, Mc.font());
			c.push();
			c.raise(420f);
			if (x < 0) dev.theredstonee.zensaiclient.core.hosting.HostingOverlay.renderHud(c, width, height);
			else dev.theredstonee.zensaiclient.core.hosting.HostingOverlay.renderAt(c, x, y);
			c.pop();
		} catch (RuntimeException ignored) {
			// darf nie stören
		}
	}

	private static void drawToasts(int width, int height) {
		try {
			if (!dev.theredstonee.zensaiclient.core.social.SocialOverlay.active()) return;
			Gfx g = Gfx.of(width, height);
			dev.theredstonee.zensaiclient.ui.GfxCanvas c = dev.theredstonee.zensaiclient.ui.GfxCanvas.of(g, Mc.font());
			c.push();
			c.raise(400f);
			dev.theredstonee.zensaiclient.core.social.SocialOverlay.render(c, width, height);
			c.pop();
		} catch (RuntimeException ignored) {
			// Benachrichtigungen dürfen das Spiel nie stören.
		}
	}

	/** Ersetzt den Vanilla-Titelbildschirm durch den Zensai-Startbildschirm (Modul "Startbildschirm"). */
	@SubscribeEvent
	public void onGuiOpen(GuiOpenEvent event) {
		GuiScreen screen = Mc.openedGui(event);
		if (screen == null || screen.getClass() != GuiMainMenu.class) return;
		if (vanillaTitleOnce) {
			vanillaTitleOnce = false;
			return;
		}
		if (modules.titleScreen.isEnabled()) Mc.setOpenedGui(event, new ZensaiTitleScreen());
	}

	/** Öffnet einmalig den Vanilla-Titelbildschirm. */
	public void openVanillaTitle() {
		vanillaTitleOnce = true;
		Mc.setScreen(new GuiMainMenu());
	}

	// --- Logik ---

	private void updateZoom(Minecraft mc) {
		boolean wanted = modules.zoom.isEnabled()
				&& (forceZoom || (ZensaiKeys.zoom.isKeyDown() && mc.currentScreen == null));
		// Kein Fernrohr vor 1.17; die filmische Kamera gilt auf Wunsch nur, solange gezoomt wird.
		zoom.frame(wanted, false, modules.zoomFactor.get(), modules.zoomSmooth.get(), System.nanoTime());
		boolean smooth = zoomCinematic.update(mc.gameSettings.smoothCamera, zoom.isActive() && modules.zoomCinematic.get());
		if (smooth != mc.gameSettings.smoothCamera) mc.gameSettings.smoothCamera = smooth;
	}

	private void restoreGamma(Minecraft mc) {
		if (!gammaSwapped) return;
		gammaSwapped = false;
		mc.gameSettings.gammaSetting = savedGamma;
	}

	/** Maus-Divisor während des Zooms (1 = unverändert). */
	public double mouseDivisor() {
		return zoom.mouseDivisor(modules.zoom.isEnabled() && modules.zoomSlowMouse.get());
	}

	/**
	 * Einmalige Umstellung alter Standard-Tasten: Zoom lag auf C, was ab Minecraft 1.12 mit
	 * "Schnellleiste speichern" kollidiert. Selbst belegte Tasten bleiben unangetastet.
	 */
	/** Redstone-Werkzeuge; ein Fehler darf nie das Spiel stören (höchstens einmal je Minute geloggt). */
	private void tickRedstone() {
		try {
			dev.theredstonee.zensaiclient.compat.RedstoneProbe.tick(redstone);
		} catch (RuntimeException e) {
			redstone.reset();
			long now = System.currentTimeMillis();
			if (now - redstoneErrorLogged > 60000) {
				redstoneErrorLogged = now;
				LOGGER.warn("Redstone-Werkzeuge: " + e);
			}
		}
	}

	private void migrateKeys(Minecraft mc) {
		if (!modules.keyDefaults.needsZoomKeyMigration() || mc.gameSettings == null) return;
		if (ZensaiKeys.migrateZoomKey()) {
			mc.gameSettings.saveOptions();
			LOGGER.info("Zoom-Taste von C auf V umgestellt (C ist ab 1.12 'Schnellleiste speichern')");
		}
		modules.keyDefaults.markMigrated();
		saveConfig();
	}

	/** Speichert die Einstellungen (Fehler nur loggen). */
	public void saveConfig() {
		if (config == null) return;
		try {
			config.saveLater(modules.registry);
		} catch (IOException e) {
			LOGGER.error("Config konnte nicht gespeichert werden: " + config.file(), e);
		}
	}

	// --- Zugriff ---

	public String version() {
		return version;
	}

	public ZensaiModules modules() {
		return modules;
	}

	public List<Module> menuModules() {
		return menuModules;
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

	public ZoomState zoom() {
		return zoom;
	}

	public PvpFeatures pvp() {
		return pvp;
	}

	public ChatFeatures chat() {
		return chat;
	}

	public dev.theredstonee.zensaiclient.core.redstone.RedstoneTools redstone() {
		return redstone;
	}

	public Waypoints waypoints() {
		return waypoints;
	}

	/** Tatsächlich benutztes senkrechtes Sichtfeld (Grad). */
	public double worldFov() {
		return worldFov;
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
