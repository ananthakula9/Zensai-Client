package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.core.i18n.I18n;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.ZensaiKeys;
import dev.theredstonee.zensaiclient.compat.Keys;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.module.HudModule;
import dev.theredstonee.zensaiclient.core.module.Module;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.core.ui.Canvas;
import dev.theredstonee.zensaiclient.online.OnlineHooks;
import dev.theredstonee.zensaiclient.online.PlayerPreview;
import dev.theredstonee.zensaiclient.ui.GfxCanvas;
import dev.theredstonee.zensaiclient.core.ui.menu.HudItem;
import dev.theredstonee.zensaiclient.core.ui.menu.MenuAction;
import dev.theredstonee.zensaiclient.core.ui.menu.MenuHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Die Minecraft-Seite des Zensai-Menüs: Bildschirme öffnen, Geräusche, Tastennamen.
 * Alles Weitere steht versionsunabhängig in {@code core.ui.menu}.
 */
public final class ZensaiMenuHost implements MenuHost {
	private final Screen parent;

	public ZensaiMenuHost(Screen parent) {
		this.parent = parent;
	}

	public Screen parent() {
		return parent;
	}

	@Override
	public ZensaiModules modules() {
		return ZensaiClient.get().modules();
	}

	@Override
	public void playClick() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
	}

	@Override
	public void closeScreen() {
		Mc.setScreen(parent);
	}

	@Override
	public void openHudEditor() {
		Mc.setScreen(new HudEditorScreen(parent));
	}

	@Override
	public void openMenu() {
		Mc.setScreen(new ZensaiMenuScreen(parent));
	}

	@Override
	public void openPacks() {
		Mc.setScreen(new PackScreen(new ZensaiMenuScreen(parent)));
	}

	@Override
	public boolean hasPacks() {
		return true;
	}

	@Override
	public void openAccounts() {
		Mc.setScreen(AccountsScreen.create(new ZensaiMenuScreen(parent)));
	}

	@Override
	public boolean hasAccounts() {
		return AccountsScreen.available();
	}

	@Override
	public boolean hasIntro() {
		return true;
	}

	/** Einführung (Sprache, Leistung, Tasten, Modul-Pakete); „Schließen“ führt zum Bildschirm unter diesem Host. */
	@Override
	public void openIntro() {
		Mc.setScreen(new ZensaiUiScreen(I18n.tr("intro.title"), new dev.theredstonee.zensaiclient.core.intro.IntroUi(this)));
	}

	/** Alle Tastenbelegungen (Vanilla, Zensai, andere Mods) – für Konflikte in der Einführung. */
	@Override
	public List<dev.theredstonee.zensaiclient.core.intro.KeyBind> keyBindings() {
		List<dev.theredstonee.zensaiclient.core.intro.KeyBind> out = new ArrayList<>();
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.options == null) return out;
		for (net.minecraft.client.KeyMapping k : mc.options.keyMappings) {
			if (k == null) continue;
			out.add(new dev.theredstonee.zensaiclient.core.intro.KeyBind(k.getName(),
					net.minecraft.client.resources.language.I18n.get(k.getName()), k.getDefaultKey().getName(), ZensaiKeys.link(k)));
		}
		return out;
	}

	@Override
	public void openWardrobe() {
		Mc.setScreen(WardrobeScreen.create(new ZensaiMenuScreen(parent)));
	}

	@Override
	public boolean hasWardrobe() {
		return WardrobeScreen.available();
	}

	@Override
	public void openFriends() {
		Mc.setScreen(MenuScreens.friends(new ZensaiMenuScreen(parent)));
	}

	@Override
	public boolean hasFriends() {
		return MenuScreens.friendsAvailable();
	}

	@Override
	public void openClips() {
		Mc.setScreen(MenuScreens.clips(new ZensaiMenuScreen(parent)));
	}

	@Override
	public String clipboard() {
		try {
			return Mc.mc().keyboardHandler.getClipboard();
		} catch (RuntimeException e) {
			return null;
		}
	}

	@Override
	public void openMinigames() {
		Mc.setScreen(new ZensaiUiScreen(I18n.tr("minigames.title"), new dev.theredstonee.zensaiclient.core.minigames.MinigamesUi(new ZensaiMenuHost(new ZensaiMenuScreen(parent)))));
	}

	@Override
	public boolean hasMinigames() {
		return true;
	}

	@Override
	public boolean keyDown(String keyName) {
		return Keys.isDown(keyName);
	}

	@Override
	public boolean hasClips() {
		return true;
	}

	/** In diesen Versionen gibt es jedes Modul. */
	@Override
	public boolean supports(Module module) {
		//? if <1.15 {
		/*// 1.14 zeichnet den Umhang noch mit festen GL-Aufrufen – dort gibt es keine Umhang-Physik.
		if (module == modules().capePhysics) return false;
		*///?}
		// Farben brauchen eine OpenGL-Zeichenfläche (nicht mit dem Vulkan-Backend).
		if (!dev.theredstonee.zensaiclient.qol.QolHooks.supported(module)) return false;
		if (!dev.theredstonee.zensaiclient.comfort.ComfortHooks.supported(module)) return false;
		if (module == modules().colors) return dev.theredstonee.zensaiclient.render.ColorPass.supported();
		return true;
	}

	@Override
	public List<MenuAction> actions(Module module) {
		List<MenuAction> actions = new ArrayList<>();
		if (module == modules().crosshair) {
			actions.add(new MenuAction(I18n.tr("crosshairEditor.title"), "crosshair", new Runnable() {
				@Override
				public void run() {
					Mc.setScreen(new CrosshairEditorScreen(new ZensaiMenuScreen(parent)));
				}
			}));
		}
		if (module == modules().waypoints) {
			actions.add(new MenuAction(I18n.tr("menu.action.waypoints"), "compass", new Runnable() {
				@Override
				public void run() {
					Mc.setScreen(new WaypointListScreen(new ZensaiMenuScreen(parent)));
				}
			}));
		}
		if (module instanceof HudModule) {
			actions.add(new MenuAction(I18n.tr("menu.action.showInEditor"), "move", new Runnable() {
				@Override
				public void run() {
					openHudEditor();
				}
			}));
		}
		return actions.isEmpty() ? Collections.<MenuAction>emptyList() : actions;
	}

	@Override
	public void save() {
		ZensaiClient.get().saveConfig();
	}

	@Override
	public boolean shiftDown() {
		return Keys.isDown("key.keyboard.left.shift") || Keys.isDown("key.keyboard.right.shift");
	}

	@Override
	public String keyLabel(String keyName) {
		return Keys.display(keyName);
	}

	@Override
	public String keyNameOf(int rawKey) {
		return Keys.name(rawKey);
	}

	@Override
	public String menuKeyLabel() {
		return Mc.keyName(ZensaiKeys.menu);
	}

	@Override
	public String profileKeyLabel() {
		return ZensaiKeys.boundKey(ZensaiKeys.hudProfile) == Keys.UNBOUND ? "" : Mc.keyName(ZensaiKeys.hudProfile);
	}

	@Override
	public List<HudItem> hudItems() {
		return ZensaiClient.get().hud().editorItems();
	}

	@Override
	public boolean inWorld() {
		return Minecraft.getInstance().level != null;
	}

	// --- Spieler-Vorschau (Umhang-Physik) ---

	@Override
	public int playerPreviewState() {
		if (!PlayerPreview.supported() || !supports(modules().capePhysics)) return PREVIEW_UNSUPPORTED;
		return Minecraft.getInstance().player == null ? PREVIEW_NO_PLAYER : PREVIEW_OK;
	}

	@Override
	public boolean previewHasCape() {
		net.minecraft.client.player.AbstractClientPlayer player = Minecraft.getInstance().player;
		return player != null && OnlineHooks.hasCapeVisible(player);
	}

	@Override
	public boolean previewWalking() {
		return OnlineHooks.features() != null && OnlineHooks.features().physics().previewWalking();
	}

	@Override
	public void drawPlayerPreview(Canvas c, int x, int y, int w, int h, float yawDegrees) {
		if (OnlineHooks.features() != null) OnlineHooks.features().physics().preview();
		PlayerPreview.draw(GfxCanvas.current().gfx().raw(), x, y, w, h, yawDegrees);
	}
}
