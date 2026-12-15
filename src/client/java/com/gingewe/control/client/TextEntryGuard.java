package com.gingewe.control.client;

import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookSignScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;

import java.util.List;

/**
 * Conservative text-entry detection. Any screen with an editable text widget
 * is treated as private input, so Input Scope never traces it.
 */
public final class TextEntryGuard {
	private TextEntryGuard() {
	}

	public static boolean isTextEntry(Screen screen) {
		if (screen == null) {
			return false;
		}
		if (screen instanceof ChatScreen || screen instanceof InBedChatScreen
				|| screen instanceof AbstractSignEditScreen || screen instanceof BookEditScreen
				|| screen instanceof BookSignScreen) {
			return true;
		}
		if (screen.getFocused() instanceof EditBox || screen.getFocused() instanceof AbstractTextAreaWidget
				|| screen.getFocused() instanceof RecipeBookComponent<?>) {
			return true;
		}
		return containsInputWidget(screen.children(), 0);
	}

	private static boolean containsInputWidget(List<? extends GuiEventListener> children, int depth) {
		if (children == null || depth > 4) {
			return false;
		}
		for (GuiEventListener child : children) {
			if (child instanceof EditBox || child instanceof AbstractTextAreaWidget) {
				return true;
			}
			if (child instanceof ContainerEventHandler container) {
				if (containsInputWidget(container.children(), depth + 1)) {
					return true;
				}
			}
		}
		return false;
	}
}
