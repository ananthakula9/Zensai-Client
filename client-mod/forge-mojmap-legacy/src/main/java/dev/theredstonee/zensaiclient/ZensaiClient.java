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
import dev.theredstonee.zensaiclient.feature.ChatFeatures;
import dev.theredstonee.zensaiclient.feature.PvpFeatures;
import dev.theredstonee.zensaiclient.feature.Waypoints;
import dev.theredstonee.zensaiclient.hud.HudManager;
import dev.theredstonee.zensaiclient.screen.ZensaiMenuScreen;
import dev.theredstonee.zensaiclient.screen.ZensaiTitleScreen;
import dev.theredstonee.zensaiclient.screen.WaypointListScreen;
import dev.theredstonee.zensaiclient.ui.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
//? if >=1.19 {
/*import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
*///?} else {
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
//?}
//? if >=1.18 && <1.19 {
/*import net.minecraftforge.client.ConfigGuiHandler;
import net.minecraftforge.client.event.ScreenOpenEvent;
import net.minecraftforge.client.gui.ForgeIngameGui;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.network.NetworkConstants;
*///?} elif >=1.17 && <1.18 {
/*import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.gui.ForgeIngameGui;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fmlclient.ConfigGuiHandler;
import net.minecraftforge.fmllegacy.network.FMLNetworkConstants;
*///?} elif <1.17 {
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;
//?}
//? if <1.15 {
/*import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
*///?}

/**
 * Zensai Client für Forge 1.14.4–1.19.4 (nur Client). HUD, Fadenkreuz, Tick, Tasten und Titelbildschirm
 * laufen über Forge-Events; Zoom, Maus, Fullbright, Freelook und Treffer-Farbe über Mixins
 * (Forge liefert Mixin erst ab 1.15.2 mit – auf 1.14.4 gibt es Event-Ersatz, siehe {@link #legacyHooks}).
 */
public final class ZensaiClient {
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
	private final ConfigStore config;
	private final HudManager hud;
	private final PvpFeatures pvp = new PvpFeatures(modules);
	private final ChatFeatures chat = new ChatFeatures(modules);
	/** Redstone-Werkzeuge: Signalstärke, Takt-Messer, Signal-Overlay (Logik in core.redstone). */
	private final dev.theredstonee.zensaiclient.core.redstone.RedstoneTools redstone =
			new dev.theredstonee.zensaiclient.core.redstone.RedstoneTools(modules);
	private long redstoneErrorLogged;
	private final Waypoints waypoints;
	/** Tastendruck-Erkennung für die Modul-Tasten (Wegpunkte, Text-Hotkeys). */
	private final dev.theredstonee.zensaiclient.core.input.KeyPresses moduleKeys =
			new dev.theredstonee.zensaiclient.core.input.KeyPresses(dev.theredstonee.zensaiclient.compat.Keys::isDown);
	private final List<Module> visibleModules = new ArrayList<>();
	/** Einmalig den Vanilla-Titelbildschirm zulassen ("Klassisch" auf dem Zensai-Startbildschirm). */
	private boolean vanillaTitleOnce;
	/** Nur für den Autotest: Zoom ohne Tastendruck erzwingen. */
	private boolean forceZoom;
	/** Zuletzt benutztes Welt-Sichtfeld (für die Wegpunkt-Projektion), aus dem FOV-Hook. */
	private double worldFov = 70;
	/** Welt, zu der der Kartenspeicher der Minimap gehört (Wechsel → leeren). */
	private boolean hadLevel;

	public static ZensaiClient get() {
		return instance;
	}

	static void init() {
		instance = new ZensaiClient();
	}

