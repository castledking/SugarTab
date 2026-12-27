package com.terraformersmc.modmenu.api;

import net.minecraft.client.gui.screens.Screen;

/** Only for the compiler. */
public interface ConfigScreenFactory<S extends Screen> {
    S create(Screen parent);
}
