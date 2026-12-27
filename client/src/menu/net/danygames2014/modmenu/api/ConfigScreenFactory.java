package net.danygames2014.modmenu.api;

import net.minecraft.client.gui.screen.Screen;

/** Only for the compiler. */
public interface ConfigScreenFactory<S extends Screen> {
    S create(Screen parent);
}
