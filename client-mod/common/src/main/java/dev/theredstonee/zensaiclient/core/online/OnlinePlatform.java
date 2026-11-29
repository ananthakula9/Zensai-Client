package dev.theredstonee.zensaiclient.core.online;

/** Was {@link ZensaiOnline} vom Spiel wissen muss – je Loader/Version eine kleine Umsetzung. */
public interface OnlinePlatform {
	/** Konto des laufenden Spiels (null = unbekannt). */
	GameSession session();

	/** z. B. "1.21.1". */
	String minecraftVersion();

	/** "fabric", "forge" oder "neoforge". */
	String loader();

	/** Aktuelle Server-Adresse ("host[:port]"), null im Einzelspieler/Menü. */
	String serverAddress();

	/**
	 * Ist man gerade in einer Welt oder auf einem Server (nicht im Titelbildschirm)? Nur dann meldet der Zensai Client
	 * "in-game" – daran hängt das Live-Zensai-Abzeichen.
	 */
	boolean inWorld();

	/** Meldung ins Spiel-Log (nie mit Token). */
	void log(String message);
}
