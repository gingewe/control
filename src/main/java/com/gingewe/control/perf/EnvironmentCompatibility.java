package com.gingewe.control.perf;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Conservative environment notes from loaded mod ids only. These are warnings
 * about known renderer combinations, not automatic fixes or compatibility claims.
 */
public final class EnvironmentCompatibility {
	private EnvironmentCompatibility() {
	}

	public static List<String> notes(Set<String> modIds) {
		if (modIds == null || modIds.isEmpty()) {
			return List.of();
		}
		List<String> notes = new ArrayList<>();
		boolean vulkan = modIds.contains("vulkanmod");
		boolean sodium = modIds.contains("sodium");
		boolean iris = modIds.contains("iris");
		boolean polydium = modIds.contains("polydium");
		boolean immediatelyFast = modIds.contains("immediatelyfast");
		if (vulkan && (sodium || iris)) {
			notes.add("VulkanMod and Sodium/Iris are loaded together; official documentation lists those renderers as incompatible with VulkanMod.");
		}
		if (vulkan && polydium) {
			notes.add("VulkanMod and Polydium are both loaded; Polydium declares a conflict with VulkanMod, and startup with this pair failed in an isolated harness.");
		}
		if (vulkan && immediatelyFast) {
			notes.add("VulkanMod and ImmediatelyFast are both loaded; compatibility depends on the exact versions.");
		}
		if (vulkan && !sodium && !iris) {
			notes.add("VulkanMod renderer detected; Control startup with VulkanMod 0.6.8+1.21.11 was verified in an isolated harness, but interactive UI rendering is not verified.");
		}
		if (sodium && iris) {
			notes.add("Sodium and Iris are both present; Control does not verify their version pairing.");
		}
		return List.copyOf(notes);
	}
}
