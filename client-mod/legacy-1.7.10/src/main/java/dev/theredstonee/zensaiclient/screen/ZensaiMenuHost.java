package dev.theredstonee.zensaiclient.screen;

import dev.theredstonee.zensaiclient.core.i18n.I18n;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.ZensaiKeys;
import dev.theredstonee.zensaiclient.compat.Keys;
import dev.theredstonee.zensaiclient.core.module.HudModule;
import dev.theredstonee.zensaiclient.core.module.Module;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import dev.theredstonee.zensaiclient.core.ui.menu.HudItem;
import dev.theredstonee.zensaiclient.core.ui.menu.MenuAction;
import dev.theredstonee.zensaiclient.core.ui.menu.MenuHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Die Minecraft-Seite des Zensai-Menüs unter 1.7.10. Resourcepacks gibt es hier nicht;
 * Module, die diese Version nicht kennt, blendet {@link ZensaiClient#supported} aus.
 */
public final class ZensaiMenuHost implements MenuHost {
	private final GuiScreen parent;

	public ZensaiMenuHost(GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	public ZensaiModules modules() {
		return ZensaiClient.get().modules();
	}

	@Override
	public void playClick() {
		Minecraft.getMinecraft().getSoundHandler()
				.playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation("gui.button.press"), 1.0F));
	}

	@Override
	public void closeScreen() {
		Minecraft.getMinecraft().displayGuiScreen(parent);
	}

	@Override
	public void openHudEditor() {
		Minecraft.getMinecraft().displayGuiScreen(new HudEditorScreen(parent));
	}

	@Override
	public void openMenu() {
		Minecraft.getMinecraft().displayGuiScreen(new ZensaiMenuScreen(parent));
	}

	/** 1.7.10 hat keinen eigenen Resourcepack-Bildschirm im Zensai-Menü. */
	@Override
	public void openPacks() {
	}

	@Override
	public boolean hasPacks() {
		return false;
	}

	@Override
	public void openAccounts() {
		// closeScreen() eines Hosts zeigt dessen „parent“ – hier also den Kontobildschirm (zurück führt ins Menü).
		new ZensaiMenuHost(AccountsScreen.create(new ZensaiMenuScreen(parent))).closeScreen();
	}

	@Override
	public boolean hasAccounts() {
		return AccountsScreen.available();
	}

	@Override
	public void openWardrobe() {
		// closeScreen() eines Hosts zeigt dessen „parent“ – hier also die Garderobe (zurück führt ins Menü).
		new ZensaiMenuHost(WardrobeScreen.create(new ZensaiMenuScreen(parent))).closeScreen();
	}

	@Override
	public boolean hasWardrobe() {
		return WardrobeScreen.available();
	}

	@Override
	public void openClips() {
		new ZensaiMenuHost(MenuScreens.clips(new ZensaiMenuScreen(parent))).closeScreen();
	}

	@Override
	public void openMinigames() {
		Minecraft.getMinecraft().displayGuiScreen(new ZensaiUiScreen(new dev.theredstonee.zensaiclient.core.minigames.MinigamesUi(new ZensaiMenuHost(new ZensaiMenuScreen(parent)))));
	}

	@Override
	public boolean hasMinigames() {
		return true;
	}

	@Override
	public boolean keyDown(String keyName) {
		return Keys.isDown(keyName);
	}

	/** Diese Version hat kein Komfort-Paket, darum Fokus und Ton hier selbst. */
	@Override
	public boolean windowFocused() {
		return org.lwjgl.opengl.Display.isActive();
	}

	@Override
	public void playSound(dev.theredstonee.zensaiclient.core.qol.QolSound sound, float volume, float pitch) {
		String name = sound.old != null ? sound.old : dev.theredstonee.zensaiclient.core.qol.QolSound.PLING.old;
		Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.func_147674_a(new ResourceLocation(name), pitch));
	}

	@Override
	public boolean hasClips() {
		return true;
	}

	@Override
	public boolean supports(Module module) {
		return ZensaiClient.supported(module);
	}

	@Override
	public List<MenuAction> actions(Module module) {
		List<MenuAction> actions = new ArrayList<MenuAction>();
		if (module == modules().crosshair) {
			actions.add(new MenuAction(I18n.tr("crosshairEditor.title"), "crosshair", new Runnable() {
				@Override
				public void run() {
					Minecraft.getMinecraft().displayGuiScreen(new CrosshairEditorScreen(new ZensaiMenuScreen(parent)));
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
		return actions;
	}

	@Override
	public void save() {
		ZensaiClient.get().saveConfig();
	}

	@Override
	public boolean shiftDown() {
		return GuiScreen.isShiftKeyDown();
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
		return GameSettings.getKeyDisplayString(ZensaiKeys.menu.getKeyCode());
	}

	@Override
	public String profileKeyLabel() {
		int code = ZensaiKeys.hudProfile.getKeyCode();
		return code == Keys.UNBOUND ? "" : GameSettings.getKeyDisplayString(code);
	}

	@Override
	public List<HudItem> hudItems() {
		return ZensaiClient.get().hud().editorItems();
	}

	@Override
	public boolean inWorld() {
		return Minecraft.getMinecraft().theWorld != null;
	}
}
