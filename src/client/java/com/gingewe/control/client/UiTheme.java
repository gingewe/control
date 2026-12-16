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
	public final int input;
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
		this.backgroundTop = 0xFF0D0E10;
		this.backgroundBottom = 0xFF15171A;
		this.sidebar = 0xFF121316;
		this.panel = 0xFF181A1D;
		this.panelAlt = 0xFF202226;
		this.panelHover = 0xFF282B30;
		this.input = 0xFF121316;
		this.border = 0xFF292C31;
		this.borderStrong = 0xFF3A3E46;
		this.accent = this.palette.accent();
		this.accentDim = this.palette.accentDim();
		this.accentText = this.palette.accentText();
		this.text = 0xFFF2F3F5;
		this.muted = 0xFFA5A9B3;
		this.faint = 0xFF70747E;
		this.success = 0xFF56C596;
		this.warn = 0xFFE7B45C;
		this.danger = 0xFFE07078;
		this.button = 0xFF23262B;
		this.buttonHover = 0xFF2F333A;
	}

	public static UiTheme current() {
		ControlClient control = ControlClient.getOrNull();
		return new UiTheme(AccentPalette.fromKey(control == null ? AccentPalette.DEFAULT_KEY : control.config().accentColor));
	}
}
