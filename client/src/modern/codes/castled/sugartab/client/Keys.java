package codes.castled.sugartab.client;

import codes.castled.sugartab.Chat;
import codes.castled.sugartab.SettingsView;
import com.mojang.blaze3d.platform.InputConstants;

/** The numbers of keys and buttons, which are other ones in each generation of the game. */
final class Keys {
    static final int LEFT_BUTTON = InputConstants.MOUSE_BUTTON_LEFT;

    private Keys() {
    }

    /** As old versions counted them, or 0 for those that nobody needs. */
    static int old(int key) {
        switch (key) {
            case InputConstants.KEY_ESCAPE: return Chat.ESCAPE;
            case InputConstants.KEY_TAB: return Chat.TAB;
            case InputConstants.KEY_UP: return Chat.UP;
            case InputConstants.KEY_DOWN: return Chat.DOWN;
            case InputConstants.KEY_RETURN:
            case InputConstants.KEY_NUMPADENTER: return SettingsView.ENTER;
            case InputConstants.KEY_BACKSPACE: return SettingsView.BACKSPACE;
            case InputConstants.KEY_SPACE: return SettingsView.SPACE;
            default: return 0;
        }
    }
}
