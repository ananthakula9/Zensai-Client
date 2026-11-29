package dev.theredstonee.zensaiclient.hud;

import dev.theredstonee.zensaiclient.core.i18n.I18n;

import dev.theredstonee.zensaiclient.ZensaiClient;
import dev.theredstonee.zensaiclient.compat.Mc;
import dev.theredstonee.zensaiclient.core.format.HudFormat;
import dev.theredstonee.zensaiclient.core.input.ToggleStatus;
import dev.theredstonee.zensaiclient.core.module.HudModule;
import dev.theredstonee.zensaiclient.core.module.ZensaiModules;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.world.entity.player.Player;

import java.time.LocalTime;

/** Die einfachen Text-HUD-Module (Koordinaten, Uhrzeit, Speicher, Server, Packs, Toggle-Anzeige). */
public final class InfoHuds {
	private InfoHuds() {
	}

	/** Koordinaten, Blickrichtung und Biom. */
	public static final class Coords extends LinesHudElement {
		private final ZensaiModules modules;

		public Coords(HudModule module, ZensaiModules modules) {
			super(module);
			this.modules = modules;
		}

		@Override
		protected void build(boolean preview) {
			Player p = mc.player;
			if (p == null) {
				if (preview) line(HudFormat.coords(128, 64, -256));
				return;
			}
			line(HudFormat.coords(p.getX(), p.getY(), p.getZ()));
			if (modules.coordsDirection.get()) {
				float yaw = p.getYRot();
				line(I18n.tr("hud.coords.direction", HudFormat.directionName(yaw), HudFormat.direction(yaw)));
			}
			if (modules.coordsBiome.get() && mc.level != null) {
				line(I18n.tr("hud.coords.biome", Mc.biomeName(mc.level.getBiome(p.blockPosition()))));
			}
		}
	}

	/** Echte Uhrzeit. */
	public static final class Clock extends LinesHudElement {
		private final ZensaiModules modules;

		public Clock(HudModule module, ZensaiModules modules) {
			super(module);
			this.modules = modules;
		}

		@Override
		protected void build(boolean preview) {
			line(HudFormat.clock(LocalTime.now(), modules.clockSeconds.get(), modules.clockTwelveHour.get()));
		}
	}

	/** Belegter Arbeitsspeicher der JVM. */
	public static final class Memory extends LinesHudElement {
		public Memory(HudModule module) {
			super(module);
		}

		@Override
		protected void build(boolean preview) {
			Runtime rt = Runtime.getRuntime();
			line("RAM " + HudFormat.memory(rt.totalMemory() - rt.freeMemory(), rt.maxMemory()));
		}
	}

	/** Adresse des Servers (nicht im Einzelspieler; respektiert "Serveradresse ausblenden"). */
	public static final class Server extends LinesHudElement {
		public Server(HudModule module) {
			super(module);
		}

		@Override
		protected void build(boolean preview) {
			ServerData data = mc.getSingleplayerServer() == null ? mc.getCurrentServer() : null;
			if (data != null) {
				line(dev.theredstonee.zensaiclient.qol.QolHooks.maskAddress(mc.options.hideServerAddress ? data.name : data.ip));
			} else if (preview) {
				line("play.example.net");
			}
		}
	}

	/** Eingeschaltete Resourcepacks (ohne Pflicht-Packs wie "Standard"), höchste Priorität oben. */
	public static final class Packs extends LinesHudElement {
		public Packs(HudModule module) {
			super(module);
		}

		@Override
		protected void build(boolean preview) {
			java.util.List<Pack> selected = new java.util.ArrayList<>(mc.getResourcePackRepository().getSelectedPacks());
			java.util.Collections.reverse(selected);
			for (Pack pack : selected) {
				if (pack.isRequired() || pack.isFixedPosition() || dev.theredstonee.zensaiclient.compat.Mc.modPack(pack)) continue;
				line(pack.getTitle().getString());
			}
			if (preview && selected.stream().allMatch(pk -> pk.isRequired() || pk.isFixedPosition() || dev.theredstonee.zensaiclient.compat.Mc.modPack(pk))) {
				line(I18n.tr("hud.packs.none"));
			}
		}
	}

	/** Anzeige für Toggle-Sprint bzw. Toggle-Schleichen, solange umgeschaltet. */
	public static final class ToggleIndicator extends LinesHudElement {
		private final boolean sprint;

		/** Anzeige von Toggle-Sprint ({@code sprint}) bzw. Toggle-Schleichen, z. B. „[Sprinten (umgeschaltet)]“. */
		public ToggleIndicator(HudModule module, boolean sprint) {
			super(module);
			this.sprint = sprint;
		}

		@Override
		protected void build(boolean preview) {
			ToggleStatus status = ZensaiClient.get().pvp().toggles().status(sprint, preview);
			if (status != ToggleStatus.NONE) line(status.text());
		}
	}
}
