package com.gingewe.control.perf;

import java.util.List;

/**
 * Known client or loader performance mods reported by the environment page and
 * local diagnostic export. Pure data so it can be unit-tested without Minecraft.
 */
public final class OptimizationModCatalog {
	public record Entry(String id, String name) {
	}

	private static final List<Entry> KNOWN = List.of(
			new Entry("sodium", "Sodium"),
			new Entry("sodium-extra", "Sodium Extra"),
			new Entry("lithium", "Lithium"),
			new Entry("immediatelyfast", "ImmediatelyFast"),
			new Entry("ferritecore", "FerriteCore"),
			new Entry("modernfix", "ModernFix"),
			new Entry("c2me", "C2ME"),
			new Entry("entityculling", "EntityCulling"),
			new Entry("moreculling", "MoreCulling"),
			new Entry("scalablelux", "ScalableLux"),
			new Entry("noisium", "Noisium"),
			new Entry("vmp-fabric", "Very Many Players"),
			new Entry("krypton", "Krypton"),
			new Entry("lazydfu", "LazyDFU"),
			new Entry("memoryleakfix", "MemoryLeakFix"),
			new Entry("debugify", "Debugify"),
			new Entry("polydium", "Polydium")
	);

	private OptimizationModCatalog() {
	}

	public static List<Entry> known() {
		return KNOWN;
	}
}
