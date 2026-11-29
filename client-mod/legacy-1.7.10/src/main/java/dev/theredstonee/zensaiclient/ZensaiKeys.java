package dev.theredstonee.zensaiclient;

import cpw.mods.fml.client.registry.ClientRegistry;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/** Tastenbelegungen – erscheinen in den Steuerungs-Optionen unter "Zensai Client". */
public final class ZensaiKeys {
	public static final String CATEGORY = "key.categories.zensaiclient";

	public static KeyBinding menu;
	public static KeyBinding zoom;
	public static KeyBinding fullbright;
	/** Gamma durchschalten: aus → an → voll → aus (standardmäßig unbelegt). */
	public static KeyBinding gammaCycle;
	/** Wechselt das HUD-Profil (standardmäßig unbelegt). */
	public static KeyBinding hudProfile;
	/** Schaltet das Redstone-Signal-Overlay (F8 – F6/F7 sind in 1.7.10 die Stream-Tasten). */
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
		menu = register(new KeyBinding("key.zensaiclient.menu", Keyboard.KEY_RSHIFT, CATEGORY));
		// Zoom liegt in allen Zensai-Fassungen auf V: ab Minecraft 1.12 belegt Vanilla C mit
		// "Schnellleiste speichern" – in 1.7.10 wäre C zwar frei, die gleiche Taste ist aber weniger verwirrend.
		zoom = register(new KeyBinding("key.zensaiclient.zoom", Keyboard.KEY_V, CATEGORY));
		// Standardmäßig unbelegt – Fullbright lässt sich auch im Menü schalten.
		fullbright = register(new KeyBinding("key.zensaiclient.fullbright", Keyboard.KEY_NONE, CATEGORY));
		gammaCycle = register(new KeyBinding("key.zensaiclient.gammaCycle", Keyboard.KEY_NONE, CATEGORY));
		// Standardmäßig unbelegt – Profile lassen sich auch im Menü wechseln.
		hudProfile = register(new KeyBinding("key.zensaiclient.hudProfile", Keyboard.KEY_NONE, CATEGORY));
		redstoneOverlay = register(new KeyBinding("key.zensaiclient.redstoneOverlay", Keyboard.KEY_F8, CATEGORY));
		saveClip = register(new KeyBinding("key.zensaiclient.saveClip", Keyboard.KEY_F9, CATEGORY));
		toggleRecording = register(new KeyBinding("key.zensaiclient.toggleRecording", Keyboard.KEY_F10, CATEGORY));
		wardrobe = register(new KeyBinding("key.zensaiclient.wardrobe", Keyboard.KEY_NONE, CATEGORY));
		worldMap = register(new KeyBinding("key.zensaiclient.worldMap", Keyboard.KEY_M, CATEGORY));
		waypointList = register(new KeyBinding("Zensai Client Waypoints", Keyboard.KEY_N, CATEGORY));
		notes = register(new KeyBinding("key.zensaiclient.notes", Keyboard.KEY_NONE, CATEGORY));
	}

	/**
	 * Stellt den alten Zoom-Standard C auf V um – aber nur, wenn die Taste noch auf C liegt,
	 * also nie geändert wurde.
	 * @return true, wenn umgestellt wurde
	 */
	public static boolean migrateZoomKey() {
		if (zoom == null || zoom.getKeyCode() != Keyboard.KEY_C) return false;
		zoom.setKeyCode(Keyboard.KEY_V);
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
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
		if (mc == null || mc.gameSettings == null) return false;
		java.util.List<String> others = new java.util.ArrayList<String>();
		for (KeyBinding k : mc.gameSettings.keyBindings) {
			if (k != worldMap) others.add(Integer.toString(k.getKeyCode()));
		}
		if (!dev.theredstonee.zensaiclient.core.config.KeyDefaults.conflicts(Integer.toString(worldMap.getKeyCode()),
				Integer.toString(Keyboard.KEY_M), others)) return false;
		worldMap.setKeyCode(Keyboard.KEY_NONE);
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
	 * geschrieben wird die Belegung selbst (gespeichert in options.txt). Nur Tastatur-Tasten.
	 */
	public static dev.theredstonee.zensaiclient.core.module.KeySetting.Link link(final KeyBinding binding) {
		return new dev.theredstonee.zensaiclient.core.module.KeySetting.Link() {
			@Override
			public String get() {
				int code = binding.getKeyCode();
				return code <= 0 ? dev.theredstonee.zensaiclient.core.module.KeySetting.NONE
						: dev.theredstonee.zensaiclient.compat.Keys.name(code);
			}

			@Override
			public void set(String keyName) {
				binding.setKeyCode(dev.theredstonee.zensaiclient.compat.Keys.code(keyName));
				KeyBinding.resetKeyBindingArrayAndHash();
				net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
				if (mc != null && mc.gameSettings != null) mc.gameSettings.saveOptions();
			}
		};
	}
}
