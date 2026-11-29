package dev.theredstonee.zensaiclient.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/**
 * Zugriff auf die Chat-Zeilen (Zusammenfassen gleicher Nachrichten, Kopieren per Strg+Klick).
 * Die drei Felder heißen von 1.14.4 bis 1.19.4 gleich, nur ihr Inhaltstyp ändert sich
 * (siehe {@link dev.theredstonee.zensaiclient.compat.ChatLines}).
 */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {
	@Accessor("allMessages")
	List<?> zensaiclient$allMessages();

	@Accessor("trimmedMessages")
	List<?> zensaiclient$trimmedMessages();

	@Accessor("chatScrollbarPos")
	int zensaiclient$chatScrollbarPos();
}
