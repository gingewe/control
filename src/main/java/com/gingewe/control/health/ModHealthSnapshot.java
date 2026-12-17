package com.gingewe.control.health;

import java.util.List;

/**
 * Resolved Fabric Loader mod metadata supplied by the client. Includes nested
 * jar mods, provided aliases and built-in modules. The scanner only reads this
 * snapshot; it never calls Fabric Loader itself in pure-Java tests.
 */
public record ModHealthSnapshot(List<ResolvedMod> mods) {
	public ModHealthSnapshot {
		mods = mods == null ? List.of() : List.copyOf(mods);
	}

	public static ModHealthSnapshot empty() {
		return new ModHealthSnapshot(List.of());
	}
}
