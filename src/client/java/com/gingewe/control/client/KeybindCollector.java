package com.gingewe.control.client;

import com.gingewe.control.inspector.KeybindEntry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class KeybindCollector {
	private KeybindCollector() {
	}

	public static List<KeybindEntry> collect(Minecraft client) {
		List<KeybindEntry> entries = new ArrayList<>();
		if (client == null || client.options == null) {
			return entries;
		}
		for (KeyMapping mapping : client.options.keyMappings) {
			String name = Component.translatable(mapping.getName()).getString();
			String category = mapping.getCategory().label().getString();
			String categoryId = mapping.getCategory().id().toString();
			String display = mapping.getTranslatedKeyMessage().getString();
			entries.add(new KeybindEntry(name, category, categoryId, mapping.saveString(), display));
		}
		return entries;
	}
}
