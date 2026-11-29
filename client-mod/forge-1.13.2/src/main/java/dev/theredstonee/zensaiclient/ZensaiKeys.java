package dev.theredstonee.zensaiclient;

import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import org.lwjgl.glfw.GLFW;

/** Tastenbelegungen – erscheinen in den Steuerungs-Optionen unter "Zensai Client". */
public final class ZensaiKeys {
	public static final String CATEGORY = "key.categories.zensaiclient";

	public static KeyBinding menu;
	public static KeyBinding zoom;
	public static KeyBinding fullbright;
	/** Gamma durchschalten: aus → an → voll → aus (standardmäßig unbelegt). */
	public static KeyBinding gammaCycle;
	/** Automatisch nachlegen an/aus (standardmäßig unbelegt). */
	public static KeyBinding autoRefill;
	/** Wechselt das HUD-Profil (standardmäßig unbelegt). */
	public static KeyBinding hudProfile;
	/** Schaltet das Redstone-Signal-Overlay (F6 – in keiner Vanilla-Version ab 1.9 belegt). */
	public static KeyBinding redstoneOverlay;
	/** Clip der letzten Sekunden speichern (F9 – in keiner Vanilla-Version belegt). */
	public static KeyBinding saveClip;
	/** Aufnahme starten/stoppen (F10 – in keiner Vanilla-Version belegt). */
	public static KeyBinding toggleRecording;
	/** Öffnet die Garderobe (standardmäßig unbelegt). */
	public static KeyBinding wardrobe;
	/** Öffnet die Weltkarte (M – in keiner Vanilla-Version belegt; bei Doppelbelegung einmalig freigegeben). */
	public static KeyBinding worldMap;
	public static KeyBinding waypointList;
	/** Öffnet die Notizen der aktuellen Welt im Zensai-Menü (standardmäßig unbelegt). */
	public static KeyBinding notes;

	private ZensaiKeys() {
	}

	static void register() {
		menu = register(new KeyBinding("key.zensaiclient.menu", GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY));
		// Zoom liegt auf V: Vanilla belegt C seit 1.12 mit "Schnellleiste speichern".
		zoom = register(new KeyBinding("key.zensaiclient.zoom", GLFW.GLFW_KEY_V, CATEGORY));
		// Standardmäßig unbelegt – Fullbright lässt sich auch im Menü schalten.
		fullbright = register(new KeyBinding("key.zensaiclient.fullbright", GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
		gammaCycle = register(new KeyBinding("key.zensaiclient.gammaCycle", GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
		autoRefill = register(new KeyBinding("key.zensaiclient.autoRefill", GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
		// Standardmäßig unbelegt – Profile lassen sich auch im Menü wechseln.
		hudProfile = register(new KeyBinding("key.zensaiclient.hudProfile", GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
		redstoneOverlay = register(new KeyBinding("key.zensaiclient.redstoneOverlay", GLFW.GLFW_KEY_F6, CATEGORY));
		saveClip = register(new KeyBinding("key.zensaiclient.saveClip", GLFW.GLFW_KEY_F9, CATEGORY));
		toggleRecording = register(new KeyBinding("key.zensaiclient.toggleRecording", GLFW.GLFW_KEY_F10, CATEGORY));
		wardrobe = register(new KeyBinding("key.zensaiclient.wardrobe", GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
		worldMap = register(new KeyBinding("key.zensaiclient.worldMap", GLFW.GLFW_KEY_M, CATEGORY));
		waypointList = register(new KeyBinding("Zensai Client Waypoints", GLFW.GLFW_KEY_N, CATEGORY));
		notes = register(new KeyBinding("key.zensaiclient.notes", GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
	}

	/**
	 * Stellt den alten Zoom-Standard C auf V um – aber nur, wenn die Taste noch auf C liegt,
	 * also nie geändert wurde.
	 * @return true, wenn umgestellt wurde
	 */
	public static boolean migrateZoomKey() {
		if (zoom == null || zoom.getKey().getKeyCode() != GLFW.GLFW_KEY_C) return false;
		zoom.bind(net.minecraft.client.util.InputMappings.Type.KEYSYM.getOrMakeInput(GLFW.GLFW_KEY_V));
		KeyBinding.resetKeyBindingArrayAndHash();
		return true;
	}

	/**
	 * Einmalig: liegt die Weltkarten-Taste noch auf M und nutzt eine andere Belegung (z. B. eine andere Karten-Mod)
	 * ebenfalls M, wird die Zensai-Taste freigegeben.
	 * @return true, wenn freigegeben wurde
	 */
	public static boolean resolveWorldMapConflict() {
		if (worldMap == null) return false;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc == null || mc.gameSettings == null) return false;
		java.util.List<String> others = new java.util.ArrayList<String>();
		for (KeyBinding k : mc.gameSettings.keyBindings) {
			if (k != worldMap) others.add(k.getKey().getTranslationKey());
		}
		if (!dev.theredstonee.zensaiclient.core.config.KeyDefaults.conflicts(worldMap.getKey().getTranslationKey(), "key.keyboard.m", others)) return false;
		worldMap.bind(net.minecraft.client.util.InputMappings.Type.KEYSYM.getOrMakeInput(GLFW.GLFW_KEY_UNKNOWN));
		KeyBinding.resetKeyBindingArrayAndHash();
		mc.gameSettings.saveOptions();
		return true;
	}

	private static KeyBinding register(KeyBinding key) {
		ClientRegistry.registerKeyBinding(key);
		return key;
	}

	/**
	 * Verbindung der Zoom-Einstellung (Zensai-Menü) mit der Vanilla-Tastenbelegung: gelesen und
	 * geschrieben wird die Belegung selbst (gespeichert in options.txt).
	 */
	public static dev.theredstonee.zensaiclient.core.module.KeySetting.Link link(final KeyBinding binding) {
		return new dev.theredstonee.zensaiclient.core.module.KeySetting.Link() {
			@Override
			public String get() {
				return binding.getKey().getTranslationKey();
			}

			@Override
			public void set(String keyName) {
				net.minecraft.client.util.InputMappings.Input input;
				try {
					input = net.minecraft.client.util.InputMappings.getInputByName(keyName);
				} catch (RuntimeException e) {
					input = net.minecraft.client.util.InputMappings.INPUT_INVALID;
				}
				binding.bind(input);
				KeyBinding.resetKeyBindingArrayAndHash();
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
				if (mc != null && mc.gameSettings != null) mc.gameSettings.saveOptions();
			}
		};
	}
}
