package com.gingewe.control.inspector;

import java.util.List;

public record KeybindConflict(String boundKeyName, String boundKeyDisplay, List<KeybindEntry> entries, ConflictKind kind) {
	public KeybindConflict(String boundKeyName, String boundKeyDisplay, List<KeybindEntry> entries) {
		this(boundKeyName, boundKeyDisplay, entries, ConflictKind.CONFIRMED);
	}

	public KeybindConflict {
		entries = entries == null ? List.of() : List.copyOf(entries);
		kind = kind == null ? ConflictKind.CONFIRMED : kind;
	}
}
