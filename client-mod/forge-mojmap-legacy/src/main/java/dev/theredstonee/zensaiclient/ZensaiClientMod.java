package dev.theredstonee.zensaiclient;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Forge-Einstieg. Reine Client-Mod: auf einem dedizierten Server passiert nichts
 * (und es werden keine Client-Klassen geladen).
 */
@Mod(ZensaiClient.MOD_ID)
public final class ZensaiClientMod {
	public ZensaiClientMod() {
		if (FMLEnvironment.dist == Dist.CLIENT) {
			ZensaiClient.init();
		}
	}
}
