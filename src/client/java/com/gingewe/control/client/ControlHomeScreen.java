package com.gingewe.control.client;

import com.gingewe.control.actions.ActionSpec;
import com.gingewe.control.actions.QuickActionRegistry;
import com.gingewe.control.config.ControlConfig;
import com.gingewe.control.inspector.KeybindConflict;
import com.gingewe.control.inspector.KeybindEntry;
import com.gingewe.control.inspector.KeybindInspector;
import com.gingewe.control.module.ControlModule;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Control Home: native Minecraft-rendered interface with sidebar navigation,
 * searchable modules, Inspector, Quick Actions palette, hotkey settings and About.
 */
public final class ControlHomeScreen extends Screen {
	private static final int KEY_ENTER = 257;
	private static final int KEY_TAB = 258;
	private static final int KEY_BACKSPACE = 259;

	private record Hit(int x, int y, int w, int h, Runnable action) {
	}

	private record PaletteResult(String title, String category, String description, Runnable action, boolean infoOnly) {
	}

	private final Screen previousScreen;
	private ControlPage page;
	private final Map<ControlPage, String> queries = new EnumMap<>(ControlPage.class);
	private final List<Hit> hits = new ArrayList<>();

	private EditBox searchBox;
	private boolean updatingSearch;
	private boolean searchVisible;
	private HotkeyKind rebindTarget;

	private int selectedIndex;
	private int scrollOffset;
	private int visibleListRows = 8;

	private ScreenInspector.ScreenInfo screenInfo;
	private List<KeybindEntry> allKeybinds = List.of();
	private List<KeybindConflict> conflicts = List.of();
	private Set<String> conflictingKeys = Set.of();
	private List<ControlModule> visibleModules = List.of();
	private List<KeybindEntry> visibleKeybinds = List.of();
	private List<PaletteResult> paletteResults = List.of();
	private List<ModMenuIntegration.ConfigurableMod> configurableMods = List.of();

	public ControlHomeScreen(Screen previousScreen, ControlPage page) {
		super(Component.literal("Control"));
		this.previousScreen = previousScreen;
		this.page = page == null ? ControlPage.MODULES : page;
	}

	public Screen previousScreen() {
		return previousScreen;
	}

	@Override
	protected void init() {
		int sidebarW = sidebarWidth();
		int contentX = margin() + sidebarW + 10;
		int contentW = Math.max(40, this.width - contentX - margin());
		int searchW = Math.max(70, Math.min(170, contentW / 3));
		int searchX = contentX + contentW - searchW;
		int searchY = margin() + 26;
		searchBox = new EditBox(this.font, searchX, searchY, searchW, 15, Component.literal("Search"));
		searchBox.setBordered(false);
		searchBox.setTextColor(UiDraw.TEXT);
		searchBox.setTextColorUneditable(UiDraw.MUTED);
		searchBox.setMaxLength(64);
		searchBox.setResponder(this::onSearchChanged);
		addRenderableWidget(searchBox);
		screenInfo = ScreenInspector.inspect(previousScreen);
		refreshKeybindData();
		applyPageState();
	}

	private void applyPageState() {
		searchVisible = pageHasSearch(this.page);
		if (searchBox != null) {
			searchBox.setVisible(searchVisible);
			updatingSearch = true;
			searchBox.setValue(queries.getOrDefault(this.page, ""));
			updatingSearch = false;
			if (searchVisible) {
				this.setFocused(searchBox);
			} else {
				this.setFocused(null);
			}
		}
		rebindTarget = null;
		selectedIndex = 0;
		scrollOffset = 0;
		refreshCaches();
	}

	private void switchPage(ControlPage newPage) {
		if (this.page == newPage) {
			return;
		}
		this.page = newPage;
		applyPageState();
	}

	private void onSearchChanged(String value) {
		if (updatingSearch) {
			return;
		}
		queries.put(this.page, value);
		selectedIndex = 0;
		scrollOffset = 0;
		refreshCaches();
	}

	private void refreshKeybindData() {
		allKeybinds = KeybindCollector.collect(this.minecraft);
		configurableMods = ModMenuIntegration.configurableMods();
	}

	private void refreshCaches() {
		ControlClient control = ControlClient.get();
		visibleModules = control.modules().filter(query(ControlPage.MODULES));
		visibleKeybinds = KeybindInspector.filter(allKeybinds, query(ControlPage.INSPECTOR));
		conflicts = KeybindInspector.findOverlaps(visibleKeybinds);
		conflictingKeys = KeybindInspector.conflictingKeyNames(conflicts);
		if (this.page == ControlPage.QUICK_ACTIONS) {
			rebuildPalette();
		} else if (!paletteResults.isEmpty()) {
			paletteResults = List.of();
		}
		int max = currentListSize() - 1;
		if (selectedIndex < 0) {
			selectedIndex = 0;
		}
		if (selectedIndex > max) {
			selectedIndex = Math.max(0, max);
		}
	}

