package com.gingewe.control.inspector;

public enum ConflictKind {
	CONFIRMED("Confirmed overlap"),
	POTENTIAL("Potential overlap"),
	CONTEXT_SEPARATED("Context-separated");

	private final String label;

	ConflictKind(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}
}