	private ZensaiClient() {
		instance = this;
		// Farben des Launchers (config/zensaiclient/launcher-theme.json) – fehlt sie, gilt das Standard-Thema.
		dev.theredstonee.zensaiclient.core.ui.Theme.loadFrom(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
		dev.theredstonee.zensaiclient.core.i18n.I18n.init(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
		dev.theredstonee.zensaiclient.core.clips.Clips.init(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
		// Grafik-Modus „Schön“/„Max FPS“ (config/zensaiclient/fps-mode.json).
		dev.theredstonee.zensaiclient.core.perf.FpsConfigMode.init(net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get());
		config = new ConfigStore(FMLPaths.CONFIGDIR.get().resolve("zensaiclient.json"));
		ConfigStore.Status status = config.load(modules.registry);
		// Menü-Stil für Vanilla-Menüs (Pause, Serverliste, Laden, Optionen, Welten).
		dev.theredstonee.zensaiclient.core.menus.MenuStyle.install(modules);
		// Sozial-Benachrichtigungen (Toasts): Ton, Vollbild, Schnelltaste.
		dev.theredstonee.zensaiclient.social.SocialHooks.install(modules);
		// Zoom-/Freelook-Taste sind Vanilla-Belegungen – im Zensai-Menü ändern sie dieselbe Belegung.
		modules.zoomKey.link(ZensaiKeys.link(() -> ZensaiKeys.zoom));
		modules.freelookKey.link(ZensaiKeys.link(() -> ZensaiKeys.freelook));
		modules.worldMapKey.link(ZensaiKeys.link(() -> ZensaiKeys.worldMap));
		modules.notes.openKey.link(ZensaiKeys.link(() -> ZensaiKeys.notes));
		modules.cinematic.addKey.link(ZensaiKeys.link(() -> ZensaiKeys.cinematicAdd));
		modules.cinematic.playKey.link(ZensaiKeys.link(() -> ZensaiKeys.cinematicPlay));
		modules.cinematic.removeKey.link(ZensaiKeys.link(() -> ZensaiKeys.cinematicRemove));
		modules.cinematic.clearKey.link(ZensaiKeys.link(() -> ZensaiKeys.cinematicClear));
		modules.cinematic.freecamKey.link(ZensaiKeys.link(() -> ZensaiKeys.cinematicFreecam));
		// Kamera-Fahrten (config/zensaiclient-cinematic.json).
		dev.theredstonee.zensaiclient.cinematic.CinematicHooks.init(modules, FMLPaths.CONFIGDIR.get());
		// Karten (Minimap + Weltkarte): Kartenspeicher unter config/zensaiclient/maps.
		// Komfort-/PvP-Paket (Erwähnungen, Filter, Auto-Reconnect, Warnungen, Zähler, Streamer-Modus …).
		dev.theredstonee.zensaiclient.qol.QolHooks.init(modules);
		// Komfort-Paket 2: Tooltips, Server-Profile, Panorama.
		dev.theredstonee.zensaiclient.comfort.ComfortHooks.init(modules);
		// Screenshot-Werkzeuge: Vorschau nach F2, Chat-Aktionen, Bild-Editor, Essential-Vorschau ersetzen.
		dev.theredstonee.zensaiclient.screenshot.ScreenshotHooks.install(modules);
		dev.theredstonee.zensaiclient.core.map.MapEngine.init(modules, FMLPaths.CONFIGDIR.get());
		// Notizen je Welt (config/zensaiclient/notes): Seite im Zensai-Menü, Taste, angeheftete Notiz im HUD.
		dev.theredstonee.zensaiclient.core.notes.Notes.init(modules, FMLPaths.CONFIGDIR.get(), message -> LOGGER.info(message));
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			if (dev.theredstonee.zensaiclient.core.map.MapEngine.get() != null) dev.theredstonee.zensaiclient.core.map.MapEngine.get().shutdown();
			if (dev.theredstonee.zensaiclient.core.notes.Notes.get() != null) dev.theredstonee.zensaiclient.core.notes.Notes.get().save();
		}, "Zensai Client map save"));
		if (status == ConfigStore.Status.RECOVERED) {
			LOGGER.warn("Config war beschädigt – Standardwerte geladen, Sicherung: {}", config.brokenFile());
		}
		waypoints = new Waypoints(modules, FMLPaths.CONFIGDIR.get().resolve("zensaiclient-waypoints.json"));
		dev.theredstonee.zensaiclient.feature.AutoRefillHooks.init(modules);
		hud = new HudManager(modules);
		for (Module m : modules.registry.all()) {
			// Ohne Mixin (Forge 1.14.4) fehlen alle Module, die einen Mixin-Hook brauchen.
			if (!PvpFeatures.mixinFeatures() && (m == modules.freelook || m == modules.hitColor
					|| m == modules.reach || m == modules.combo || m == modules.chat || m == modules.autoGg
					|| m == modules.noHurtCam || m == modules.lowFire || m == modules.blockOutline || m == modules.shieldPosition
					|| m == modules.capePhysics || m == modules.emotes || m == modules.colors
					|| m == modules.entityCulling || m == modules.particles || m == modules.worldDetails
					|| m == modules.menuStyle || m == modules.netOptimize || m == modules.lowLatency
					|| m == modules.cinematic.cinematic)) {
				continue;
			}
			visibleModules.add(m);
		}

		IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
		IEventBus bus = MinecraftForge.EVENT_BUS;
		//? if >=1.19 {
		/*modBus.addListener((RegisterKeyMappingsEvent e) -> ZensaiKeys.register(e));
		bus.addListener((RenderGuiEvent.Post e) -> hud.render(Gfx.of(e.getPoseStack())));
		bus.addListener((RenderGuiOverlayEvent.Pre e) -> {
			if (e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id()) && hud.crosshair().replacesVanilla()) e.setCanceled(true);
		});
		bus.addListener((ScreenEvent.Opening e) -> e.setNewScreen(replaceScreen(e.getNewScreen())));
		*///?} else {
		modBus.addListener((FMLClientSetupEvent e) -> ZensaiKeys.register());
		bus.addListener((RenderGameOverlayEvent.Post e) -> {
			//? if >=1.16 {
			if (e.getType() == RenderGameOverlayEvent.ElementType.ALL) hud.render(Gfx.of(e.getMatrixStack()));
			//?} else
			/*if (e.getType() == RenderGameOverlayEvent.ElementType.ALL) hud.render(Gfx.of());*/
		});
		//?}
		//? if >=1.17 && <1.19 {
		/*bus.addListener((RenderGameOverlayEvent.PreLayer e) -> {
			if (e.getOverlay() == ForgeIngameGui.CROSSHAIR_ELEMENT && hud.crosshair().replacesVanilla()) e.setCanceled(true);
		});
		*///?} elif <1.17 {
		bus.addListener((RenderGameOverlayEvent.Pre e) -> {
			if (e.getType() == RenderGameOverlayEvent.ElementType.CROSSHAIRS && hud.crosshair().replacesVanilla()) e.setCanceled(true);
		});
		//?}
		//? if >=1.18 && <1.19 {
		/*bus.addListener((ScreenOpenEvent e) -> e.setScreen(replaceScreen(e.getScreen())));
		*///?} elif <1.18 {
		bus.addListener((GuiOpenEvent e) -> e.setGui(replaceScreen(e.getGui())));
		//?}
		// Sozial-Toasts über jedem Bildschirm, auch Vanilla-Menüs (bis 1.19.3; ab 1.19.4 zeichnet sie MenuScreenMixin).
		//? if >=1.19 {
		/*bus.addListener((ScreenEvent.Render.Post e) -> {
			if (dev.theredstonee.zensaiclient.social.SocialHooks.afterScreenPending()) dev.theredstonee.zensaiclient.social.SocialHooks.afterScreen(Gfx.of(e.getPoseStack()));
		});
		*///?} elif >=1.18 {
		/*bus.addListener((net.minecraftforge.client.event.ScreenEvent.DrawScreenEvent.Post e) -> {
			if (dev.theredstonee.zensaiclient.social.SocialHooks.afterScreenPending()) dev.theredstonee.zensaiclient.social.SocialHooks.afterScreen(Gfx.of(e.getPoseStack()));
		});
		*///?} elif >=1.16 {
		bus.addListener((net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Post e) -> {
			if (dev.theredstonee.zensaiclient.social.SocialHooks.afterScreenPending()) dev.theredstonee.zensaiclient.social.SocialHooks.afterScreen(Gfx.of(e.getMatrixStack()));
		});
		//?} else {
		/*bus.addListener((net.minecraftforge.client.event.GuiScreenEvent.DrawScreenEvent.Post e) -> {
			if (dev.theredstonee.zensaiclient.social.SocialHooks.afterScreenPending()) dev.theredstonee.zensaiclient.social.SocialHooks.afterScreen(Gfx.of());
		});
		*///?}

		bus.addListener((TickEvent.ClientTickEvent e) -> {
			// Vor der Spieler-Bewegung: Toggle-Tasten, Freelook, Treffer-Farbe; danach Menü-Tasten.
			if (e.phase == TickEvent.Phase.START) {
				pvp.tick(Minecraft.getInstance());
				// Kamera-Fahrten (Kamera-Hook nur mit Mixin, also nicht auf Forge 1.14.4).
				if (PvpFeatures.mixinFeatures()) dev.theredstonee.zensaiclient.cinematic.CinematicHooks.tick(Minecraft.getInstance());
			} else {
				onTick(Minecraft.getInstance());
			}
		});
		//? if <1.15
		/*legacyHooks(bus);*/

		// "Config" in der Mod-Liste öffnet das Zensai-Menü; reine Client-Mod → Server-Versionsabgleich egal.
		ModLoadingContext ctx = ModLoadingContext.get();
		//? if >=1.19 {
		/*ctx.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
				() -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> new ZensaiMenuScreen(parent)));
		*///?} elif >=1.17 {
		/*ctx.registerExtensionPoint(ConfigGuiHandler.ConfigGuiFactory.class,
				() -> new ConfigGuiHandler.ConfigGuiFactory((mc, parent) -> new ZensaiMenuScreen(parent)));
		*///?} else
		ctx.registerExtensionPoint(ExtensionPoint.CONFIGGUIFACTORY, () -> (mc, parent) -> new ZensaiMenuScreen(parent));
		//? if >=1.18 && <1.19 {
		/*ctx.registerExtensionPoint(IExtensionPoint.DisplayTest.class,
				() -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (remote, network) -> true));
		*///?} elif >=1.17 && <1.18 {
		/*ctx.registerExtensionPoint(IExtensionPoint.DisplayTest.class,
				() -> new IExtensionPoint.DisplayTest(() -> FMLNetworkConstants.IGNORESERVERONLY, (remote, network) -> true));
		*///?} elif <1.17 {
		ctx.registerExtensionPoint(ExtensionPoint.DISPLAYTEST,
				() -> Pair.of(() -> FMLNetworkConstants.IGNORESERVERONLY, (remote, network) -> true));
		//?}
		// Zensai API (Abzeichen, Zensai-Umhänge, Presence) + Umhang-Physik; nichts davon blockiert den Start.
		dev.theredstonee.zensaiclient.online.OnlineHooks.init(FMLPaths.CONFIGDIR.get(), modules, Mc.modVersion(MOD_ID),
				Mc.modVersion("minecraft"), "forge", message -> LOGGER.info(message));
		// Konten: Wechsel ohne Neustart (mit Zensai Launcher dessen Konten, sonst eigene Anmeldung je Instanz).
		dev.theredstonee.zensaiclient.core.account.AccountManager.init(new dev.theredstonee.zensaiclient.online.SessionSwap(
				FMLPaths.CONFIGDIR.get(), "Zensai-Client/" + Mc.modVersion(MOD_ID) + " (Minecraft " + Mc.modVersion("minecraft") + "; forge)", message -> LOGGER.info(message)));
		// Bug melden (Zensai-Menü): Mod-Liste, Log und Screenshots aus dem Spielordner, Senden über die Zensai API.
		dev.theredstonee.zensaiclient.core.bugreport.BugReports.init(FMLPaths.CONFIGDIR.get(), Mc.modVersion(MOD_ID), Mc.modVersion("minecraft"), "forge");
		// Leistung (Dynamische FPS, Culling, Partikel, Welt-Details, FPS-Boost); Leistungs-Mods übernehmen ihre Teile.
		// Forge 1.14.4 hat kein Mixin – dort nur Dynamische FPS (Bild-Event in legacyHooks).
		dev.theredstonee.zensaiclient.perf.PerfHooks.init(modules, id -> net.minecraftforge.fml.ModList.get().isLoaded(id),
				dev.theredstonee.zensaiclient.core.perf.PerfCompat.FORGE, Mc.modVersion("minecraft"), message -> LOGGER.info(message),
				//? if >=1.15 {
				true);
				//?} else
				/*false);*/
		// Netzwerk-Optimierung + Ping-Messung (Handler an der Client-Verbindung, siehe core.net).
		dev.theredstonee.zensaiclient.net.NetHooks.init(modules, message -> LOGGER.info(message));
		// Zensai Server Rules: Server sperrt/erzwingt Module (Kanäle zensaiclient:rules/hello, Logik in core.serverrules).
		dev.theredstonee.zensaiclient.net.ServerRulesNet.init(modules, Mc.modVersion(MOD_ID), Mc.modVersion("minecraft"),
				message -> LOGGER.info(message));
		AutoTest.installIfRequested();

		LOGGER.info("Zensai Client {} initialisiert (Forge {}) – {} Module, Config {} ({})",
				Mc.modVersion(MOD_ID), Mc.modVersion("forge"), visibleModules.size(), status, config.file());
	}

