package com.gingewe.control.client;

import com.gingewe.control.theme.AccentPalette;

/** Palette derived from the user's accent choice. Built on demand and cached by the screen. */
public final class UiTheme {
	public final AccentPalette palette;
	public final int backgroundTop;
	public final int backgroundBottom;
	public final int sidebar;
	public final int panel;
	public final int panelAlt;
	public final int panelHover;
	public final int border;
	public final int borderStrong;
	public final int accent;
	public final int accentDim;
	public final int accentText;
	public final int text;
	public final int muted;
	public final int faint;
	public final int success;
	public final int warn;
	public final int danger;
	public final int button;
	public final int buttonHover;

	public UiTheme(AccentPalette palette) {
		this.palette = palette == null ? AccentPalette.BLUE : palette;
		this.backgroundTop = 0xFF090D14;
		this.backgroundBottom = 0xFF101826;
		this.sidebar = 0xFF0C121C;
		this.panel = 0xFF121B29;
		this.panelAlt = 0xFF1A2638;
		this.panelHover = 0xFF213047;
		this.border = 0xFF223149;
		this.borderStrong = 0xFF2F4160;
		this.accent = this.palette.accent();
		this.accentDim = this.palette.accentDim();
		this.accentText = this.palette.accentText();
		this.text = 0xFFE8EEF8;
		this.muted = 0xFF8E9BB1;
		this.faint = 0xFF5E6B80;
		this.success = 0xFF4CC38A;
		this.warn = 0xFFE6B450;
		this.danger = 0xFFE06C75;
		this.button = 0xFF223149;
		this.buttonHover = 0xFF2D3F5C;
	}

	public static UiTheme current() {
		ControlClient control = ControlClient.getOrNull();
		return new UiTheme(AccentPalette.fromKey(control == null ? AccentPalette.DEFAULT_KEY : control.config().accentColor));
	}
}
