package com.gingewe.control.client;

import com.gingewe.control.inspector.KeybindEntry;
import com.mojang.blaze3d.platform.InputConstants;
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
			String origin = KeybindOriginResolver.resolve(mapping);
			entries.add(new KeybindEntry(name, category, categoryId, mapping.saveString(), display,
					mapping.getName(), origin));
		}
		return entries;
	}

	/** Changes one binding only. Other bindings are never edited or reset. */
	public static boolean rebind(Minecraft client, KeybindEntry entry, InputConstants.Key key) {
		if (client == null || client.options == null || entry == null || key == null || key.equals(InputConstants.UNKNOWN)) {
			return false;
		}
		KeyMapping target = findMapping(client, entry);
		if (target == null) {
			return false;
		}
		target.setKey(key);
		KeyMapping.resetMapping();
		client.options.save();
		return true;
	}

	private static KeyMapping findMapping(Minecraft client, KeybindEntry entry) {
		KeyMapping fallback = null;
		for (KeyMapping mapping : client.options.keyMappings) {
			boolean translationMatches = !entry.translationKey().isEmpty()
					&& entry.translationKey().equals(mapping.getName());
			boolean categoryMatches = mapping.getCategory().id().toString().equals(entry.categoryId());
			if (translationMatches && categoryMatches) {
				return mapping;
			}
			if (translationMatches && fallback == null) {
				fallback = mapping;
			}
			if (fallback == null && mapping.saveString().equals(entry.boundKeyName())
					&& mapping.getCategory().id().toString().equals(entry.categoryId())) {
				String name = Component.translatable(mapping.getName()).getString();
				if (name.equals(entry.name())) {
					fallback = mapping;
				}
			}
		}
		return fallback;
	}
}