	//? if <1.15 {
	/*private boolean handRendering;
	private double savedGamma = Double.NaN;

	/^*
	 * Forge 1.14.4 liefert noch kein Mixin mit – dort übernehmen Events die Mixin-Hooks:
	 * Zoom über das FOV-Event (die Hand wird nach RenderWorldLastEvent gezeichnet und nicht gezoomt),
	 * CPS/Mausrad über InputEvent, Fullbright über Gamma nur zwischen Frame-Beginn und Lightmap-Update.
	 * Langsamere Maus, Freelook und Treffer-Farbe gibt es hier nicht.
	 ^/
	private void legacyHooks(IEventBus bus) {
		bus.addListener((EntityViewRenderEvent.FOVModifier e) -> {
			dev.theredstonee.zensaiclient.dev.HookStats.fov++;
			restoreGamma();
			if (handRendering) return;
			double factor = updateZoom();
			if (factor != 1.0) e.setFOV(e.getFOV() / factor);
			// Sichtfeld der Welt merken – daraus rechnet die Wegpunkt-Anzeige ihre Positionen.
			setWorldFov(e.getFOV());
		});
		bus.addListener((RenderWorldLastEvent e) -> handRendering = true);
		bus.addListener((TickEvent.RenderTickEvent e) -> {
			if (e.phase == TickEvent.Phase.START) {
				dev.theredstonee.zensaiclient.perf.PerfHooks.beforeFrame();
				handRendering = false;
				if (fullbright() && Mc.mc().level != null && !(Mc.screen() instanceof net.minecraft.client.gui.screens.VideoSettingsScreen)) {
					savedGamma = Mc.gamma();
					Mc.setGamma(16.0);
					dev.theredstonee.zensaiclient.dev.HookStats.lightmap++;
				}
			} else {
				restoreGamma();
			}
		});
		bus.addListener((InputEvent.MouseInputEvent e) -> {
			dev.theredstonee.zensaiclient.dev.HookStats.press++;
			if (e.getAction() == GLFW.GLFW_PRESS) onMouseClick(e.getButton());
		});
		bus.addListener((InputEvent.MouseScrollEvent e) -> {
			dev.theredstonee.zensaiclient.dev.HookStats.scroll++;
			if (e.getScrollDelta() != 0 && onScroll(e.getScrollDelta())) e.setCanceled(true);
		});
	}

	private void restoreGamma() {
		if (!Double.isNaN(savedGamma)) {
			Mc.setGamma(savedGamma);
			savedGamma = Double.NaN;
		}
	}
	*///?}

