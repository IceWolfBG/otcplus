package com.icewolf.otcplus.review;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class ManualInput extends Screen {
    ManualInput(Component title) { super(title); }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return scrollDirectory(x, y, vertical);
    }

    abstract boolean scrollDirectory(double x, double y, double delta);
}
