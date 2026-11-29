// Zensai (not from Amethyst/SDL): SDLInputConnection is package-private; the Zensai engine commits
// typed text (touch keyboard, overlay) through this bridge. Part of the Zensai Launcher (GPL-3.0-or-later).
package org.libsdl.app;

public final class ZensaiSdlText {
    private ZensaiSdlText() {}

    /** Text as SDL_EVENT_TEXT_INPUT (only delivered while the game has text input active). */
    public static void commit(String text) {
        SDLInputConnection.nativeCommitText(text, 1);
    }
}