	/** Ersetzt den Vanilla-Titelbildschirm durch den Zensai-Startbildschirm, solange das Modul an ist. */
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

	/** Meldungen der Clips in der Aktionsleiste. */
	private static final dev.theredstonee.zensaiclient.core.clips.Clips.ActionBar CLIP_MESSAGES = new dev.theredstonee.zensaiclient.core.clips.Clips.ActionBar() {
		@Override
		public void show(String text) {
			Mc.actionBar(text);
		}

		@Override
		public String keyLabel(boolean record) {
			return Mc.keyName(record ? ZensaiKeys.toggleRecording : ZensaiKeys.saveClip);
		}
	};

	private void onTick(Minecraft mc) {
		migrateKeys(mc);
		dev.theredstonee.zensaiclient.menus.KeySearchUi.poll();
		// Touch-Modus (mobile Engine): feste Overlay-Tasten + Bildschirmtastatur; sonst nichts.
		dev.theredstonee.zensaiclient.touch.TouchHooks.tick();
		while (ZensaiKeys.hudProfile.consumeClick()) {
			String name = modules.profiles.cycle();
			Mc.actionBar(I18n.tr("toast.hudProfile", name));
			saveConfig();
		}
		while (ZensaiKeys.menu.consumeClick()) {
			if (Mc.screen() == null) Mc.setScreen(new ZensaiMenuScreen(null));
		}
		while (ZensaiKeys.redstoneOverlay.consumeClick()) {
			modules.redstoneOverlay.toggle();
			Mc.actionBar(I18n.tr("toast.redstoneOverlay", modules.redstoneOverlay.isEnabled() ? I18n.tr("common.enabled") : I18n.tr("common.disabled")));
			saveConfig();
		}
		// Clips & Aufnahme: aufgenommen wird im Launcher, hier nur die Tasten melden.
		while (ZensaiKeys.saveClip.consumeClick()) dev.theredstonee.zensaiclient.core.clips.Clips.get().saveClip();
		while (ZensaiKeys.toggleRecording.consumeClick()) dev.theredstonee.zensaiclient.core.clips.Clips.get().toggleRecording();
		dev.theredstonee.zensaiclient.core.clips.Clips.get().tick(modules.clips.isEnabled(), CLIP_MESSAGES);
		while (ZensaiKeys.fullbright.consumeClick()) {
			Mc.actionBar(modules.toggleGamma());
			saveConfig();
		}
		while (ZensaiKeys.gammaCycle.consumeClick()) {
			Mc.actionBar(modules.cycleGamma());
			saveConfig();
		}
		while (ZensaiKeys.autoRefill.consumeClick()) {
			modules.autoRefill.toggle();
			Mc.actionBar(I18n.tr("toast.autoRefill", modules.autoRefill.isEnabled() ? I18n.tr("common.enabled") : I18n.tr("common.disabled")));
			saveConfig();
		}
		// Emote-Rad: Taste halten öffnet es, Loslassen (im Rad abgefragt) spielt das gezeigte Emote.
		while (ZensaiKeys.emoteWheel.consumeClick()) {
			if (Mc.screen() == null && mc.player != null && visibleModules.contains(modules.emotes)
					&& dev.theredstonee.zensaiclient.online.EmoteHooks.enabled()) {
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
		if (ZensaiKeys.social != null) {
			while (ZensaiKeys.social.consumeClick()) dev.theredstonee.zensaiclient.social.SocialHooks.onSocialKey();
		}
		if (ZensaiKeys.quickReply != null) {
			while (ZensaiKeys.quickReply.consumeClick()) dev.theredstonee.zensaiclient.social.SocialHooks.onQuickReplyKey();
		}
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
		// Welt verlassen/betreten: Kartenspeicher der Minimap leeren.
		boolean hasLevel = mc.level != null;
		if (hasLevel != hadLevel) {
			hud.onWorldChange();
			hadLevel = hasLevel;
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
	 * "Hotbar speichern" kollidiert. Selbst belegte Tasten bleiben unangetastet.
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
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			leftClicks.record(now);
			// Angreifen/Abbauen beendet das eigene Emote (wie Bewegung).
			dev.theredstonee.zensaiclient.online.EmoteHooks.onAttack();
		}
		if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) rightClicks.record(now);
	}

	/** Pro Frame aus getFov: aktualisiert den Zoom und liefert den FOV-Divisor. */
	public double updateZoom() {
		// Das Fernrohr hat Vorrang; die filmische Kamera gilt auf Wunsch nur, solange gezoomt wird.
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

	/** Maus-Divisor während des Zooms (1 = unverändert). */
	public double mouseDivisor() {
		return zoom.mouseDivisor(modules.zoomSlowMouse.get());
	}

	public boolean fullbright() {
		return modules.fullbright.isEnabled();
	}

	/** Gamma für die Lightmap (vorhanden = benutzen, leer = Vanilla); von der Lightmap je Frame gelesen. */
	public java.util.OptionalDouble gammaOverride() {
		return modules.gammaOverride();
	}

	// --- Zugriff ---

	public ZensaiModules modules() {
		return modules;
	}

	/** Module, die es auf dieser Version gibt (Menü-Reihenfolge). */
	public List<Module> visibleModules() {
		return visibleModules;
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

	public ChatFeatures chat() {
		return chat;
	}

	public dev.theredstonee.zensaiclient.core.redstone.RedstoneTools redstone() {
		return redstone;
	}

	public Waypoints waypoints() {
		return waypoints;
	}

	/** Zuletzt gezeichnetes Sichtfeld der Welt (Grad) – Grundlage der Wegpunkt-Projektion. */
	public double worldFov() {
		return worldFov;
	}

	/** Aus dem FOV-Hook: das tatsächlich benutzte Sichtfeld merken. */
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
