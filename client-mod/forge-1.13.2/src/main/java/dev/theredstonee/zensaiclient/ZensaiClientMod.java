package dev.theredstonee.zensaiclient;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;

/**
 * Forge-Einstieg (mods.toml: modId "zensaiclient"). Der Zensai Client ist ein reiner Client-Mod:
 * auf einem dedizierten Server passiert nichts (und keine Client-Klasse wird geladen).
 */
@Mod(ZensaiClient.MOD_ID)
public final class ZensaiClientMod {
	public ZensaiClientMod() {
		DistExecutor.runWhenOn(Dist.CLIENT, () -> ZensaiClient::bootstrap);
	}
}