	private void rebuildPalette() {
		ControlClient control = ControlClient.get();
		if (!control.quickActionsModule().isEnabled()) {
			paletteResults = List.of();
			return;
		}
		List<PaletteResult> results = new ArrayList<>();
		String q = query(ControlPage.QUICK_ACTIONS).trim();
		for (QuickActionRegistry.Entry entry : control.actions().filter(q)) {
			ActionSpec spec = entry.spec();
			results.add(new PaletteResult(spec.title(), spec.category(), spec.description(), entry.handler(), false));
		}
		if (!q.isEmpty()) {
			int keyCount = 0;
			for (KeybindEntry entry : KeybindInspector.filter(allKeybinds, q)) {
				if (keyCount++ >= 8) {
					break;
				}
				results.add(new PaletteResult("Keybind: " + entry.name() + " - " + entry.boundKeyDisplay(),
						"Keybinds", entry.category(), () -> openInspectorFor(entry.name()), false));
			}
		}
		boolean modMenu = ModMenuIntegration.available();
		if (q.isEmpty()) {
			int shown = 0;
			for (ModMenuIntegration.ConfigurableMod mod : configurableMods) {
				if (shown++ >= 6) {
					break;
				}
				results.add(new PaletteResult("Open config: " + mod.name(), "Mod config",
						mod.id() + " " + mod.version(), () -> openModConfig(mod.id()), false));
			}
		} else {
			int modCount = 0;
			String needle = q.toLowerCase(Locale.ROOT);
			for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
				ModMetadata metadata = container.getMetadata();
				String id = metadata.getId();
				if (ModMenuIntegration.isBuiltin(id)) {
					continue;
				}
				if (!matchesMod(metadata, needle)) {
					continue;
				}
				if (modCount++ >= 8) {
					break;
				}
				boolean hasConfig = modMenu && ModMenuIntegration.hasConfigScreenSafe(id);
				String authors = authorsOf(metadata);
				String description = id + " " + metadata.getVersion().getFriendlyString()
						+ (authors.isEmpty() ? "" : " - " + authors);
				if (hasConfig) {
					results.add(new PaletteResult("Open config: " + metadata.getName(), "Installed mods",
							description, () -> openModConfig(id), false));
				} else {
					results.add(new PaletteResult("Mod: " + metadata.getName(), "Installed mods",
							description + " - no config screen", () -> {
							}, true));
				}
			}
		}
		paletteResults = List.copyOf(results);
	}

	private static boolean matchesMod(ModMetadata metadata, String needle) {
		return contains(metadata.getId(), needle)
				|| contains(metadata.getName(), needle)
				|| contains(metadata.getDescription(), needle);
	}

	private static boolean contains(String value, String needle) {
		return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
	}

	private static String authorsOf(ModMetadata metadata) {
		return metadata.getAuthors().stream().map(Person::getName).limit(3).collect(Collectors.joining(", "));
	}

	private void openInspectorFor(String keyName) {
		this.page = ControlPage.INSPECTOR;
		queries.put(ControlPage.INSPECTOR, keyName);
		applyPageState();
	}

	private void openModConfig(String modId) {
		ControlClient.get().openModConfig(modId, this);
	}

	private String query(ControlPage target) {
		return queries.getOrDefault(target, "");
	}

	private static boolean pageHasSearch(ControlPage target) {
		return target == ControlPage.MODULES || target == ControlPage.INSPECTOR || target == ControlPage.QUICK_ACTIONS;
	}

	private static String searchHint(ControlPage target) {
		return switch (target) {
			case MODULES -> "Search modules";
			case INSPECTOR -> "Filter keybinds";
			case QUICK_ACTIONS -> "Search actions";
			default -> "Search";
		};
	}

	private int currentListSize() {
		return switch (this.page) {
			case MODULES -> visibleModules.size();
			case INSPECTOR -> visibleKeybinds.size();
			case QUICK_ACTIONS -> paletteResults.size();
			default -> 0;
		};
	}

	private ControlModule selectedModule() {
		if (selectedIndex < 0 || selectedIndex >= visibleModules.size()) {
			return null;
		}
		return visibleModules.get(selectedIndex);
	}

	private void clampScroll(int visible) {
		int size = currentListSize();
		int maxScroll = Math.max(0, size - Math.max(1, visible));
		if (scrollOffset < 0) {
			scrollOffset = 0;
		}
		if (scrollOffset > maxScroll) {
			scrollOffset = maxScroll;
		}
	}

	private void ensureSelectedVisible(int visible) {
		int size = currentListSize();
		if (size == 0) {
			scrollOffset = 0;
			return;
		}
		int rows = Math.max(1, visible);
		int maxScroll = Math.max(0, size - rows);
		if (selectedIndex < scrollOffset) {
			scrollOffset = selectedIndex;
		}
		if (selectedIndex >= scrollOffset + rows) {
			scrollOffset = selectedIndex - rows + 1;
		}
		scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset));
	}

	private int margin() {
		return 8;
	}

	private int sidebarWidth() {
		return Math.max(92, Math.min(132, this.width / 4));
	}

	@Override
	public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		guiGraphics.fillGradient(0, 0, this.width, this.height, UiDraw.BG_TOP, UiDraw.BG_BOTTOM);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		hits.clear();
		int m = margin();
		int panelX = m;
		int panelY = m;
		int panelW = Math.max(120, this.width - m * 2);
		int panelH = Math.max(100, this.height - m * 2);
		int sidebarW = sidebarWidth();
		int contentX = panelX + sidebarW + 10;
		int contentW = Math.max(40, panelX + panelW - contentX - 8);

		drawSidebar(g, panelX, panelY, sidebarW, panelH, mouseX, mouseY);
		drawHeader(g, contentX, panelY, contentW, mouseX, mouseY);

		int bodyY = panelY + 44;
		int bodyH = panelH - 44 - 16;
		if (bodyH > 20) {
			switch (this.page) {
				case MODULES -> drawModulesPage(g, contentX, bodyY, contentW, bodyH, mouseX, mouseY);
				case INSPECTOR -> drawInspectorPage(g, contentX, bodyY, contentW, bodyH, mouseX, mouseY);
				case QUICK_ACTIONS -> drawQuickActionsPage(g, contentX, bodyY, contentW, bodyH, mouseX, mouseY);
				case SETTINGS -> drawSettingsPage(g, contentX, bodyY, contentW, bodyH, mouseX, mouseY);
				case ABOUT -> drawAboutPage(g, contentX, bodyY, contentW, bodyH);
			}
		}

		drawFooter(g, contentX, panelY + panelH - 12, contentW);
		super.render(g, mouseX, mouseY, delta);
	}

	private void drawSidebar(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		UiDraw.card(g, x, y, w, h, UiDraw.SIDEBAR, UiDraw.BORDER);
		g.drawString(this.font, "Control", x + 10, y + 10, UiDraw.ACCENT, false);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "v" + control.modVersion(), w - 18), x + 10, y + 21, UiDraw.FAINT, false);
		g.fill(x + 8, y + 32, x + w - 8, y + 33, UiDraw.BORDER);

		int itemY = y + 40;
		int itemH = 20;
		for (ControlPage candidate : ControlPage.values()) {
			if (itemY + itemH > y + h - 34) {
				break;
			}
			boolean selected = candidate == this.page;
			boolean hover = mouseX >= x + 6 && mouseX < x + w - 6 && mouseY >= itemY && mouseY < itemY + itemH;
			if (selected) {
				UiDraw.rounded(g, x + 6, itemY, w - 12, itemH, UiDraw.ACCENT_DIM);
				g.fill(x + 8, itemY + 4, x + 10, itemY + itemH - 4, UiDraw.ACCENT);
			} else if (hover) {
				UiDraw.rounded(g, x + 6, itemY, w - 12, itemH, UiDraw.PANEL_ALT);
			}
			int textColor = selected ? UiDraw.TEXT : (hover ? UiDraw.TEXT : UiDraw.MUTED);
			g.drawString(this.font, UiDraw.ellipsize(this.font, candidate.title(), w - 32), x + 15, itemY + 6, textColor, false);
			hits.add(new Hit(x + 6, itemY, w - 12, itemH, () -> switchPage(candidate)));
			itemY += itemH + 2;
		}

		if (h > 110) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "MC " + control.minecraftVersion(), w - 18), x + 10, y + h - 24, UiDraw.FAINT, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, "Experimental", w - 18), x + 10, y + h - 14, UiDraw.WARN, false);
		}
	}

	private void drawHeader(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
		g.drawString(this.font, UiDraw.ellipsize(this.font, this.page.title(), w - 8), x, y + 5, UiDraw.TEXT, false);
		int subtitleWidth = w;
		if (searchBox != null && searchVisible && searchBox.getWidth() > 0) {
			subtitleWidth = Math.max(40, searchBox.getX() - x - 6);
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, this.page.subtitle(), subtitleWidth), x, y + 17, UiDraw.MUTED, false);
		if (searchBox != null && searchVisible) {
			int sx = searchBox.getX();
			int sy = searchBox.getY();
			boolean focused = this.getFocused() == searchBox;
			UiDraw.card(g, sx - 5, sy - 4, searchBox.getWidth() + 10, 23, UiDraw.PANEL, focused ? UiDraw.ACCENT : UiDraw.BORDER);
			if (searchBox.getValue().isEmpty() && !focused) {
				g.drawString(this.font, UiDraw.ellipsize(this.font, searchHint(this.page), searchBox.getWidth()),
						sx, sy, UiDraw.FAINT, false);
			}
		}
	}

	private void drawFooter(GuiGraphics g, int x, int y, int w) {
		ControlClient control = ControlClient.get();
		String feedback = control.currentFeedback();
		if (feedback != null) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, feedback, w), x, y, UiDraw.SUCCESS, false);
			return;
		}
		if (control.configNotice() != null) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "Config: " + control.configNotice(), w), x, y, UiDraw.WARN, false);
			return;
		}
		String hint = "Tab: focus search/list   Up/Down: select   Enter: activate   Esc: close";
		if (this.font.width(hint) > w) {
			hint = "Tab: focus  Up/Down  Enter  Esc";
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, hint, w), x, y, UiDraw.FAINT, false);
	}

	private void drawModulesPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		boolean twoCol = w >= 270;
		int listW = twoCol ? Math.max(124, (int) (w * 0.40F)) : w;
		int listH = twoCol ? h : Math.max(56, h / 2);
		UiDraw.card(g, x, y, listW, listH, UiDraw.PANEL, UiDraw.BORDER);

		int pad = 5;
		int rowH = 32;
		int innerY = y + pad;
		int visible = Math.max(1, (listH - pad * 2) / rowH);
		visibleListRows = visible;
		clampScroll(visible);
		if (visibleModules.isEmpty()) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "No modules match.", listW - 18), x + 9, y + 10, UiDraw.MUTED, false);
		} else {
			int end = Math.min(visibleModules.size(), scrollOffset + visible);
			for (int i = scrollOffset; i < end; i++) {
				ControlModule module = visibleModules.get(i);
				int rowX = x + pad;
				int rowY = innerY + (i - scrollOffset) * rowH;
				int rowW = listW - pad * 2;
				boolean selected = i == selectedIndex;
				boolean hover = mouseX >= rowX && mouseX < rowX + rowW && mouseY >= rowY && mouseY < rowY + rowH - 2;
				if (selected) {
					UiDraw.rounded(g, rowX, rowY, rowW, rowH - 2, UiDraw.ACCENT_DIM);
					g.fill(rowX + 2, rowY + 4, rowX + 4, rowY + rowH - 6, UiDraw.ACCENT);
				} else if (hover) {
					UiDraw.rounded(g, rowX, rowY, rowW, rowH - 2, UiDraw.PANEL_ALT);
				}
				int textW = Math.max(24, rowW - 42);
				boolean showRowBadge = module.experimental() && rowW >= 190;
				String nameLabel = UiDraw.ellipsize(this.font, module.name(), textW);
				g.drawString(this.font, nameLabel, rowX + 9, rowY + 5, UiDraw.TEXT, false);
				if (showRowBadge) {
					UiDraw.badge(g, this.font, "Experimental", rowX + 9 + this.font.width(nameLabel) + 5, rowY + 5, UiDraw.WARN, 0x332E86FF);
				}
				g.drawString(this.font, UiDraw.ellipsize(this.font, module.description(), textW), rowX + 9, rowY + 17, UiDraw.MUTED, false);

				int pillW = this.font.width(module.isEnabled() ? "ON" : "OFF") + 10;
				int pillX = rowX + rowW - pillW - 5;
				int pillY = rowY + 6;
				int pillBg = module.isEnabled() ? 0x334CC38A : 0xFF232E40;
				int pillFg = module.isEnabled() ? UiDraw.SUCCESS : UiDraw.MUTED;
				UiDraw.rounded(g, pillX, pillY, pillW, 12, pillBg);
				g.drawString(this.font, module.isEnabled() ? "ON" : "OFF", pillX + 5, pillY + 2, pillFg, false);

				final int index = i;
				hits.add(new Hit(rowX, rowY, rowW, rowH - 2, () -> {
					selectedIndex = index;
					if (searchBox != null && searchVisible) {
						this.setFocused(searchBox);
					}
				}));
				hits.add(new Hit(pillX, pillY, pillW, 12, () -> {
					selectedIndex = index;
					control.toggleModule(module);
					refreshCaches();
				}));
			}
		}

		int detailX = twoCol ? x + listW + 8 : x;
		int detailY = twoCol ? y : y + listH + 8;
		int detailW = twoCol ? w - listW - 8 : w;
		int detailH = twoCol ? h : Math.max(0, h - listH - 8);
		if (detailW <= 24 || detailH <= 24) {
			return;
		}
		UiDraw.card(g, detailX, detailY, detailW, detailH, UiDraw.PANEL, UiDraw.BORDER);
		ControlModule selected = selectedModule();
		if (selected == null) {
			return;
		}
		int tx = detailX + 10;
		int ty = detailY + 9;
		int tw = detailW - 20;
		int bottom = detailY + detailH - 8;
		boolean hotkeyModule = selected == control.inputScopeModule();
		int controlsHeight = 12 + 18 + 8 + (hotkeyModule ? 29 : 0);
		int controlsY = bottom - controlsHeight;
		if (controlsY < detailY + 22) {
			controlsY = detailY + 22;
		}
		int textBottom = Math.max(ty + 10, controlsY - 5);
		boolean showDetailBadge = selected.experimental() && tw > 110;
		int badgeW = UiDraw.badgeWidth(this.font, "Experimental");
		boolean badgeSameLine = !showDetailBadge || this.font.width(selected.name()) + 6 + badgeW <= tw;
		String detailName = UiDraw.ellipsize(this.font, selected.name(), badgeSameLine && showDetailBadge ? tw - badgeW - 6 : tw);
		g.drawString(this.font, detailName, tx, ty, UiDraw.TEXT, false);
		if (showDetailBadge && badgeSameLine) {
			UiDraw.badge(g, this.font, "Experimental", tx + this.font.width(detailName) + 6, ty, UiDraw.WARN, 0x332E86FF);
		}
		ty += 12;
		if (showDetailBadge && !badgeSameLine && ty + 10 <= textBottom) {
			UiDraw.badge(g, this.font, "Experimental", tx, ty, UiDraw.WARN, 0x332E86FF);
			ty += 12;
		}
		ty = drawWrapped(g, selected.description(), tx, ty, tw, UiDraw.MUTED, textBottom, 8);
		ty = Math.min(ty + 6, controlsY);
		if (ty + controlsHeight > bottom) {
			return;
		}
		String status = selected.isEnabled() ? "Status: Enabled" : "Status: Disabled";
		g.drawString(this.font, status, tx, ty, selected.isEnabled() ? UiDraw.SUCCESS : UiDraw.MUTED, false);
		ty += 12;
		int btnW = Math.min(130, tw);
		int btnH = 18;
		drawButton(g, "Disable module", "Enable module", selected.isEnabled(), tx, ty, btnW, btnH, mouseX, mouseY);
		hits.add(new Hit(tx, ty, btnW, btnH, () -> {
			control.toggleModule(selected);
			refreshCaches();
		}));
		ty += btnH + 8;
		if (hotkeyModule && ty + 29 <= bottom) {
			drawHotkeyRow(g, tx, ty, tw, "Arm hotkey", control.inputScopeKeyMapping().getTranslatedKeyMessage().getString(),
					HotkeyKind.INPUT_SCOPE, mouseX, mouseY);
		}
	}

	private boolean drawButton(GuiGraphics g, String enabledLabel, String disabledLabel, boolean enabled, int x, int y, int w, int h, int mouseX, int mouseY) {
		String label = enabled ? enabledLabel : disabledLabel;
		boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
		int fill = enabled ? (hover ? UiDraw.BUTTON_HOVER : UiDraw.BUTTON) : (hover ? 0xFF3A63C7 : 0xFF2F4FA8);
		int border = enabled ? UiDraw.BORDER : UiDraw.ACCENT;
		UiDraw.card(g, x, y, w, h, fill, border);
		g.drawString(this.font, UiDraw.ellipsize(this.font, label, w - 8), x + 5, y + (h - 8) / 2, UiDraw.TEXT, false);
		return hover;
	}

	private int drawHotkeyRow(GuiGraphics g, int x, int y, int w, String label, String keyDisplay, HotkeyKind kind, int mouseX, int mouseY) {
		g.drawString(this.font, UiDraw.ellipsize(this.font, label, w), x, y, UiDraw.TEXT, false);
		int by = y + 11;
		int btnW = 56;
		int btnH = 16;
		int btnX = x + w - btnW;
		boolean rebinding = rebindTarget == kind;
		String display = rebinding ? "Press a key... (Esc cancels)" : keyDisplay;
		g.drawString(this.font, UiDraw.ellipsize(this.font, display, Math.max(20, w - btnW - 8)), x, by + 4,
				rebinding ? UiDraw.WARN : UiDraw.ACCENT_TEXT, false);
		boolean hover = mouseX >= btnX && mouseX < btnX + btnW && mouseY >= by && mouseY < by + btnH;
		UiDraw.card(g, btnX, by, btnW, btnH, hover ? UiDraw.BUTTON_HOVER : UiDraw.BUTTON, UiDraw.BORDER);
		String buttonText = rebinding ? "Cancel" : "Rebind";
		g.drawString(this.font, buttonText, btnX + 5, by + 4, UiDraw.TEXT, false);
		hits.add(new Hit(btnX, by, btnW, btnH, () -> {
			rebindTarget = rebinding ? null : kind;
			if (rebindTarget != null) {
				this.setFocused(null);
			} else if (searchBox != null && searchVisible) {
				this.setFocused(searchBox);
			}
		}));
		return by + btnH + 2;
	}

	private int drawWrapped(GuiGraphics g, String text, int x, int y, int width, int color, int bottom, int maxLines) {
		List<String> lines = UiDraw.wrap(this.font, text, width);
		int count = 0;
		for (String line : lines) {
			if (count >= maxLines || y + 9 > bottom) {
				break;
			}
			g.drawString(this.font, line, x, y, color, false);
			y += 10;
			count++;
		}
		return y;
	}

	private void drawInspectorPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		if (!control.inspectorModule().isEnabled()) {
			UiDraw.card(g, x, y, w, h, UiDraw.PANEL, UiDraw.BORDER);
			drawWrapped(g, "Inspector is disabled. Enable it on the Modules page.", x + 10, y + 9, w - 20, UiDraw.MUTED, y + h - 8, 4);
			return;
		}
		boolean twoCol = w >= 320;
		int leftW = twoCol ? Math.max(130, (int) (w * 0.42F)) : w;
		int leftH = twoCol ? h : (screenInfo == null ? Math.max(48, (int) (h * 0.32F)) : Math.max(68, (int) (h * 0.42F)));
		int rightX = twoCol ? x + leftW + 8 : x;
		int rightY = twoCol ? y : y + leftH + 8;
		int rightW = twoCol ? w - leftW - 8 : w;
		int rightH = twoCol ? h : Math.max(0, h - leftH - 8);

		// Previous screen panel
		UiDraw.card(g, x, y, leftW, leftH, UiDraw.PANEL, UiDraw.BORDER);
		int tx = x + 9;
		int ty = y + 8;
		int tw = leftW - 18;
		int bottom = y + leftH - 8;
		g.drawString(this.font, "Previous screen", tx, ty, UiDraw.ACCENT, false);
		ty += 12;
		if (screenInfo == null) {
			drawWrapped(g, "No screen was open before Control Home. Open any screen, then open Control Home again to inspect it.",
					tx, ty, tw, UiDraw.MUTED, bottom, 6);
		} else {
			ty = drawKeyValue(g, "Title", screenInfo.title(), tx, ty, tw, bottom, UiDraw.TEXT);
			ty = drawKeyValue(g, "Class", screenInfo.simpleClassName(), tx, ty, tw, bottom, UiDraw.TEXT);
			ty = drawKeyValue(g, "Source", screenInfo.source(), tx, ty, tw, bottom, UiDraw.ACCENT_TEXT);
			ty = drawKeyValue(g, "Full class", screenInfo.fullClassName(), tx, ty, tw, bottom, UiDraw.MUTED);
			if (ty + 11 <= bottom) {
				g.drawString(this.font, "Widgets (" + screenInfo.widgets().size() + ")", tx, ty, UiDraw.ACCENT, false);
				ty += 11;
			}
			int shown = 0;
			for (ScreenInspector.WidgetInfo widget : screenInfo.widgets()) {
				if (ty + 9 > bottom) {
					break;
				}
				String label = widget.label() == null || widget.label().isBlank() ? "" : " - " + widget.label();
				String line = "- " + widget.type() + label;
				g.drawString(this.font, UiDraw.ellipsize(this.font, line, tw), tx, ty, UiDraw.MUTED, false);
				ty += 9;
				shown++;
			}
			if (shown < screenInfo.widgets().size() && ty + 9 <= bottom) {
				g.drawString(this.font, "... " + (screenInfo.widgets().size() - shown) + " more", tx, ty, UiDraw.FAINT, false);
			}
		}

		// Keybinds panel
		if (rightH <= 24) {
			return;
		}
		UiDraw.card(g, rightX, rightY, rightW, rightH, UiDraw.PANEL, UiDraw.BORDER);
		int rx = rightX + 9;
		int ry = rightY + 8;
		int rw = rightW - 18;
		int rBottom = rightY + rightH - 8;
		String header = "Keybinds (" + visibleKeybinds.size() + ")" + (conflicts.isEmpty() ? " - no overlaps" : " - " + conflicts.size() + " overlapping key" + (conflicts.size() == 1 ? "" : "s"));
		g.drawString(this.font, UiDraw.ellipsize(this.font, header, rw), rx, ry, conflicts.isEmpty() ? UiDraw.SUCCESS : UiDraw.WARN, false);
		ry += 11;
		int conflictShown = 0;
		for (KeybindConflict conflict : conflicts) {
			if (conflictShown++ >= 2 || ry + 9 > rBottom) {
				break;
			}
			String names = conflict.entries().stream().map(KeybindEntry::name).limit(3).collect(Collectors.joining(", "));
			String line = "Overlap " + conflict.boundKeyDisplay() + ": " + names + (conflict.entries().size() > 3 ? ", ..." : "");
			g.drawString(this.font, UiDraw.ellipsize(this.font, line, rw), rx, ry, UiDraw.WARN, false);
			ry += 9;
		}
		ry += 2;
		int detailReserve = 12;
		int listTop = ry;
		int listBottom = rBottom - detailReserve;
		int rowH = 13;
		int visible = Math.max(1, (listBottom - listTop) / rowH);
		visibleListRows = visible;
		clampScroll(visible);
		if (visibleKeybinds.isEmpty()) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "No keybinds match.", rw), rx, listTop, UiDraw.MUTED, false);
		} else {
			int end = Math.min(visibleKeybinds.size(), scrollOffset + visible);
			for (int i = scrollOffset; i < end; i++) {
				KeybindEntry entry = visibleKeybinds.get(i);
				int rowY = listTop + (i - scrollOffset) * rowH;
				if (rowY + rowH > listBottom) {
					break;
				}
				boolean selected = i == selectedIndex;
				boolean hover = mouseX >= rx && mouseX < rx + rw && mouseY >= rowY && mouseY < rowY + rowH;
				boolean conflict = !entry.unbound() && conflictingKeys.contains(entry.boundKeyName());
				if (selected) {
					UiDraw.rounded(g, rx, rowY, rw, rowH, UiDraw.ACCENT_DIM);
				} else if (hover) {
					UiDraw.rounded(g, rx, rowY, rw, rowH, UiDraw.PANEL_ALT);
				}
				String display = entry.boundKeyDisplay();
				int displayW = this.font.width(display);
				int nameMax = Math.max(20, rw - displayW - 12);
				String label = entry.name();
				if (conflict) {
					label = "! " + label;
				}
				g.drawString(this.font, UiDraw.ellipsize(this.font, label, nameMax), rx + 4, rowY + 3, conflict ? UiDraw.WARN : UiDraw.TEXT, false);
				g.drawString(this.font, display, rx + rw - displayW - 4, rowY + 3, UiDraw.ACCENT_TEXT, false);
				final int index = i;
				hits.add(new Hit(rx, rowY, rw, rowH, () -> {
					selectedIndex = index;
					if (searchBox != null && searchVisible) {
						this.setFocused(searchBox);
					}
				}));
			}
		}
		KeybindEntry selectedEntry = selectedIndex >= 0 && selectedIndex < visibleKeybinds.size() ? visibleKeybinds.get(selectedIndex) : null;
		String detail = selectedEntry == null ? "Up/Down to select - type to filter keybinds"
				: selectedEntry.category() + " - " + selectedEntry.name() + " - " + selectedEntry.boundKeyDisplay();
		g.drawString(this.font, UiDraw.ellipsize(this.font, detail, rw), rx, rBottom - 8, UiDraw.MUTED, false);
	}

	private int drawKeyValue(GuiGraphics g, String key, String value, int x, int y, int w, int bottom, int color) {
		if (y + 9 > bottom) {
			return y;
		}
		String prefix = key + ": ";
		int prefixW = this.font.width(prefix);
		g.drawString(this.font, prefix, x, y, UiDraw.MUTED, false);
		List<String> lines = UiDraw.wrap(this.font, value == null ? "" : value, Math.max(20, w - prefixW));
		if (lines.isEmpty()) {
			return y + 10;
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, lines.get(0), Math.max(10, w - prefixW)), x + prefixW, y, color, false);
		y += 10;
		for (int i = 1; i < lines.size() && y + 9 <= bottom; i++) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, lines.get(i), w), x + 8, y, color, false);
			y += 10;
		}
		return y;
	}

	private void drawQuickActionsPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		UiDraw.card(g, x, y, w, h, UiDraw.PANEL, UiDraw.BORDER);
		if (!control.quickActionsModule().isEnabled()) {
			drawWrapped(g, "Quick Actions is disabled. Enable it on the Modules page.", x + 10, y + 9, w - 20, UiDraw.MUTED, y + h - 8, 4);
			return;
		}
		int tx = x + 8;
		int listTop = y + 7;
		int detailH = 20;
		int listBottom = y + h - detailH - 4;
		int rowH = 22;
		int visible = Math.max(1, (listBottom - listTop) / rowH);
		visibleListRows = visible;
		clampScroll(visible);
		if (paletteResults.isEmpty()) {
			drawWrapped(g, "No results. Try \"video\", \"key\", \"sodium\" or a mod name.", x + 10, y + 9, w - 20, UiDraw.MUTED, listBottom, 4);
		} else {
			int end = Math.min(paletteResults.size(), scrollOffset + visible);
			for (int i = scrollOffset; i < end; i++) {
				PaletteResult result = paletteResults.get(i);
				int rowY = listTop + (i - scrollOffset) * rowH;
				if (rowY + rowH > listBottom) {
					break;
				}
				int rowW = w - 16;
				boolean selected = i == selectedIndex;
				boolean hover = mouseX >= tx && mouseX < tx + rowW && mouseY >= rowY && mouseY < rowY + rowH - 2;
				if (selected) {
					UiDraw.rounded(g, tx, rowY, rowW, rowH - 2, UiDraw.ACCENT_DIM);
					g.fill(tx + 2, rowY + 4, tx + 4, rowY + rowH - 6, UiDraw.ACCENT);
				} else if (hover) {
					UiDraw.rounded(g, tx, rowY, rowW, rowH - 2, UiDraw.PANEL_ALT);
				}
				String category = result.category();
				int catW = this.font.width(category);
				int titleMax = Math.max(30, rowW - catW - 20);
				g.drawString(this.font, UiDraw.ellipsize(this.font, result.title(), titleMax), tx + 9, rowY + 3, UiDraw.TEXT, false);
				g.drawString(this.font, category, tx + rowW - catW - 6, rowY + 3, result.infoOnly() ? UiDraw.MUTED : UiDraw.ACCENT_TEXT, false);
				g.drawString(this.font, UiDraw.ellipsize(this.font, result.description(), rowW - 18), tx + 9, rowY + 12, UiDraw.MUTED, false);
				final int index = i;
				final PaletteResult captured = result;
				hits.add(new Hit(tx, rowY, rowW, rowH - 2, () -> {
					selectedIndex = index;
					executePalette(captured);
				}));
			}
		}
		String detail = "No results";
		if (!paletteResults.isEmpty() && selectedIndex >= 0 && selectedIndex < paletteResults.size()) {
			PaletteResult selected = paletteResults.get(selectedIndex);
			detail = selected.description() + (selected.infoOnly() ? " (information only)" : "");
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, detail, w - 20), x + 10, y + h - 14, UiDraw.MUTED, false);
	}

	private void executePalette(PaletteResult result) {
		result.action().run();
		if (this.minecraft != null && this.minecraft.screen == this) {
			refreshCaches();
		}
	}

	private void drawSettingsPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		UiDraw.card(g, x, y, w, h, UiDraw.PANEL, UiDraw.BORDER);
		int tx = x + 10;
		int ty = y + 9;
		int tw = w - 20;
		int bottom = y + h - 8;

		g.drawString(this.font, "Hotkeys", tx, ty, UiDraw.ACCENT, false);
		ty += 12;
		ty = drawHotkeyRow(g, tx, ty, tw, "Control Home hotkey",
				control.controlKeyMapping().getTranslatedKeyMessage().getString(), HotkeyKind.CONTROL_HOME, mouseX, mouseY);
		ty = drawHotkeyRow(g, tx, ty, tw, "Input Scope arm hotkey",
				control.inputScopeKeyMapping().getTranslatedKeyMessage().getString(), HotkeyKind.INPUT_SCOPE, mouseX, mouseY);
		ty += 1;
		ty = drawWrapped(g, "Also listed in vanilla Controls. Saved immediately.", tx, ty, tw, UiDraw.MUTED, bottom, 2);

		ty += 3;
		if (ty + 9 <= bottom) {
			g.fill(tx, ty, tx + tw, ty + 1, UiDraw.BORDER);
			ty += 7;
		}
		ControlConfig config = control.config();
		if (ty + 9 <= bottom) {
			g.drawString(this.font, "Configuration - version " + config.configVersion, tx, ty, UiDraw.ACCENT, false);
			ty += 12;
		}
		ty = drawKeyValue(g, "File", "config/control.json", tx, ty, tw, bottom, UiDraw.TEXT);
		ty = drawKeyValue(g, "Status", control.configNotice() == null ? "OK" : control.configNotice(),
				tx, ty, tw, bottom, control.configNotice() == null ? UiDraw.SUCCESS : UiDraw.WARN);
		drawWrapped(g, "Saves are atomic. Bad files are backed up as .corrupt.", tx, ty + 1, tw, UiDraw.MUTED, bottom, 2);
	}

	private void drawAboutPage(GuiGraphics g, int x, int y, int w, int h) {
		ControlClient control = ControlClient.get();
		UiDraw.card(g, x, y, w, h, UiDraw.PANEL, UiDraw.BORDER);
		int tx = x + 10;
		int ty = y + 9;
		int tw = w - 20;
		int bottom = y + h - 8;

		g.drawString(this.font, "Control " + control.modVersion(), tx, ty, UiDraw.TEXT, false);
		ty += 11;
		ty = drawWrapped(g, "Minecraft " + control.minecraftVersion() + " - Fabric Loader " + control.loaderVersion(),
				tx, ty, tw, UiDraw.MUTED, bottom, 2);
		ty = drawWrapped(g, "Java 21 - MIT License - client-side only.",
				tx, ty, tw, UiDraw.MUTED, bottom, 2);
		ty = drawWrapped(g, "No accounts, telemetry, backend or paid APIs.",
				tx, ty, tw, UiDraw.MUTED, bottom, 2);
		if (ty + 11 <= bottom) {
			ty += 2;
			g.drawString(this.font, "Compatibility", tx, ty, UiDraw.ACCENT, false);
			ty += 11;
		}
		ty = drawOptionalMod(g, "Sodium", "sodium", tx, ty, tw, bottom);
		ty = drawOptionalMod(g, "Iris", "iris", tx, ty, tw, bottom);
		ty = drawOptionalMod(g, "ImmediatelyFast", "immediatelyfast", tx, ty, tw, bottom);
		ty = drawOptionalMod(g, "Mod Menu", "modmenu", tx, ty, tw, bottom);
		ty = drawOptionalMod(g, "OneClient", "oneclient", tx, ty, tw, bottom);
		if (ty + 10 <= bottom) {
			ty += 2;
			ty = drawWrapped(g, "See COMPATIBILITY.md for test results.", tx, ty, tw, UiDraw.MUTED, bottom, 2);
		}
		if (ty + 10 <= bottom) {
			ty = drawWrapped(g, "Input Scope: experimental, off by default.", tx, ty, tw, UiDraw.WARN, bottom, 2);
		}
		if (control.configNotice() != null && ty + 10 <= bottom) {
			drawWrapped(g, "Config: " + control.configNotice(), tx, ty, tw, UiDraw.WARN, bottom, 2);
		}
	}

	private int drawOptionalMod(GuiGraphics g, String name, String modId, int x, int y, int w, int bottom) {
		if (y + 9 > bottom) {
			return y;
		}
		boolean loaded = FabricLoader.getInstance().isModLoaded(modId);
		String version = loaded
				? FabricLoader.getInstance().getModContainer(modId).map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("")
				: "";
		String line = name + ": " + (loaded ? "detected " + version : "not installed (optional)");
		g.drawString(this.font, UiDraw.ellipsize(this.font, line, w), x, y, loaded ? UiDraw.SUCCESS : UiDraw.MUTED, false);
		return y + 10;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (rebindTarget != null) {
			if (event.isEscape()) {
				rebindTarget = null;
				return true;
			}
			InputConstants.Key key = InputConstants.Type.KEYSYM.getOrCreate(event.key());
			if (key.equals(InputConstants.UNKNOWN)) {
				return true;
			}
			ControlClient.get().setHotkey(rebindTarget, key);
			rebindTarget = null;
			refreshKeybindData();
			refreshCaches();
			if (searchBox != null && searchVisible) {
				this.setFocused(searchBox);
			}
			return true;
		}
		if (event.isEscape()) {
			this.onClose();
			return true;
		}
		boolean searchFocused = searchBox != null && searchVisible && this.getFocused() == searchBox;
		if (event.key() == KEY_TAB) {
			if (searchFocused) {
				this.setFocused(null);
			} else if (searchBox != null && searchVisible) {
				this.setFocused(searchBox);
			}
			return true;
		}
		if (event.isUp() || event.isDown()) {
			if (moveSelection(event.isDown() ? 1 : -1)) {
				return true;
			}
			return searchFocused;
		}
		if (event.key() == KEY_ENTER) {
			if (activateSelection()) {
				return true;
			}
			return searchFocused;
		}
		if (!searchFocused && event.isLeft()) {
			cyclePage(-1);
			return true;
		}
		if (!searchFocused && event.isRight()) {
			cyclePage(1);
			return true;
		}
		if (!searchFocused && searchBox != null && searchVisible
				&& (event.key() == KEY_BACKSPACE || (event.key() >= 32 && event.key() <= 255))) {
			this.setFocused(searchBox);
			return super.keyPressed(event);
		}
		return super.keyPressed(event);
	}

	private boolean moveSelection(int delta) {
		int size = currentListSize();
		if (size == 0) {
			return false;
		}
		selectedIndex = Math.max(0, Math.min(size - 1, selectedIndex + delta));
		ensureSelectedVisible(visibleListRows);
		return true;
	}

	private boolean activateSelection() {
		switch (this.page) {
			case MODULES -> {
				ControlModule selected = selectedModule();
				if (selected == null) {
					return false;
				}
				ControlClient.get().toggleModule(selected);
				refreshCaches();
				return true;
			}
			case QUICK_ACTIONS -> {
				if (paletteResults.isEmpty() || selectedIndex < 0 || selectedIndex >= paletteResults.size()) {
					return false;
				}
				executePalette(paletteResults.get(selectedIndex));
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	private void cyclePage(int direction) {
		ControlPage[] pages = ControlPage.values();
		int next = (this.page.ordinal() + direction + pages.length) % pages.length;
		switchPage(pages[next]);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == 0) {
			for (int i = hits.size() - 1; i >= 0; i--) {
				Hit hit = hits.get(i);
				if (event.x() >= hit.x() && event.x() < hit.x() + hit.w()
						&& event.y() >= hit.y() && event.y() < hit.y() + hit.h()) {
					hit.action().run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		int size = currentListSize();
		if (size == 0) {
			return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
		}
		int rows = Math.max(1, visibleListRows);
		int maxScroll = Math.max(0, size - rows);
		int next = scrollOffset - (int) Math.signum(verticalAmount);
		next = Math.max(0, Math.min(maxScroll, next));
		if (next != scrollOffset) {
			scrollOffset = next;
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(previousScreen);
		}
	}
}
