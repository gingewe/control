package com.gingewe.control.client;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;

public final class ScreenInspector {
	public static final int MAX_WIDGETS = 64;

	private ScreenInspector() {
	}

	public record WidgetInfo(String type, String label, int x, int y, int width, int height) {
	}

	public record ScreenInfo(String title, String simpleClassName, String fullClassName, String source, List<WidgetInfo> widgets) {
	}

	public static ScreenInfo inspect(Screen screen) {
		if (screen == null) {
			return null;
		}
		List<WidgetInfo> widgets = new ArrayList<>();
		collect(screen.children(), widgets, 0);
		return new ScreenInfo(
				screen.getTitle().getString(),
				screen.getClass().getSimpleName(),
				screen.getClass().getName(),
				ModSourceResolver.resolveSource(screen.getClass()),
				List.copyOf(widgets));
	}

	private static void collect(List<? extends GuiEventListener> children, List<WidgetInfo> out, int depth) {
		if (children == null || depth > 4 || out.size() >= MAX_WIDGETS) {
			return;
		}
		for (GuiEventListener child : children) {
			if (out.size() >= MAX_WIDGETS) {
				return;
			}
			if (child instanceof AbstractWidget widget) {
				out.add(new WidgetInfo(
						widget.getClass().getSimpleName(),
						widget.getMessage().getString(),
						widget.getX(),
						widget.getY(),
						widget.getWidth(),
						widget.getHeight()));
			}
			if (child instanceof ContainerEventHandler container) {
				collect(container.children(), out, depth + 1);
			}
		}
	}
}
