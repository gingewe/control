package com.gingewe.control.client;

import com.gingewe.control.actions.ActionSpec;
import com.gingewe.control.actions.QuickActionRegistry;
import com.gingewe.control.config.ControlConfig;
import com.gingewe.control.inspector.ConflictKind;
import com.gingewe.control.inspector.ConflictReport;
import com.gingewe.control.inspector.KeybindConflict;
import com.gingewe.control.inspector.KeybindEntry;
import com.gingewe.control.inspector.KeybindInspector;
import com.gingewe.control.module.ControlModule;
import com.gingewe.control.perf.BenchmarkComparison;
import com.gingewe.control.perf.BenchmarkSession;
import com.gingewe.control.perf.FrameStats;
import com.gingewe.control.perf.TickStats;
import com.gingewe.control.receipt.ClientBaseline;
import com.gingewe.control.receipt.ReceiptDiff;
import com.gingewe.control.theme.AccentPalette;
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
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Control Home: native, code-drawn dashboard. Uses simple fills and text only,
 * so it stays compatible with shader packs, overlays and rendering mods.
 */
public final class ControlHomeScreen extends Screen {
	private static final int KEY_ENTER = 257;
	private static final int KEY_TAB = 258;
	private static final int KEY_BACKSPACE = 259;
	private static final DateTimeFormatter UTC_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'", Locale.ROOT)
			.withZone(ZoneOffset.UTC);

	private record Hit(int x, int y, int w, int h, int clipTop, int clipBottom, Runnable action) {
	}

	private record PaletteResult(String title, String category, String description, Runnable action, boolean infoOnly) {
	}

	private record SessionRow(BenchmarkSession session, String label, String metrics, String time, boolean before, boolean after) {
	}

	private enum InspectorFilter {
		ALL("All"), CONFIRMED("Conflicts"), POTENTIAL("Potential"), CONTEXT("Context");

		private final String label;

		InspectorFilter(String label) {
			this.label = label;
		}

		InspectorFilter next() {
			InspectorFilter[] values = values();
			return values[(ordinal() + 1) % values.length];
		}
	}

	private final Screen previousScreen;
	private ControlPage page;
	private final Map<ControlPage, String> queries = new EnumMap<>(ControlPage.class);
	private final List<Hit> hits = new ArrayList<>();
	private final Map<String, List<String>> wrapCache = new LinkedHashMap<>(32, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, List<String>> eldest) {
			return size() > 160;
		}
	};
	private UiTheme theme;
	private int bodyClipTop;
	private int bodyClipBottom = Integer.MAX_VALUE;

	private EditBox searchBox;
	private boolean updatingSearch;
	private boolean searchVisible;
	private HotkeyKind rebindTarget;
	private KeybindEntry keybindRebindTarget;
	private InspectorFilter inspectorFilter = InspectorFilter.ALL;

	private int selectedIndex;
	private int scrollOffset;
	private int visibleListRows = 8;
	private int pageScroll;
	private int pageMaxScroll;
	private long pageSwitchMillis;

	private ScreenInspector.ScreenInfo screenInfo;
	private List<ControlModule> allModules = List.of();
	private List<ControlModule> visibleModules = List.of();
	private List<KeybindEntry> allKeybinds = List.of();
	private List<KeybindEntry> visibleKeybinds = List.of();
	private List<KeybindConflict> conflicts = List.of();
	private List<KeybindConflict> contextConflicts = List.of();
	private ConflictReport conflictReport = ConflictReport.empty();
	private Map<String, ConflictKind> conflictKinds = Map.of();
	private Set<String> conflictingKeys = Set.of();
	private KeybindEntry selectedKeybind;
	private List<KeybindInspector.KeySuggestion> selectedSuggestions = List.of();
	private List<PaletteResult> paletteResults = List.of();
	private List<PaletteResult> overviewResults = List.of();
	private List<ModMenuIntegration.ConfigurableMod> configurableMods = List.of();

	private List<EnvironmentInfo.ComponentInfo> environmentComponents = List.of();
	private EnvironmentInfo.RendererInfo rendererInfo = new EnvironmentInfo.RendererInfo("Unknown", "Unknown", "Unknown", "Unknown", "Unknown");
	private List<String> optimizationMods = List.of();
	private List<String> environmentNotes = List.of();

	private String ovModules = "";
	private String ovModulesSub = "";
	private String ovKeys = "";
	private String ovKeysSub = "";
	private String ovStatus = "";
	private String ovStatusSub = "";
	private String ovPerf = "";
	private String ovPerfSub = "";

	private FrameStats perfFrames = FrameStats.empty();
	private TickStats perfTicks = TickStats.empty();
	private long perfUsedMb;
	private long perfMaxMb;
	private long perfSnapshotAt;
	private String perfAvgText = "--";
	private String perfLow1Text = "--";
	private String perfLow5Text = "--";
	private String perfMemoryText = "--";
	private String perfTickText = "--";
	private String perfCurrentSub = "Enable sampling to measure";
	private String perfWindowSub = "No samples yet";
	private int perfCurrentFps;
	private final long[] graphSamples = new long[96];
	private int perfCompareBefore = -1;
	private int perfCompareAfter = -1;
	private List<BenchmarkComparison.Row> perfComparison = List.of();
	private List<SessionRow> perfSessionRows = List.of();

	private Identifier xrayTarget;
	private PackXrayService.BlockReport xrayReport;
	private int xrayGeneration = -1;
	private String xraySelectedTexture;
	private PackXrayService.ResourceCandidate xraySelectedCandidate;
	private PackXrayTextureCache.Preview xrayPreview;
	private boolean xrayRequested;
	private List<String> xrayNoteLines = List.of();
	private List<String> xrayChainLines = List.of();
	private int xrayLinesWidth = -1;
	private PackXrayService.BlockReport xrayLinesReport;

	private ClientBaseline receiptBaseline;
	private ClientBaseline receiptCurrent;
	private ReceiptDiff.Diff receiptDiff;
	private String receiptReport = "";
	private List<String> receiptReportLines = List.of();
	private int receiptReportWidth = -1;
	private String receiptBaselineTime = "";
	private String receiptCurrentVersions = "";
	private String receiptDiffSummary = "";

	public ControlHomeScreen(Screen previousScreen, ControlPage page) {
		super(Component.literal("Control"));
		this.previousScreen = previousScreen;
		this.page = page == null ? ControlPage.OVERVIEW : page;
	}

	public Screen previousScreen() {
		return previousScreen;
	}

	@Override
	protected void init() {
		wrapCache.clear();
		theme = UiTheme.current();
		int contentX = contentX();
		int contentW = contentWidth();
		int searchW = Math.max(76, Math.min(180, contentW / 3));
		int searchY = margin() + 13;
		searchBox = new EditBox(this.font, contentX + contentW - searchW + 9, searchY + 1, Math.max(40, searchW - 12), 12, Component.literal("Search"));
		searchBox.setBordered(false);
		searchBox.setTextColor(theme.text);
		searchBox.setTextColorUneditable(theme.muted);
		searchBox.setMaxLength(64);
		searchBox.setResponder(this::onSearchChanged);
		addRenderableWidget(searchBox);
		screenInfo = ScreenInspector.inspect(previousScreen);
		refreshEnvironment();
		refreshKeybindData();
		pageSwitchMillis = Util.getMillis();
		applyPageState();
	}

	private void applyPageState() {
		theme = UiTheme.current();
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
		keybindRebindTarget = null;
		selectedIndex = 0;
		scrollOffset = 0;
		pageScroll = 0;
		pageMaxScroll = 0;
		pageSwitchMillis = Util.getMillis();
		refreshCaches();
		refreshSelectedKeybindDetail();
		if (this.page == ControlPage.PACK_XRAY) {
			ensureXrayReport();
		} else if (this.page == ControlPage.PERFORMANCE) {
			updatePerfSnapshot(true);
			refreshPerfSessions();
		} else if (this.page == ControlPage.RECEIPT) {
			refreshReceipt();
		} else if (this.page == ControlPage.OVERVIEW) {
			updatePerfSnapshot(false);
			updateOverviewStrings();
		}
	}

	private void switchPage(ControlPage newPage) {
		if (this.page == newPage) {
			return;
		}
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.clearFeedback();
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
		pageScroll = 0;
		refreshCaches();
		refreshSelectedKeybindDetail();
	}

	private void refreshEnvironment() {
		environmentComponents = EnvironmentInfo.optionalComponents();
		rendererInfo = EnvironmentInfo.rendererInfo();
		optimizationMods = EnvironmentInfo.optimizationMods();
		environmentNotes = EnvironmentInfo.compatibilityNotes();
	}

	private void refreshKeybindData() {
		allKeybinds = KeybindCollector.collect(this.minecraft);
		conflictReport = KeybindInspector.analyze(allKeybinds);
		conflictKinds = conflictReport.kindByKey();
		List<KeybindConflict> active = new ArrayList<>(conflictReport.confirmed().size() + conflictReport.potential().size());
		active.addAll(conflictReport.confirmed());
		active.addAll(conflictReport.potential());
		conflicts = List.copyOf(active);
		contextConflicts = conflictReport.contextSeparated();
		conflictingKeys = conflictReport.activeKeyNames();
		configurableMods = ModMenuIntegration.configurableMods();
	}

	private void refreshCaches() {
		ControlClient control = ControlClient.getOrNull();
		if (control == null) {
			return;
		}
		allModules = control.modules().filter("");
		visibleModules = control.modules().filter(query(ControlPage.MODULES));
		visibleKeybinds = filterKeybinds(KeybindInspector.filter(allKeybinds, query(ControlPage.INSPECTOR)));
		if (this.page == ControlPage.QUICK_ACTIONS) {
			rebuildPalette();
		} else if (!paletteResults.isEmpty()) {
			paletteResults = List.of();
		}
		if (this.page == ControlPage.OVERVIEW && !query(ControlPage.OVERVIEW).isBlank()) {
			rebuildOverviewResults();
		} else if (!overviewResults.isEmpty()) {
			overviewResults = List.of();
		}
		int max = currentListSize() - 1;
		if (selectedIndex < 0) {
			selectedIndex = 0;
		}
		if (selectedIndex > max) {
			selectedIndex = Math.max(0, max);
		}
		updateOverviewStrings();
	}

	private List<KeybindEntry> filterKeybinds(List<KeybindEntry> base) {
		if (inspectorFilter == InspectorFilter.ALL) {
			return base;
		}
		List<KeybindEntry> result = new ArrayList<>();
		for (KeybindEntry entry : base) {
			ConflictKind kind = entry.unbound() ? null : conflictKinds.get(entry.boundKeyName());
			boolean keep = switch (inspectorFilter) {
				case ALL -> true;
				case CONFIRMED -> kind == ConflictKind.CONFIRMED;
				case POTENTIAL -> kind == ConflictKind.POTENTIAL;
				case CONTEXT -> kind == ConflictKind.CONTEXT_SEPARATED;
			};
			if (keep) {
				result.add(entry);
			}
		}
		return List.copyOf(result);
	}

	private void refreshSelectedKeybindDetail() {
		if (selectedIndex >= 0 && selectedIndex < visibleKeybinds.size()) {
			selectedKeybind = visibleKeybinds.get(selectedIndex);
			selectedSuggestions = KeybindInspector.suggestKeys(allKeybinds, selectedKeybind, 4);
			if (keybindRebindTarget != null && !keybindRebindTarget.equals(selectedKeybind)) {
				keybindRebindTarget = null;
			}
		} else {
			selectedKeybind = null;
			selectedSuggestions = List.of();
			keybindRebindTarget = null;
		}
	}

	private void rebuildOverviewResults() {
		ControlClient control = ControlClient.get();
		List<PaletteResult> results = new ArrayList<>();
		String q = query(ControlPage.OVERVIEW).trim();
		for (ControlModule module : allModules) {
			if (!matches(module.name(), q) && !matches(module.description(), q)) {
				continue;
			}
			final String moduleName = module.name();
			results.add(new PaletteResult("Module: " + module.name(), "Modules", module.description(), () -> {
				queries.put(ControlPage.MODULES, moduleName);
				switchPage(ControlPage.MODULES);
			}, false));
		}
		int actionCount = 0;
		for (QuickActionRegistry.Entry entry : control.actions().filter(q)) {
			if (actionCount++ >= 8) {
				break;
			}
			ActionSpec spec = entry.spec();
			results.add(new PaletteResult(spec.title(), spec.category(), spec.description(), entry.handler(), false));
		}
		int keyCount = 0;
		for (KeybindEntry entry : KeybindInspector.filter(allKeybinds, q)) {
			if (keyCount++ >= 5) {
				break;
			}
			results.add(new PaletteResult("Keybind: " + entry.name() + " - " + entry.boundKeyDisplay(),
					"Keybinds", entry.category() + " - " + entry.originOrUnknown(), () -> openInspectorFor(entry.name()), false));
		}
		overviewResults = List.copyOf(results);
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
						"Keybinds", entry.category() + " - " + entry.originOrUnknown(), () -> openInspectorFor(entry.name()), false));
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

	private static boolean matches(String value, String query) {
		return contains(value, query.toLowerCase(Locale.ROOT));
	}

	private static String authorsOf(ModMetadata metadata) {
		return metadata.getAuthors().stream().map(Person::getName).limit(3).collect(Collectors.joining(", "));
	}

	private void openInspectorFor(String keyName) {
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.clearFeedback();
		}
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
		return target == ControlPage.OVERVIEW || target == ControlPage.MODULES
				|| target == ControlPage.INSPECTOR || target == ControlPage.QUICK_ACTIONS;
	}

	private static String searchHint(ControlPage target) {
		return switch (target) {
			case OVERVIEW -> "Search Control";
			case MODULES -> "Search modules";
			case INSPECTOR -> "Filter keybinds";
			case QUICK_ACTIONS -> "Search actions";
			default -> "Search";
		};
	}

	private int currentListSize() {
		return switch (this.page) {
			case OVERVIEW -> query(ControlPage.OVERVIEW).isBlank() ? 0 : overviewResults.size();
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
		return this.width >= 420 ? 8 : 6;
	}

	private int sidebarWidth() {
		if (this.width < 360) {
			return Math.max(64, Math.min(92, this.width / 4));
		}
		return Math.max(92, Math.min(126, this.width / 4));
	}

	private int contentX() {
		return margin() + sidebarWidth() + 8;
	}

	private int contentWidth() {
		return Math.max(40, this.width - contentX() - margin());
	}

	private void hit(int x, int y, int w, int h, Runnable action) {
		if (w <= 0 || h <= 0) {
			return;
		}
		if (y + h <= bodyClipTop || y >= bodyClipBottom) {
			return;
		}
		hits.add(new Hit(x, y, w, h, bodyClipTop, bodyClipBottom, action));
	}

	private void rawHit(int x, int y, int w, int h, Runnable action) {
		if (w <= 0 || h <= 0) {
			return;
		}
		hits.add(new Hit(x, y, w, h, 0, this.height, action));
	}

	private boolean inside(int mouseX, int mouseY, int x, int y, int w, int h) {
		return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fillGradient(0, 0, this.width, this.height, theme == null ? UiDraw.BG_TOP : theme.backgroundTop,
				theme == null ? UiDraw.BG_BOTTOM : theme.backgroundBottom);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		if (theme == null) {
			theme = UiTheme.current();
		}
		hits.clear();
		int m = margin();
		int panelX = m;
		int panelY = m;
		int panelW = Math.max(120, this.width - m * 2);
		int panelH = Math.max(100, this.height - m * 2);
		int sidebarW = sidebarWidth();
		int contentX = panelX + sidebarW + 8;
		int contentW = Math.max(40, panelX + panelW - contentX - 8);
		int headerH = 42;
		int footerH = 12;
		int bodyX = contentX;
		int bodyY = panelY + headerH;
		int bodyW = contentW;
		int bodyH = Math.max(20, panelH - headerH - footerH);

		bodyClipTop = bodyY;
		bodyClipBottom = bodyY + bodyH;

		drawSidebar(g, panelX, panelY, sidebarW, panelH, mouseX, mouseY);
		drawHeader(g, contentX, panelY, contentW, mouseX, mouseY);

		switch (this.page) {
			case OVERVIEW -> drawOverviewPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case MODULES -> drawModulesPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case INSPECTOR -> drawInspectorPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case QUICK_ACTIONS -> drawQuickActionsPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case PACK_XRAY -> drawPackXrayPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case PERFORMANCE -> drawPerformancePage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case RECEIPT -> drawReceiptPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case SETTINGS -> drawSettingsPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case ABOUT -> drawAboutPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
		}

		drawFooter(g, contentX, panelY + panelH - 10, contentW);
		super.render(g, mouseX, mouseY, delta);
	}

	private void drawSidebar(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		UiDraw.card(g, x, y, w, h, theme.sidebar, theme.border);
		int pad = 7;
		UiDraw.icon(g, UiDraw.Icon.OVERVIEW, x + pad + 1, y + 10, 9, theme.accent);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "CONTROL", w - 32), x + pad + 14, y + 10, theme.accent, false);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "v" + control.modVersion(), w - pad * 2), x + pad + 1, y + 21, theme.faint, false);
		g.fill(x + pad, y + 32, x + w - pad, y + 33, theme.border);

		ControlPage[] pages = ControlPage.values();
		int navTop = y + 38;
		int footerSpace = h >= 150 ? 28 : 0;
		int navBottom = y + h - footerSpace;
		int available = Math.max(pages.length, navBottom - navTop);
		int itemGap = available >= pages.length * 16 ? 2 : 1;
		int itemH = Math.max(8, Math.min(22, (available - itemGap * (pages.length - 1)) / pages.length));
		int itemY = navTop;
		for (ControlPage candidate : pages) {
			if (itemY + itemH > navBottom) {
				break;
			}
			boolean selected = candidate == this.page;
			boolean hover = inside(mouseX, mouseY, x + 5, itemY, w - 10, itemH);
			if (selected) {
				UiDraw.rounded(g, x + 5, itemY, w - 10, itemH, theme.accentDim);
				g.fill(x + 6, itemY + 3, x + 8, itemY + itemH - 3, theme.accent);
			} else if (hover) {
				UiDraw.rounded(g, x + 5, itemY, w - 10, itemH, theme.panelAlt);
			}
			int textColor = selected ? theme.text : (hover ? theme.text : theme.muted);
			int iconColor = selected ? theme.accentText : (hover ? theme.text : theme.faint);
			int iconSize = itemH >= 18 ? 9 : 7;
			UiDraw.icon(g, pageIcon(candidate), x + 10, itemY + (itemH - iconSize) / 2, iconSize, iconColor);
			int labelX = x + 10 + iconSize + 5;
			String navLabel = candidate == ControlPage.PERFORMANCE ? "Performance" : candidate.title();
			g.drawString(this.font, UiDraw.ellipsize(this.font, navLabel, x + w - 4 - labelX),
					labelX, itemY + (itemH - 8) / 2, textColor, false);
			final ControlPage target = candidate;
			rawHit(x + 5, itemY, w - 10, itemH, () -> switchPage(target));
			itemY += itemH + itemGap;
		}
		if (h >= 150) {
			g.fill(x + pad, y + h - 23, x + w - pad, y + h - 22, theme.border);
			g.drawString(this.font, UiDraw.ellipsize(this.font, "MC " + control.minecraftVersion(), w - pad * 2),
					x + pad + 1, y + h - 19, theme.faint, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, "F10 or /control", w - pad * 2),
					x + pad + 1, y + h - 10, theme.muted, false);
		}
	}

	private static String moduleListSubtitle(ControlModule module) {
		return switch (module.id()) {
			case "input_scope" -> "Experimental input tracer";
			case "inspector" -> "Screens, keybinds, origins";
			case "quick_actions" -> "Searchable action palette";
			case "pack_xray" -> "Resource-pack block lookup";
			case "performance_lab" -> "Opt-in FPS and tick sampling";
			case "change_receipt" -> "Local mod and setting diff";
			default -> module.description();
		};
	}

	private static UiDraw.Icon pageIcon(ControlPage target) {
		return switch (target) {
			case OVERVIEW -> UiDraw.Icon.OVERVIEW;
			case MODULES -> UiDraw.Icon.MODULES;
			case INSPECTOR -> UiDraw.Icon.INSPECTOR;
			case QUICK_ACTIONS -> UiDraw.Icon.COMMAND;
			case PACK_XRAY -> UiDraw.Icon.CUBE;
			case PERFORMANCE -> UiDraw.Icon.PULSE;
			case RECEIPT -> UiDraw.Icon.RECEIPT;
			case SETTINGS -> UiDraw.Icon.GEAR;
			case ABOUT -> UiDraw.Icon.INFO;
		};
	}

	private void drawHeader(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
		String title = this.page.title();
					int titleMax = searchVisible && searchBox != null ? Math.max(40, searchBox.getX() - 12 - x - 8) : w;
		g.drawString(this.font, UiDraw.ellipsize(this.font, title, titleMax), x, y + 5, theme.text, false);
		g.drawString(this.font, UiDraw.ellipsize(this.font, this.page.subtitle(), titleMax), x, y + 17, theme.muted, false);
		int pageIndex = this.page.ordinal() + 1;
		if (!searchVisible) {
			String index = String.format(Locale.ROOT, "%02d / %02d", pageIndex, ControlPage.values().length);
			g.drawString(this.font, index, x + w - this.font.width(index), y + 8, theme.faint, false);
		}
		if (searchBox != null && searchVisible) {
			int sx = searchBox.getX();
			int sy = searchBox.getY();
			boolean focused = this.getFocused() == searchBox;
			UiDraw.card(g, sx - 13, sy - 4, searchBox.getWidth() + 20, 22, theme.panel, focused ? theme.accent : theme.border);
			UiDraw.icon(g, UiDraw.Icon.INSPECTOR, sx - 9, sy + 1, 8, focused ? theme.accentText : theme.faint);
			if (searchBox.getValue().isEmpty()) {
				g.drawString(this.font, UiDraw.ellipsize(this.font, searchHint(this.page), searchBox.getWidth()),
						sx, sy + 3, focused ? theme.muted : theme.faint, false);
			}
		}
		float progress = reducedMotion() ? 1.0F : Math.min(1.0F, (Util.getMillis() - pageSwitchMillis) / 180.0F);
		int underline = Math.max(8, (int) (42 * (1.0F - (float) Math.pow(1.0F - progress, 3))));
		g.fill(x, y + 40, x + Math.min(w, underline), y + 41, theme.accent);
	}

	private boolean reducedMotion() {
		ControlClient control = ControlClient.getOrNull();
		return control != null && control.config().reducedMotion;
	}

	private void drawFooter(GuiGraphics g, int x, int y, int w) {
		ControlClient control = ControlClient.get();
		String feedback = control.currentFeedback();
		if (feedback != null) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, feedback, w), x, y, theme.success, false);
			return;
		}
		if (control.configNotice() != null) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "Config: " + control.configNotice(), w), x, y, theme.warn, false);
			return;
		}
		String hint = "Ctrl+K palette   Tab focus   Up/Down select   Enter activate   Esc close";
		if (this.font.width(hint) > w) {
			hint = "Ctrl+K  Tab  Arrows  Enter  Esc";
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, hint, w), x, y, theme.faint, false);
	}

	private int beginScroll(GuiGraphics g, int x, int y, int w, int h) {
		g.enableScissor(x, y, x + w, y + h);
		return y - pageScroll;
	}

	private void endScroll(GuiGraphics g, int x, int y, int w, int h, int contentHeight) {
		g.disableScissor();
		int total = contentHeight + 8;
		pageMaxScroll = Math.max(0, total - h);
		if (pageScroll > pageMaxScroll) {
			pageScroll = pageMaxScroll;
		}
		if (pageScroll < 0) {
			pageScroll = 0;
		}
		if (pageMaxScroll > 0) {
			int barX = x + w + 3;
			int trackY = y + 1;
			int trackH = Math.max(8, h - 2);
			int thumbH = Math.max(12, (int) ((long) trackH * h / Math.max(1, total)));
			thumbH = Math.min(trackH, thumbH);
			int thumbY = trackY + (int) ((long) (trackH - thumbH) * pageScroll / Math.max(1, pageMaxScroll));
			UiDraw.rounded(g, barX, trackY, 3, trackH, theme.panelAlt);
			UiDraw.rounded(g, barX, thumbY, 3, thumbH, theme.accentDim);
		}
	}

	private void drawListScrollbar(GuiGraphics g, int x, int y, int h, int offset, int visible, int total) {
		if (total <= visible || h < 8) {
			return;
		}
		int thumbH = Math.max(10, (int) ((long) h * Math.max(1, visible) / total));
		thumbH = Math.min(h, thumbH);
		int max = total - visible;
		int thumbY = y + (int) ((long) (h - thumbH) * offset / Math.max(1, max));
		UiDraw.rounded(g, x, y, 3, h, theme.panelAlt);
		UiDraw.rounded(g, x, thumbY, 3, thumbH, theme.accentDim);
	}

	private boolean drawButton(GuiGraphics g, String label, int x, int y, int w, int h, int mouseX, int mouseY, boolean primary) {
		return drawButton(g, label, x, y, w, h, mouseX, mouseY, primary, true);
	}

	private boolean drawButton(GuiGraphics g, String label, int x, int y, int w, int h, int mouseX, int mouseY,
			boolean primary, boolean enabled) {
		boolean hover = enabled && inside(mouseX, mouseY, x, y, w, h);
		int fill;
		int border;
		int textColor = enabled ? theme.text : theme.faint;
		if (!enabled) {
			fill = theme.panelAlt;
			border = theme.border;
		} else if (primary) {
			fill = hover ? theme.accent : theme.accentDim;
			border = theme.accent;
		} else {
			fill = hover ? theme.buttonHover : theme.button;
			border = theme.borderStrong;
		}
		UiDraw.card(g, x, y, w, h, fill, border);
		g.drawString(this.font, UiDraw.ellipsize(this.font, label, w - 8), x + 4, y + (h - 8) / 2, textColor, false);
		return hover;
	}

	private List<String> cachedWrap(String text, int width) {
		int safeWidth = Math.max(1, width);
		String key = safeWidth + "|" + (text == null ? "" : text);
		List<String> cached = wrapCache.get(key);
		if (cached == null) {
			cached = List.copyOf(UiDraw.wrap(this.font, text, safeWidth));
			wrapCache.put(key, cached);
		}
		return cached;
	}

	private int drawWrapped(GuiGraphics g, String text, int x, int y, int width, int color, int bottom, int maxLines) {
		List<String> lines = cachedWrap(text, width);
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

	private int wrappedHeight(String text, int width) {
		return Math.max(1, cachedWrap(text, Math.max(20, width)).size()) * 10;
	}

	private int keyValueHeight(String key, String value, int width) {
		int prefixW = this.font.width(key + ": ");
		return Math.max(1, cachedWrap(value == null ? "" : value, Math.max(20, width - prefixW)).size()) * 10;
	}

	private void drawHotkeyRow(GuiGraphics g, int x, int y, int w, String label, String keyDisplay, HotkeyKind kind,
			int mouseX, int mouseY) {
		g.drawString(this.font, UiDraw.ellipsize(this.font, label, w), x, y, theme.text, false);
		int by = y + 11;
		int btnW = 54;
		int btnH = 15;
		int btnX = x + w - btnW;
		boolean rebinding = rebindTarget == kind;
		String display = rebinding ? "Press key or mouse... (Esc)" : keyDisplay;
		g.drawString(this.font, UiDraw.ellipsize(this.font, display, Math.max(20, w - btnW - 8)), x, by + 4,
				rebinding ? theme.warn : theme.accentText, false);
		drawButton(g, rebinding ? "Cancel" : "Rebind", btnX, by, btnW, btnH, mouseX, mouseY, false);
		hit(btnX, by, btnW, btnH, () -> {
			rebindTarget = rebinding ? null : kind;
			if (rebindTarget != null) {
				this.setFocused(null);
			} else if (searchBox != null && searchVisible) {
				this.setFocused(searchBox);
			}
		});
	}

	private void executePalette(PaletteResult result) {
		result.action().run();
		if (this.minecraft != null && this.minecraft.screen == this) {
			refreshCaches();
			refreshSelectedKeybindDetail();
		}
	}

	// PAGE_MODULES
	private void drawModulesPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		boolean twoCol = w >= 286;
		int listW = twoCol ? Math.min(220, Math.max(118, (int) (w * 0.45F))) : w;
		int listH = twoCol ? h : Math.max(56, Math.min(132, (int) (h * 0.48F)));
		UiDraw.card(g, x, y, listW, listH, theme.panel, theme.border);
		int pad = 5;
		int innerY = y + pad;
		int innerH = Math.max(12, listH - pad * 2);
		int rowH = Math.min(32, Math.max(26, innerH / Math.max(1, Math.max(1, visibleModules.size()))));
		boolean compactRows = rowH < 30;
		int visible = Math.max(1, innerH / rowH);
		visibleListRows = visible;
		clampScroll(visible);
		if (visibleModules.isEmpty()) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "No modules match this search.", listW - 18),
					x + 9, y + 10, theme.muted, false);
		} else {
			int end = Math.min(visibleModules.size(), scrollOffset + visible);
			g.enableScissor(x + 1, innerY, x + listW - 1, y + listH - 2);
			for (int i = scrollOffset; i < end; i++) {
				ControlModule module = visibleModules.get(i);
				int rowX = x + pad;
				int rowY = innerY + (i - scrollOffset) * rowH;
				int rowW = listW - pad * 2;
				boolean selected = i == selectedIndex;
				boolean hover = inside(mouseX, mouseY, rowX, rowY, rowW, rowH - 2);
				if (selected) {
					UiDraw.rounded(g, rowX, rowY, rowW, rowH - 2, theme.accentDim);
					g.fill(rowX + 2, rowY + 4, rowX + 4, rowY + rowH - 6, theme.accent);
				} else if (hover) {
					UiDraw.rounded(g, rowX, rowY, rowW, rowH - 2, theme.panelAlt);
				}
				int pillW = this.font.width(module.isEnabled() ? "ON" : "OFF") + 10;
				int pillX = rowX + rowW - pillW - 5;
				int pillY = rowY + (compactRows ? 4 : 6);
				int textW = Math.max(24, pillX - rowX - 12);
				boolean showBadge = module.experimental() && rowW >= 176;
				String nameLabel = UiDraw.ellipsize(this.font, module.name(), textW - (showBadge ? UiDraw.badgeWidth(this.font, "Experimental") + 5 : 0));
				g.drawString(this.font, nameLabel, rowX + 9, rowY + (compactRows ? 3 : 5), theme.text, false);
				if (showBadge) {
					UiDraw.badge(g, this.font, "Experimental", rowX + 9 + this.font.width(nameLabel) + 4, rowY + 4, theme.warn, 0x33352A12);
				}
				g.drawString(this.font, UiDraw.ellipsize(this.font, moduleListSubtitle(module), textW), rowX + 9, rowY + (compactRows ? 13 : 17), theme.muted, false);
				int pillBg = module.isEnabled() ? 0x334CC38A : theme.panelAlt;
				int pillFg = module.isEnabled() ? theme.success : theme.muted;
				UiDraw.rounded(g, pillX, pillY, pillW, 12, pillBg);
				g.drawString(this.font, module.isEnabled() ? "ON" : "OFF", pillX + 5, pillY + 2, pillFg, false);
				final int index = i;
				hit(rowX, rowY, rowW, rowH - 2, () -> {
					selectedIndex = index;
					if (searchBox != null && searchVisible) {
						this.setFocused(searchBox);
					}
				});
				hit(pillX, pillY, pillW, 12, () -> {
					selectedIndex = index;
					control.toggleModule(module);
					refreshCaches();
					updatePerfSnapshot(false);
				});
			}
			g.disableScissor();
			drawListScrollbar(g, x + listW - 5, innerY, innerH - 2, scrollOffset, visible, visibleModules.size());
		}

		int detailX = twoCol ? x + listW + 8 : x;
		int detailY = twoCol ? y : y + listH + 8;
		int detailW = twoCol ? w - listW - 8 : w;
		int detailH = twoCol ? h : Math.max(0, h - listH - 8);
		if (detailW <= 24 || detailH <= 24) {
			return;
		}
		UiDraw.card(g, detailX, detailY, detailW, detailH, theme.panel, theme.border);
		ControlModule selected = selectedModule();
		if (selected == null) {
			g.drawString(this.font, "Select a module to view details.", detailX + 9, detailY + 9, theme.muted, false);
			return;
		}
		int tx = detailX + 9;
		int ty = detailY + 8;
		int tw = detailW - 18;
		int bottom = detailY + detailH - 8;
		boolean hotkeyModule = selected == control.inputScopeModule();
		int controlsHeight = 12 + 17 + 7 + (hotkeyModule ? 29 : 0);
		int controlsY = bottom - controlsHeight;
		if (controlsY < detailY + 22) {
			controlsY = detailY + 22;
		}
		int textBottom = Math.max(ty + 10, controlsY - 4);
		boolean showBadge = selected.experimental() && tw > 110;
		int badgeW = UiDraw.badgeWidth(this.font, "Experimental");
		boolean badgeSameLine = !showBadge || this.font.width(selected.name()) + 6 + badgeW <= tw;
		String detailName = UiDraw.ellipsize(this.font, selected.name(), badgeSameLine && showBadge ? tw - badgeW - 6 : tw);
		g.drawString(this.font, detailName, tx, ty, theme.text, false);
		if (showBadge && badgeSameLine) {
			UiDraw.badge(g, this.font, "Experimental", tx + this.font.width(detailName) + 5, ty, theme.warn, 0x33352A12);
		}
		ty += 11;
		if (showBadge && !badgeSameLine && ty + 10 <= textBottom) {
			UiDraw.badge(g, this.font, "Experimental", tx, ty, theme.warn, 0x33352A12);
			ty += 12;
		}
		ty = drawWrapped(g, selected.description(), tx, ty, tw, theme.muted, textBottom, 4);
		ty = Math.min(ty + 4, controlsY);
		String status = selected.isEnabled() ? "Status: Enabled" : "Status: Disabled";
		if (ty + 10 <= bottom) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, status, tw), tx, ty,
					selected.isEnabled() ? theme.success : theme.muted, false);
			ty += 11;
		}
		if (ty + 10 <= bottom && selected == control.performanceLabModule()) {
			String sampling = control.performanceLab().isActive() ? "Sampling: Active (bounded, opt-in)" : "Sampling: Off";
			g.drawString(this.font, UiDraw.ellipsize(this.font, sampling, tw), tx, ty,
					control.performanceLab().isActive() ? theme.accentText : theme.muted, false);
			ty += 10;
		} else if (ty + 10 <= bottom && selected == control.changeReceiptModule()) {
			String base = control.changeReceipt().hasBaseline() ? "Baseline: Saved locally" : "Baseline: Not saved yet";
			g.drawString(this.font, UiDraw.ellipsize(this.font, base, tw), tx, ty,
					control.changeReceipt().hasBaseline() ? theme.success : theme.muted, false);
			ty += 10;
		} else if (ty + 10 <= bottom && selected == control.packXrayModule()) {
			String info = "Backend: resource-pack models and textures";
			g.drawString(this.font, UiDraw.ellipsize(this.font, info, tw), tx, ty, theme.muted, false);
			ty += 10;
		} else if (ty + 10 <= bottom && selected == control.inspectorModule()) {
			String info = conflictReport.confirmed().size() + " confirmed, " + conflictReport.potential().size()
					+ " potential, " + conflictReport.contextSeparated().size() + " context";
			g.drawString(this.font, UiDraw.ellipsize(this.font, info, tw), tx, ty, theme.muted, false);
			ty += 10;
		}
		ty = Math.min(ty + 2, controlsY);
		int btnW = Math.min(132, tw);
		int btnH = 17;
		if (ty + btnH > bottom) {
			return;
		}
		drawButton(g, selected.isEnabled() ? "Disable module" : "Enable module", tx, ty, btnW, btnH, mouseX, mouseY, !selected.isEnabled());
		hit(tx, ty, btnW, btnH, () -> {
			control.toggleModule(selected);
			refreshCaches();
			updatePerfSnapshot(false);
		});
		ty += btnH + 8;
		if (hotkeyModule && ty + 27 <= bottom) {
			drawHotkeyRow(g, tx, ty, tw, "Arm hotkey", control.inputScopeKeyMapping().getTranslatedKeyMessage().getString(),
					HotkeyKind.INPUT_SCOPE, mouseX, mouseY);
		}
	}

	// PAGE_INSPECTOR
	private void drawInspectorPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		if (!control.inspectorModule().isEnabled()) {
			UiDraw.card(g, x, y, w, h, theme.panel, theme.border);
			drawWrapped(g, "Inspector is disabled. Enable it on the Modules page to inspect screens and keybinds.",
					x + 10, y + 10, w - 20, theme.muted, y + h - 8, 4);
			return;
		}
		boolean twoCol = w >= 280;
		int leftW = twoCol ? Math.max(104, Math.min(158, (int) (w * 0.37F))) : w;
		int leftH = twoCol ? h : Math.min(96, Math.max(62, (int) (h * 0.36F)));
		int rightX = twoCol ? x + leftW + 8 : x;
		int rightY = twoCol ? y : y + leftH + 8;
		int rightW = twoCol ? w - leftW - 8 : w;
		int rightH = twoCol ? h : Math.max(0, h - leftH - 8);
		drawInspectorSidePanel(g, x, y, leftW, leftH, control);
		if (rightH <= 28) {
			return;
		}
		UiDraw.card(g, rightX, rightY, rightW, rightH, theme.panel, theme.border);
		int rx = rightX + 7;
		int ry = rightY + 6;
		int rw = rightW - 14;
		int rBottom = rightY + rightH - 6;
		int filterW = Math.min(78, Math.max(54, rw / 2));
		int filterX = rx + rw - filterW;
		String title = "Keybinds " + visibleKeybinds.size() + "/" + allKeybinds.size();
		g.drawString(this.font, UiDraw.ellipsize(this.font, title, Math.max(20, filterX - rx - 4)), rx, ry + 3,
				conflicts.isEmpty() ? theme.success : theme.text, false);
		drawButton(g, "Filter: " + inspectorFilter.label, filterX, ry, filterW, 13, mouseX, mouseY, false);
		hit(filterX, ry, filterW, 13, () -> {
			inspectorFilter = inspectorFilter.next();
			selectedIndex = 0;
			scrollOffset = 0;
			refreshCaches();
			refreshSelectedKeybindDetail();
		});
		ry += 15;
		String summary = conflictReport.confirmed().size() + " confirmed  |  " + conflictReport.potential().size()
				+ " potential  |  " + conflictReport.contextSeparated().size() + " context";
		int summaryColor = conflicts.isEmpty() ? theme.muted : theme.warn;
		if (this.font.width(summary) <= rw) {
			g.drawString(this.font, summary, rx, ry, summaryColor, false);
			ry += 10;
		} else {
			g.drawString(this.font, conflictReport.confirmed().size() + " confirmed  |  "
					+ conflictReport.potential().size() + " potential", rx, ry, summaryColor, false);
			ry += 10;
			g.drawString(this.font, conflictReport.contextSeparated().size() + " context-separated", rx, ry, theme.muted, false);
			ry += 10;
		}
		int listTop = ry + 2;
		int detailH = Math.min(50, Math.max(0, rightH - 60));
		int detailY = rightY + rightH - detailH - 5;
		int listBottom = (detailH > 0 ? detailY - 4 : rBottom);
		int listH = Math.max(8, listBottom - listTop);
		boolean compactRows = listH < 50;
		int rowH = compactRows ? 14 : 21;
		int visible = Math.max(1, listH / rowH);
		visibleListRows = visible;
		clampScroll(visible);
		if (visibleKeybinds.isEmpty()) {
			String empty = allKeybinds.isEmpty() ? "No keybinds found." : "No keybinds match this query or filter.";
			g.drawString(this.font, UiDraw.ellipsize(this.font, empty, rw), rx, listTop + 1, theme.muted, false);
		} else {
			g.enableScissor(rx - 1, listTop, rx + rw + 1, listBottom);
			int end = Math.min(visibleKeybinds.size(), scrollOffset + visible);
			for (int i = scrollOffset; i < end; i++) {
				KeybindEntry entry = visibleKeybinds.get(i);
				int rowY = listTop + (i - scrollOffset) * rowH;
				boolean selected = i == selectedIndex;
				boolean hover = inside(mouseX, mouseY, rx, rowY, rw, rowH - 1);
				ConflictKind kind = entry.unbound() ? null : conflictKinds.get(entry.boundKeyName());
				if (selected) {
					UiDraw.rounded(g, rx, rowY, rw, rowH - 1, theme.accentDim);
				} else if (hover) {
					UiDraw.rounded(g, rx, rowY, rw, rowH - 1, theme.panelAlt);
				}
				int markerColor = kind == ConflictKind.CONFIRMED ? theme.warn
						: (kind == ConflictKind.POTENTIAL ? theme.accentText
						: (kind == ConflictKind.CONTEXT_SEPARATED ? theme.faint : theme.success));
				g.fill(rx + 3, rowY + (rowH - 9) / 2, rx + 5, rowY + (rowH - 9) / 2 + 6, markerColor);
				String display = entry.boundKeyDisplay();
				int displayW = this.font.width(display);
				int nameMax = Math.max(20, rw - displayW - 16);
				String label = (kind == ConflictKind.CONFIRMED ? "! " : (kind == ConflictKind.CONTEXT_SEPARATED ? "~ " : "")) + entry.name();
				g.drawString(this.font, UiDraw.ellipsize(this.font, label, nameMax), rx + 8, rowY + 3,
						kind == ConflictKind.CONFIRMED ? theme.warn : theme.text, false);
				g.drawString(this.font, display, rx + rw - displayW - 4, rowY + 3,
						entry.unbound() ? theme.faint : theme.accentText, false);
				if (!compactRows) {
					g.drawString(this.font, UiDraw.ellipsize(this.font, entry.category() + " - " + entry.originOrUnknown(), nameMax + 10),
							rx + 8, rowY + 12, theme.muted, false);
				}
				final int index = i;
				hit(rx, rowY, rw, rowH - 1, () -> {
					selectedIndex = index;
					keybindRebindTarget = null;
					refreshSelectedKeybindDetail();
					if (searchBox != null && searchVisible) {
						this.setFocused(searchBox);
					}
				});
			}
			g.disableScissor();
			drawListScrollbar(g, rightX + rightW - 5, listTop, Math.max(8, listBottom - listTop - 2), scrollOffset, visible, visibleKeybinds.size());
		}
		if (detailH >= 20) {
			drawInspectorDetail(g, rx, detailY, rw, detailH, mouseX, mouseY);
		}
	}

	private void drawInspectorDetail(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		UiDraw.card(g, x, y, w, h, theme.panelAlt, theme.border);
		int tx = x + 6;
		int tw = w - 12;
		int bottom = y + h - 4;
		if (selectedKeybind == null) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "Up/Down to select a keybind.", tw), tx, y + 5, theme.muted, false);
			return;
		}
		KeybindEntry entry = selectedKeybind;
		String keyDisplay = entry.boundKeyDisplay();
		int keyW = this.font.width(keyDisplay);
		g.drawString(this.font, UiDraw.ellipsize(this.font, entry.name(), Math.max(20, tw - keyW - 6)), tx, y + 4, theme.text, false);
		g.drawString(this.font, keyDisplay, x + w - keyW - 6, y + 4, theme.accentText, false);
		if (h < 32) {
			return;
		}
		String line2 = entry.category() + "  |  " + entry.originOrUnknown();
		g.drawString(this.font, UiDraw.ellipsize(this.font, line2, tw), tx, y + 14, theme.muted, false);
		if (h < 44) {
			return;
		}
		int controlY = y + h - 19;
		if (keybindRebindTarget != null) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "Press key or mouse... (Esc)", tw), tx, controlY + 4, theme.warn, false);
			return;
		}
		int buttonW = 44;
		drawButton(g, "Rebind", tx, controlY, buttonW, 14, mouseX, mouseY, false);
		hit(tx, controlY, buttonW, 14, () -> {
			keybindRebindTarget = entry;
			this.setFocused(null);
		});
		int chipX = tx + buttonW + 6;
		int limitX = x + w - 6;
		if (selectedSuggestions.isEmpty()) {
			if (chipX + 30 <= limitX && controlY + 9 <= bottom) {
				g.drawString(this.font, "No free keys", chipX, controlY + 3, theme.faint, false);
			}
			return;
		}
		for (KeybindInspector.KeySuggestion suggestion : selectedSuggestions) {
			int chipW = this.font.width(suggestion.display()) + 8;
			if (chipX + chipW > limitX) {
				break;
			}
			boolean hover = inside(mouseX, mouseY, chipX, controlY, chipW, 14);
			UiDraw.card(g, chipX, controlY, chipW, 14, hover ? theme.accentDim : theme.button, theme.borderStrong);
			g.drawString(this.font, suggestion.display(), chipX + 4, controlY + 3, theme.accentText, false);
			final String keyName = suggestion.keyName();
			hit(chipX, controlY, chipW, 14, () -> {
				try {
					rebindSelectedTo(entry, InputConstants.getKey(keyName));
				} catch (RuntimeException ignored) {
					ControlClient.get().setFeedback("That suggested key is not available.");
				}
			});
			chipX += chipW + 3;
		}
	}

	private void drawInspectorSidePanel(GuiGraphics g, int x, int y, int w, int h, ControlClient control) {
		UiDraw.card(g, x, y, w, h, theme.panel, theme.border);
		int tx = x + 8;
		int ty = y + 7;
		int tw = w - 16;
		int bottom = y + h - 7;
		List<String> routeLines = new ArrayList<>();
		if (tw >= 130) {
			appendWrapped(routeLines, "Gameplay: KeyMapping > action", tw);
			appendWrapped(routeLines, "Space/E observed; F/Q not", tw);
			appendWrapped(routeLines, "Screen: screen input handler", tw);
			appendWrapped(routeLines, "Text entry clears trace", tw);
		} else {
			for (String compactLine : new String[]{"Game: keymap", "> action", "Space/E seen", "F/Q unseen", "Screen: screen", "Text: cleared"}) {
				appendWrapped(routeLines, compactLine, tw);
			}
		}
		int routeBlockH = 11 + routeLines.size() * 10 + 10 + 2;
		int routeTop = Math.max(y + 20, bottom - routeBlockH);
		g.drawString(this.font, "Previous screen", tx, ty, theme.accent, false);
		ty += 11;
		if (screenInfo == null) {
			drawWrapped(g, "No screen was open before Control Home.", tx, ty, tw, theme.muted, routeTop - 3, 2);
		} else {
			String title = screenInfo.title();
			if (title != null && !title.isBlank() && ty + 9 <= routeTop - 3) {
				g.drawString(this.font, UiDraw.ellipsize(this.font, title, tw), tx, ty, theme.text, false);
				ty += 9;
			}
			if (ty + 9 <= routeTop - 3) {
				g.drawString(this.font, UiDraw.ellipsize(this.font, screenInfo.simpleClassName(), tw), tx, ty, theme.muted, false);
				ty += 9;
			}
			if (ty + 9 <= routeTop - 3) {
				g.drawString(this.font, UiDraw.ellipsize(this.font, screenInfo.source(), tw), tx, ty, theme.accentText, false);
				ty += 9;
			}
			if (ty + 9 <= routeTop - 3) {
				g.drawString(this.font, "Widgets: " + screenInfo.widgets().size(), tx, ty, theme.muted, false);
				ty += 9;
			}
			int shown = 0;
			if (h >= 200) {
				for (ScreenInspector.WidgetInfo widget : screenInfo.widgets()) {
					if (ty + 9 > routeTop - 3 || shown >= 4) {
						break;
					}
					String label = widget.label() == null || widget.label().isBlank() ? "" : " - " + widget.label();
					g.drawString(this.font, UiDraw.ellipsize(this.font, "- " + widget.type() + label, tw), tx, ty, theme.faint, false);
					ty += 9;
					shown++;
				}
			}
		}
		if (routeTop > y + 18) {
			g.fill(tx, routeTop - 4, tx + tw, routeTop - 3, theme.border);
		}
		int ry = routeTop;
		String routeHeading = tw >= 110 ? "Input Scope routes" : "Input routes";
		g.drawString(this.font, UiDraw.ellipsize(this.font, routeHeading, tw), tx, ry, theme.accent, false);
		ry += 11;
		for (String line : routeLines) {
			if (ry + 9 > bottom) {
				break;
			}
			g.drawString(this.font, line, tx, ry, theme.muted, false);
			ry += 10;
		}
		if (ry + 9 <= bottom) {
			String state;
			if (!control.inputScopeModule().isEnabled()) {
				state = "Scope: disabled";
			} else if (control.inputScope().isArmed()) {
				state = "Scope: armed";
			} else if (control.inputScope().lastTrace() != null) {
				state = "Trace: " + control.inputScope().lastTrace().key().label()
						+ (control.inputScope().lastTrace().gameplayContext() ? " (Game)" : " (Screen)");
			} else {
				state = "Scope: idle";
			}
			g.drawString(this.font, UiDraw.ellipsize(this.font, state, tw), tx, ry, theme.accentText, false);
		}
	}

	private void appendWrapped(List<String> out, String text, int width) {
		for (String line : cachedWrap(text, Math.max(20, width))) {
			out.add(line);
		}
	}

	private int drawKeyValue(GuiGraphics g, String key, String value, int x, int y, int w, int bottom, int color) {
		if (y + 9 > bottom) {
			return y;
		}
		String prefix = key + ": ";
		int prefixW = this.font.width(prefix);
		g.drawString(this.font, prefix, x, y, theme.muted, false);
		List<String> lines = cachedWrap(value == null ? "" : value, Math.max(20, w - prefixW));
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

	// PAGE_QUICK_ACTIONS
	private void drawQuickActionsPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		UiDraw.card(g, x, y, w, h, theme.panel, theme.border);
		if (!control.quickActionsModule().isEnabled()) {
			drawWrapped(g, "Quick Actions is disabled. Enable it on the Modules page to search actions and settings.",
					x + 10, y + 10, w - 20, theme.muted, y + h - 8, 4);
			return;
		}
		int tx = x + 8;
		int listTop = y + 8;
		int detailH = 22;
		int listBottom = y + h - detailH - 4;
		int rowH = 24;
		int visible = Math.max(1, (listBottom - listTop) / rowH);
		visibleListRows = visible;
		clampScroll(visible);
		if (paletteResults.isEmpty()) {
			drawWrapped(g, "No results. Try \"video\", \"key\", \"sodium\" or a mod name.",
					x + 10, y + 10, w - 20, theme.muted, listBottom, 4);
		} else {
			int rowW = w - 16;
			g.enableScissor(tx, listTop, tx + rowW, listBottom);
			int end = Math.min(paletteResults.size(), scrollOffset + visible);
			for (int i = scrollOffset; i < end; i++) {
				PaletteResult result = paletteResults.get(i);
				int rowY = listTop + (i - scrollOffset) * rowH;
				if (rowY + rowH > listBottom) {
					break;
				}
				boolean selected = i == selectedIndex;
				boolean hover = inside(mouseX, mouseY, tx, rowY, rowW, rowH - 2);
				if (selected) {
					UiDraw.rounded(g, tx, rowY, rowW, rowH - 2, theme.accentDim);
					g.fill(tx + 2, rowY + 4, tx + 4, rowY + rowH - 6, theme.accent);
				} else if (hover) {
					UiDraw.rounded(g, tx, rowY, rowW, rowH - 2, theme.panelAlt);
				}
				String category = result.category();
				int catW = this.font.width(category);
				int titleMax = Math.max(30, rowW - catW - 20);
				g.drawString(this.font, UiDraw.ellipsize(this.font, result.title(), titleMax), tx + 9, rowY + 3, theme.text, false);
				g.drawString(this.font, category, tx + rowW - catW - 6, rowY + 3,
						result.infoOnly() ? theme.muted : theme.accentText, false);
				g.drawString(this.font, UiDraw.ellipsize(this.font, result.description(), rowW - 18), tx + 9, rowY + 13, theme.muted, false);
				final int index = i;
				final PaletteResult captured = result;
				hit(tx, rowY, rowW, rowH - 2, () -> {
					selectedIndex = index;
					executePalette(captured);
				});
			}
			g.disableScissor();
			drawListScrollbar(g, x + w - 6, listTop, Math.max(8, listBottom - listTop - 2), scrollOffset, visible, paletteResults.size());
		}
		String detail = "No results";
		if (!paletteResults.isEmpty() && selectedIndex >= 0 && selectedIndex < paletteResults.size()) {
			PaletteResult selected = paletteResults.get(selectedIndex);
			detail = selected.description() + (selected.infoOnly() ? " (information only)" : "");
		}
		g.fill(tx, y + h - detailH - 1, tx + w - 16, y + h - detailH, theme.border);
		g.drawString(this.font, UiDraw.ellipsize(this.font, detail, w - 20), x + 10, y + h - 15, theme.muted, false);
	}

	// PAGE_SETTINGS
	private void drawSettingsPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int hotkeyCardH = 88;
		UiDraw.card(g, x, cy, w, hotkeyCardH, theme.panel, theme.border);
		int tx = x + 9;
		int tw = w - 18;
		g.drawString(this.font, "Hotkeys", tx, cy + 7, theme.accent, false);
		int row1Y = cy + 20;
		int row2Y = cy + 48;
		drawHotkeyRow(g, tx, row1Y, tw, "Control Home hotkey",
				control.controlKeyMapping().getTranslatedKeyMessage().getString(), HotkeyKind.CONTROL_HOME, mouseX, mouseY);
		drawHotkeyRow(g, tx, row2Y, tw, "Input Scope arm hotkey",
				control.inputScopeKeyMapping().getTranslatedKeyMessage().getString(), HotkeyKind.INPUT_SCOPE, mouseX, mouseY);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Default F10. /control always works.", tw),
										tx, cy + 77, theme.muted, false);
		cy += hotkeyCardH + 7;

		int appearanceH = 80;
		UiDraw.card(g, x, cy, w, appearanceH, theme.panel, theme.border);
		g.drawString(this.font, "Appearance", tx, cy + 7, theme.accent, false);
		g.drawString(this.font, "Accent", tx, cy + 23, theme.text, false);
		int swatchX = tx + 40;
		for (AccentPalette palette : AccentPalette.values()) {
			int swatchY = cy + 20;
			boolean active = palette == theme.palette;
			boolean hover = inside(mouseX, mouseY, swatchX - 1, swatchY - 1, 15, 15);
			UiDraw.rounded(g, swatchX - 1, swatchY - 1, 15, 15, active ? theme.text : (hover ? theme.borderStrong : theme.border));
			UiDraw.rounded(g, swatchX, swatchY, 13, 13, palette.accent());
			final String key = palette.key();
			hit(swatchX - 1, swatchY - 1, 15, 15, () -> {
				control.setAccentColor(key);
				theme = UiTheme.current();
				control.setFeedback("Accent color: " + palette.label());
			});
			swatchX += 17;
		}
		if (swatchX + 10 <= tx + tw) {
			g.drawString(this.font, theme.palette.label(), swatchX + 2, cy + 23, theme.accentText, false);
		}
		g.drawString(this.font, "Reduced motion", tx, cy + 43, theme.text, false);
		boolean reduced = control.config().reducedMotion;
		int toggleW = 34;
		int toggleX = tx + 76;
		drawButton(g, reduced ? "ON" : "OFF", toggleX, cy + 38, toggleW, 14, mouseX, mouseY, reduced);
		hit(toggleX, cy + 38, toggleW, 14, () -> {
			control.setReducedMotion(!control.config().reducedMotion);
			control.setFeedback("Reduced motion: " + (control.config().reducedMotion ? "ON" : "OFF"));
		});
		drawWrapped(g, "Dark theme only. Page animation is skipped when reduced motion is on.",
				tx, cy + 57, tw, theme.muted, cy + appearanceH - 4, 2);
		cy += appearanceH + 7;

		ControlConfig config = control.config();
		int configH = 58;
		UiDraw.card(g, x, cy, w, configH, theme.panel, theme.border);
		g.drawString(this.font, "Configuration - version " + config.configVersion, tx, cy + 7, theme.accent, false);
		int ky = cy + 20;
		int kbottom = cy + configH - 5;
		ky = drawKeyValue(g, "File", "config/control.json", tx, ky, tw, kbottom, theme.text);
		ky = drawKeyValue(g, "Status", control.configNotice() == null ? "OK" : control.configNotice(), tx, ky, tw, kbottom,
				control.configNotice() == null ? theme.success : theme.warn);
		drawKeyValue(g, "Storage", "Atomic saves; bad files are backed up as .corrupt", tx, ky, tw, kbottom, theme.muted);
		cy += configH;
		endScroll(g, x, y, w, h, cy - y0);
	}

	// PAGE_ABOUT
	private void drawAboutPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 10;
		int tw = w - 20;
		String heroIntro = "No accounts, telemetry, backend, relay or paid APIs. Fabric API is the only additional required dependency.";
		int heroH = 34 + wrappedHeight(heroIntro, tw) + 6;
		UiDraw.card(g, x, cy, w, heroH, theme.panel, theme.border);
		UiDraw.icon(g, UiDraw.Icon.OVERVIEW, tx, cy + 9, 9, theme.accent);
		g.drawString(this.font, "Control " + control.modVersion(), tx + 14, cy + 9, theme.text, false);
		String tagline = "Independent client-side Fabric mod";
		g.drawString(this.font, UiDraw.ellipsize(this.font, tagline, tw), tx, cy + 22, theme.accentText, false);
		int ty = cy + 34;
		drawWrapped(g, heroIntro, tx, ty, tw, theme.muted, cy + heroH - 4, 8);
		cy += heroH + 7;

		String launcher = EnvironmentInfo.launcherLabel();
		String modpack = EnvironmentInfo.modpackLabel();
		String renderer = EnvironmentInfo.rendererSummary(rendererInfo);
		String gpu = rendererInfo.vendor() + ("Unknown".equals(rendererInfo.version()) ? "" : " - " + rendererInfo.version());
		String graphics = "Graphics: " + gpu + ". Shader-pack and renderer-mod state are not inferred.";
		String compatNotes = environmentNotes.isEmpty() ? "" : "Compatibility notes: " + String.join(" ", environmentNotes);
		int compatNotesH = environmentNotes.isEmpty() ? 0 : wrappedHeight(compatNotes, tw);
		int envH = 19 + keyValueHeight("Launcher", launcher, tw) + keyValueHeight("Modpack", modpack, tw)
				+ keyValueHeight("Renderer", renderer, tw) + wrappedHeight(graphics, tw) + compatNotesH + 6;
		UiDraw.card(g, x, cy, w, envH, theme.panel, theme.border);
		g.drawString(this.font, "Environment", tx, cy + 7, theme.accent, false);
		int ey = cy + 19;
		int ebottom = cy + envH - 4;
		ey = drawKeyValue(g, "Launcher", launcher, tx, ey, tw, ebottom, theme.muted);
		ey = drawKeyValue(g, "Modpack", modpack, tx, ey, tw, ebottom, theme.muted);
		ey = drawKeyValue(g, "Renderer", renderer, tx, ey, tw, ebottom, theme.text);
		ey = drawWrapped(g, graphics, tx, ey, tw, theme.muted, ebottom, 6);
		if (!environmentNotes.isEmpty()) {
			drawWrapped(g, compatNotes, tx, ey, tw, theme.warn, ebottom, 6);
		}
		cy += envH + 7;

		String componentsNote = "Integrations are guarded and never required. Modpack components are shown separately; Control does not guess modpack identity.";
		int compH = 19 + environmentComponents.size() * 11 + 2 + wrappedHeight(componentsNote, tw) + 5;
		UiDraw.card(g, x, cy, w, compH, theme.panel, theme.border);
		g.drawString(this.font, "Optional components", tx, cy + 7, theme.accent, false);
		int py = cy + 19;
		for (EnvironmentInfo.ComponentInfo component : environmentComponents) {
			boolean detected = component.detected();
			String line = component.name() + ": " + (detected ? "detected " + component.version() : "not detected (optional)");
			g.drawString(this.font, UiDraw.ellipsize(this.font, line, tw), tx, py, detected ? theme.success : theme.muted, false);
			py += 11;
		}
		drawWrapped(g, componentsNote, tx, py + 2, tw, theme.muted, cy + compH - 4, 6);
		cy += compH + 7;

		String versions = "Minecraft " + control.minecraftVersion() + " - Fabric Loader " + control.loaderVersion();
		String deps = "Fabric API " + EnvironmentInfo.fabricApiVersion() + " (required) - Java 21 - MIT License - client-side only";
		int techH = 19 + keyValueHeight("Versions", versions, tw) + keyValueHeight("Dependencies", deps, tw) + 7;
		UiDraw.card(g, x, cy, w, techH, theme.panel, theme.border);
		g.drawString(this.font, "Technical", tx, cy + 7, theme.accent, false);
		int ky = cy + 19;
		int kbottom = cy + techH - 4;
		ky = drawKeyValue(g, "Versions", versions, tx, ky, tw, kbottom, theme.text);
		drawKeyValue(g, "Dependencies", deps, tx, ky, tw, kbottom, theme.muted);
		cy += techH;
		if (control.configNotice() != null) {
			cy += 4;
			cy = drawWrapped(g, "Config: " + control.configNotice(), tx, cy, tw, theme.warn, cy + 30, 2);
		}
		endScroll(g, x, y, w, h, cy - y0);
	}

	// PAGE_OVERVIEW
	private void drawOverviewPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 10;
		int tw = w - 20;
		int heroH = 44;
		UiDraw.card(g, x, cy, w, heroH, theme.panel, theme.border);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Control at a glance", tw - 50), tx, cy + 9, theme.text, false);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Local overview. No telemetry.", tw - 50), tx, cy + 22, theme.muted, false);
		String version = "v" + control.modVersion();
		int versionW = this.font.width(version);
		if (w >= 190) {
			UiDraw.badge(g, this.font, version, x + w - versionW - 14, cy + 9, theme.accentText, theme.accentDim);
		}
		cy += heroH + 6;

		if (!query(ControlPage.OVERVIEW).isBlank()) {
			int count = overviewResults.size();
			int rows = Math.max(1, count);
			int cardH = 26 + rows * 24 + (count == 0 ? 4 : 6);
			UiDraw.card(g, x, cy, w, cardH, theme.panel, theme.border);
			String header = count == 0 ? "No results" : "Search results (" + count + ")";
			g.drawString(this.font, UiDraw.ellipsize(this.font, header, tw), tx, cy + 7, theme.accent, false);
			if (count == 0) {
				drawWrapped(g, "Try a module, action, mod or keybind name.", tx, cy + 20, tw, theme.muted, cy + cardH - 4, 2);
			} else {
				int listTop = cy + 20;
				for (int i = 0; i < count; i++) {
					PaletteResult result = overviewResults.get(i);
					int rowY = listTop + i * 24;
					boolean selected = i == selectedIndex;
					boolean hover = inside(mouseX, mouseY, tx, rowY, tw, 22);
					if (selected) {
						UiDraw.rounded(g, tx, rowY, tw, 22, theme.accentDim);
						g.fill(tx + 2, rowY + 4, tx + 4, rowY + 18, theme.accent);
					} else if (hover) {
						UiDraw.rounded(g, tx, rowY, tw, 22, theme.panelAlt);
					}
					String category = result.category();
					int catW = this.font.width(category);
					g.drawString(this.font, UiDraw.ellipsize(this.font, result.title(), Math.max(20, tw - catW - 14)),
							tx + 8, rowY + 2, theme.text, false);
					g.drawString(this.font, category, tx + tw - catW - 5, rowY + 2, theme.accentText, false);
					g.drawString(this.font, UiDraw.ellipsize(this.font, result.description(), tw - 16), tx + 8, rowY + 12, theme.muted, false);
					final int index = i;
					final PaletteResult captured = result;
					hit(tx, rowY, tw, 22, () -> {
						selectedIndex = index;
						executePalette(captured);
					});
				}
			}
			cy += cardH;
			endScroll(g, x, y, w, h, cy - y0);
			return;
		}

		int cols = w >= 320 ? 4 : 2;
		int gap = 6;
		int cardW = Math.max(40, (w - gap * (cols - 1)) / cols);
		int cardH = 43;
		String[] labels = {"MODULES", "KEYBINDS", "ENVIRONMENT", "PERFORMANCE"};
		String[] values = {ovModules, ovKeys, ovStatus, ovPerf};
		String[] subs = {ovModulesSub, ovKeysSub, ovStatusSub, ovPerfSub};
		for (int i = 0; i < 4; i++) {
			int row = i / cols;
			int col = i % cols;
			int cx = x + col * (cardW + gap);
			int cyCard = cy + row * (cardH + gap);
			UiDraw.card(g, cx, cyCard, cardW, cardH, theme.panel, theme.border);
			g.fill(cx + 8, cyCard + 6, cx + 8 + 10, cyCard + 8, theme.accent);
			g.drawString(this.font, UiDraw.ellipsize(this.font, labels[i], cardW - 16), cx + 8, cyCard + 12, theme.faint, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, values[i], cardW - 16), cx + 8, cyCard + 22, theme.text, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, subs[i], cardW - 16), cx + 8, cyCard + 33, theme.muted, false);
		}
		int rows = (4 + cols - 1) / cols;
		cy += rows * (cardH + gap) + 1;

		int navCols = w >= 300 ? 4 : 2;
		String[] navLabels = {"Inspector", "Pack X-Ray", "Performance", "Command Palette"};
		ControlPage[] navTargets = {ControlPage.INSPECTOR, ControlPage.PACK_XRAY, ControlPage.PERFORMANCE, ControlPage.QUICK_ACTIONS};
		int navRows = (navLabels.length + navCols - 1) / navCols;
		int navH = navRows * 22 + 10;
		UiDraw.card(g, x, cy, w, navH, theme.panel, theme.border);
		int navW = Math.max(36, (tw - gap * (navCols - 1)) / navCols);
		for (int i = 0; i < navLabels.length; i++) {
			int row = i / navCols;
			int col = i % navCols;
			int bx = tx + col * (navW + gap);
			int by = cy + 6 + row * 22;
			drawButton(g, navLabels[i], bx, by, navW, 16, mouseX, mouseY, false);
			final ControlPage target = navTargets[i];
			hit(bx, by, navW, 16, () -> switchPage(target));
		}
		cy += navH + 6;

		boolean twoCol = w >= 280;
		int panelW = twoCol ? (w - 6) / 2 : w;
		int modulesH = 24 + allModules.size() * 10;
		int envH = 74;
		int rowH = Math.max(modulesH, envH);
		UiDraw.card(g, x, cy, panelW, rowH, theme.panel, theme.border);
		g.drawString(this.font, "Modules", tx, cy + 7, theme.accent, false);
		int my = cy + 20;
		for (ControlModule module : allModules) {
			if (my + 9 > cy + rowH - 3) {
				break;
			}
			g.drawString(this.font, UiDraw.ellipsize(this.font, module.name(), panelW - 48), tx, my, theme.text, false);
			String state = module.isEnabled() ? "ON" : "OFF";
			int stateW = this.font.width(state);
			g.drawString(this.font, state, x + panelW - stateW - 8, my, module.isEnabled() ? theme.success : theme.faint, false);
			my += 10;
		}
		int envX = twoCol ? x + panelW + 6 : x;
		int envY = twoCol ? cy : cy + rowH + 6;
		UiDraw.card(g, envX, envY, panelW, envH, theme.panel, theme.border);
		int ex = envX + 9;
		int ew = panelW - 18;
		g.drawString(this.font, "Environment", ex, envY + 7, theme.accent, false);
		int ey = envY + 19;
		ey = drawKeyValue(g, "Hotkey", control.controlKeyMapping().getTranslatedKeyMessage().getString(), ex, ey, ew, envY + envH - 3, theme.accentText);
		ey = drawKeyValue(g, "Renderer", rendererInfo.backend(), ex, ey, ew, envY + envH - 3, theme.text);
		ey = drawKeyValue(g, "Launcher", "Unknown", ex, ey, ew, envY + envH - 3, theme.muted);
		drawKeyValue(g, "Modpack", "Unknown", ex, ey, ew, envY + envH - 3, theme.muted);
		cy += rowH + (twoCol ? 0 : envH + 6);
		endScroll(g, x, y, w, h, cy - y0);
	}

	private void updateOverviewStrings() {
		ControlClient control = ControlClient.getOrNull();
		if (control == null) {
			return;
		}
		int enabled = 0;
		for (ControlModule module : allModules) {
			if (module.isEnabled()) {
				enabled++;
			}
		}
		ovModules = enabled + " / " + allModules.size();
		ovModulesSub = enabled == allModules.size() ? "all enabled" : "modules enabled";
		ovKeys = String.valueOf(allKeybinds.size());
		int confirmed = conflictReport.confirmed().size();
		int potential = conflictReport.potential().size();
		int context = conflictReport.contextSeparated().size();
		ovKeysSub = confirmed > 0 ? confirmed + " confirmed" : potential + " potential, " + context + " context";
		int detected = 0;
		for (EnvironmentInfo.ComponentInfo component : environmentComponents) {
			if (component.detected()) {
				detected++;
			}
		}
		ovStatus = detected + " optional detected";
		ovStatusSub = "Renderer: " + rendererInfo.backend();
		if (control.performanceLab().isActive() && perfFrames.samples() > 0) {
			ovPerf = perfAvgText;
			ovPerfSub = "average FPS (live)";
		} else {
			ovPerf = "Off";
			ovPerfSub = "Opt-in module";
		}
	}

	// PAGE_PACK_XRAY
	private void ensureXrayReport() {
		ControlClient control = ControlClient.getOrNull();
		if (control == null || !control.packXrayModule().isEnabled()) {
			return;
		}
		int generation = PackXrayService.cacheGeneration();
		if (xrayGeneration != generation) {
			xrayGeneration = generation;
			xrayReport = null;
			xrayPreview = null;
			xraySelectedTexture = null;
			xraySelectedCandidate = null;
		}
		if (xrayReport == null && !xrayRequested) {
			inspectTargetedBlock();
		}
		xrayRequested = true;
	}

	private void inspectTargetedBlock() {
		xrayGeneration = PackXrayService.cacheGeneration();
		xrayPreview = null;
		xraySelectedTexture = null;
		xraySelectedCandidate = null;
		xrayNoteLines = List.of();
		xrayChainLines = List.of();
		xrayLinesReport = null;
		xrayLinesWidth = -1;
		if (this.minecraft == null) {
			xrayReport = null;
			xrayTarget = null;
			return;
		}
		xrayTarget = PackXrayService.targetBlock(this.minecraft);
		if (xrayTarget == null) {
			xrayReport = null;
			return;
		}
		xrayReport = PackXrayService.inspectBlock(this.minecraft, xrayTarget);
		selectDefaultXrayTexture();
	}

	private void selectDefaultXrayTexture() {
		if (xrayReport == null || xrayReport.textureCandidates().isEmpty()) {
			xraySelectedTexture = null;
			xraySelectedCandidate = null;
			xrayPreview = null;
			return;
		}
		if (xraySelectedTexture == null || !xrayReport.textureCandidates().containsKey(xraySelectedTexture)) {
			xraySelectedTexture = xrayReport.textureCandidates().keySet().iterator().next();
		}
		List<PackXrayService.ResourceCandidate> candidates = xrayReport.textureCandidates().get(xraySelectedTexture);
		PackXrayService.ResourceCandidate chosen = null;
		if (!candidates.isEmpty()) {
			for (PackXrayService.ResourceCandidate candidate : candidates) {
				if (candidate.winning()) {
					chosen = candidate;
					break;
				}
			}
			if (chosen == null) {
				chosen = candidates.get(0);
			}
		}
		updateXrayPreview(chosen);
	}

	private void updateXrayPreview(PackXrayService.ResourceCandidate candidate) {
		xraySelectedCandidate = candidate;
		if (candidate == null || this.minecraft == null) {
			xrayPreview = null;
			return;
		}
		xrayPreview = PackXrayTextureCache.preview(this.minecraft, candidate);
	}

	private void drawPackXrayPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		if (!control.packXrayModule().isEnabled()) {
			int cardH = 46;
			UiDraw.card(g, x, cy, w, cardH, theme.panel, theme.border);
			drawWrapped(g, "Pack X-Ray is disabled. Enable it on the Modules page. It inspects resource-pack files only and never reveals hidden world data.",
					x + 10, cy + 9, w - 20, theme.muted, cy + cardH - 4, 3);
			endScroll(g, x, y, w, h, cy + cardH - y0);
			return;
		}
		int generation = PackXrayService.cacheGeneration();
		boolean reloaded = false;
		if (xrayGeneration != generation) {
			xrayGeneration = generation;
			xrayReport = null;
			xrayPreview = null;
			xraySelectedTexture = null;
			xraySelectedCandidate = null;
			xrayRequested = false;
			reloaded = true;
		}
		int tx = x + 10;
		int tw = w - 20;
		int toolbarH = 40;
		UiDraw.card(g, x, cy, w, toolbarH, theme.panel, theme.border);
		int btnW = Math.min(84, Math.max(58, tw / 3));
		int btnX = x + w - btnW - 8;
		int btnY = cy + 7;
		String targetText = xrayTarget == null ? "No block targeted" : xrayTarget.toString();
		g.drawString(this.font, "Target: ", tx, cy + 7, theme.faint, false);
		int labelW = this.font.width("Target: ");
		g.drawString(this.font, UiDraw.ellipsize(this.font, targetText, Math.max(20, btnX - tx - labelW - 5)),
				tx + labelW, cy + 7, xrayTarget == null ? theme.muted : theme.accentText, false);
		drawButton(g, "Inspect target", btnX, btnY, btnW, 15, mouseX, mouseY, true);
		hit(btnX, btnY, btnW, 15, () -> {
			xrayRequested = true;
			inspectTargetedBlock();
		});
		String summary;
		if (reloaded) {
			summary = "Resources reloaded. Click Inspect target to refresh.";
		} else if (xrayReport == null) {
			summary = "Look at a block, then click Inspect target.";
		} else if (xrayReport.supported()) {
			summary = xrayReport.textureCandidates().size() + " texture(s), " + xrayReport.modelChain().size() + " model(s) resolved";
		} else {
			summary = "Unsupported or incomplete resources - see notes.";
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, summary, tw), tx, cy + 23,
				xrayReport != null && xrayReport.supported() ? theme.success : theme.muted, false);
		cy += toolbarH + 6;

		if (xrayReport == null) {
			int infoH = 54;
			UiDraw.card(g, x, cy, w, infoH, theme.panel, theme.border);
			String msg = reloaded ? "Resource packs changed. The cached report was cleared; click Inspect target to read the new winning pack."
					: "Pack X-Ray reads blockstate, model and texture files from your selected resource packs for the block under your crosshair. Point at a block in the world, then open this page or click Inspect target. Missing, multipart and complex models are labeled honestly.";
			drawWrapped(g, msg, tx, cy + 9, tw, theme.muted, cy + infoH - 4, 4);
			cy += infoH;
			endScroll(g, x, y, w, h, cy - y0);
			return;
		}
		ensureXrayDerivedLines(tw);
		if (!xrayNoteLines.isEmpty()) {
			int shownNoteLines = Math.min(xrayNoteLines.size(), 8);
			int moreNoteLines = xrayNoteLines.size() > shownNoteLines ? 1 : 0;
			int noteH = 20 + shownNoteLines * 10 + moreNoteLines * 10 + 4;
			UiDraw.card(g, x, cy, w, noteH, theme.panel, theme.border);
			g.drawString(this.font, "Notes", tx, cy + 7, theme.warn, false);
			int ny = cy + 19;
			int shown = 0;
			for (String line : xrayNoteLines) {
				if (shown >= 8 || ny + 9 > cy + noteH - 3) {
					break;
				}
				g.drawString(this.font, line, tx, ny, theme.muted, false);
				ny += 10;
				shown++;
			}
			if (xrayNoteLines.size() > shown && ny + 9 <= cy + noteH - 3) {
				g.drawString(this.font, "... " + (xrayNoteLines.size() - shown) + " more lines", tx, ny, theme.faint, false);
			}
			cy += noteH + 6;
		}

		List<PackXrayService.ResourceCandidate> bsCandidates = xrayReport.blockstateCandidates();
		List<PackXrayService.ResourceCandidate> modelCandidates = xrayReport.modelCandidates();
		String variant = xrayReport.variantKey() == null || xrayReport.variantKey().isEmpty() ? "default" : xrayReport.variantKey();
		int blockH = keyValueHeight("Block", xrayReport.blockId() == null ? "Unknown" : xrayReport.blockId().toString(), tw);
		int blockstateH = keyValueHeight("Blockstate", xrayReport.blockstatePath() + " (variant " + variant + ")", tw);
		int modelKvH = keyValueHeight("Model", xrayReport.modelPath().isEmpty() ? "Not resolved" : xrayReport.modelPath(), tw);
		int bsRows = Math.min(bsCandidates.size(), 6) + (bsCandidates.size() > 6 ? 1 : 0);
		int modelRows = Math.min(modelCandidates.size(), 6) + (modelCandidates.size() > 6 ? 1 : 0);
		int chainLineCount = Math.max(1, xrayChainLines.size());
		int modelH = 23 + blockH + blockstateH + 10 + bsRows * 11 + modelKvH + 10 + modelRows * 11 + 10 + chainLineCount * 10;
		UiDraw.card(g, x, cy, w, modelH, theme.panel, theme.border);
		int my = cy + 7;
		g.drawString(this.font, "Model and resource packs", tx, my, theme.accent, false);
		my += 12;
		my = drawKeyValue(g, "Block", xrayReport.blockId() == null ? "Unknown" : xrayReport.blockId().toString(), tx, my, tw, cy + modelH - 3, theme.text);
		my = drawKeyValue(g, "Blockstate", xrayReport.blockstatePath() + " (variant " + variant + ")", tx, my, tw, cy + modelH - 3, theme.muted);
		g.drawString(this.font, "Blockstate packs:", tx, my, theme.faint, false);
		my += 10;
		my = drawCandidateRows(g, bsCandidates, tx, my, tw, 6);
		my = drawKeyValue(g, "Model", xrayReport.modelPath().isEmpty() ? "Not resolved" : xrayReport.modelPath(), tx, my, tw, cy + modelH - 3, theme.text);
		g.drawString(this.font, "Model packs:", tx, my, theme.faint, false);
		my += 10;
		my = drawCandidateRows(g, modelCandidates, tx, my, tw, 6);
		g.drawString(this.font, "Model chain:", tx, my, theme.faint, false);
		my += 10;
		if (xrayChainLines.isEmpty()) {
			g.drawString(this.font, "Not resolved", tx + 4, my, theme.muted, false);
		} else {
			for (String line : xrayChainLines) {
				if (my + 9 > cy + modelH - 3) {
					break;
				}
				g.drawString(this.font, line, tx + 4, my, theme.muted, false);
				my += 10;
			}
		}
		cy += modelH + 6;

		if (xrayReport.textureCandidates().isEmpty()) {
			int emptyH = 38;
			UiDraw.card(g, x, cy, w, emptyH, theme.panel, theme.border);
			drawWrapped(g, "No texture resources were resolved for this model. Missing or complex models are reported above.",
					tx, cy + 8, tw, theme.muted, cy + emptyH - 4, 3);
			cy += emptyH;
		} else {
			cy = drawXrayTextures(g, x, cy, w, mouseX, mouseY, tx, tw);
		}
		endScroll(g, x, y, w, h, cy - y0);
	}

	private void ensureXrayDerivedLines(int tw) {
		if (xrayReport == null) {
			xrayNoteLines = List.of();
			xrayChainLines = List.of();
			xrayLinesReport = null;
			xrayLinesWidth = tw;
			return;
		}
		if (xrayLinesReport == xrayReport && xrayLinesWidth == tw) {
			return;
		}
		List<String> notes = new ArrayList<>();
		for (String note : xrayReport.notes()) {
			notes.addAll(cachedWrap("- " + note, tw));
		}
		xrayNoteLines = List.copyOf(notes);
		xrayChainLines = cachedWrap(String.join(" > ", xrayReport.modelChain()), Math.max(40, tw - 8));
		xrayLinesWidth = tw;
		xrayLinesReport = xrayReport;
	}

	private int drawCandidateRows(GuiGraphics g, List<PackXrayService.ResourceCandidate> candidates, int x, int y, int w, int maxRows) {
		int cy = y;
		int shown = 0;
		for (PackXrayService.ResourceCandidate candidate : candidates) {
			if (shown++ >= maxRows) {
				g.drawString(this.font, "... " + (candidates.size() - maxRows) + " more", x + 4, cy + 1, theme.faint, false);
				cy += 11;
				break;
			}
			String badge = candidate.winning() ? "WIN" : "OVERRIDDEN";
			int badgeW = this.font.width(badge);
			String pack = candidate.packName() == null || candidate.packName().isBlank() ? candidate.packId() : candidate.packName();
			g.drawString(this.font, UiDraw.ellipsize(this.font, pack, Math.max(20, w - badgeW - 12)), x + 4, cy + 1,
					candidate.winning() ? theme.text : theme.muted, false);
			g.drawString(this.font, badge, x + w - badgeW - 4, cy + 1,
					candidate.winning() ? theme.success : theme.faint, false);
			cy += 11;
		}
		return cy;
	}

	private int drawXrayTextures(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY, int tx, int tw) {
		Map<String, List<PackXrayService.ResourceCandidate>> textures = xrayReport.textureCandidates();
		if (xraySelectedTexture == null || !textures.containsKey(xraySelectedTexture)) {
			selectDefaultXrayTexture();
		}
		List<PackXrayService.ResourceCandidate> candidates = xraySelectedTexture == null ? List.of()
				: textures.getOrDefault(xraySelectedTexture, List.of());
		if (xraySelectedCandidate == null || !candidates.contains(xraySelectedCandidate)) {
			PackXrayService.ResourceCandidate chosen = null;
			for (PackXrayService.ResourceCandidate candidate : candidates) {
				if (candidate.winning()) {
					chosen = candidate;
					break;
				}
			}
			if (chosen == null && !candidates.isEmpty()) {
				chosen = candidates.get(0);
			}
			updateXrayPreview(chosen);
		}
		int previewSize = Math.min(58, Math.max(34, w / 3));
		int sectionH = Math.max(previewSize + 6, 36);
		int candRows = candidates.isEmpty() ? 1 : Math.min(candidates.size(), 6) + (candidates.size() > 6 ? 1 : 0);
		int cardH = 17 + 17 + sectionH + 6 + candRows * 14 + 6;
		UiDraw.card(g, x, y, w, cardH, theme.panel, theme.border);
		g.drawString(this.font, "Textures and preview", tx, y + 7, theme.accent, false);
		int tabY = y + 17;
		int tabGap = 4;
		int tabCount = textures.size();
		int tabW = Math.min(62, Math.max(24, (tw - tabGap * (tabCount - 1)) / Math.max(1, tabCount)));
		int tabX = tx;
		for (Map.Entry<String, List<PackXrayService.ResourceCandidate>> entry : textures.entrySet()) {
			if (tabX + tabW > tx + tw + 1) {
				break;
			}
			String resource = entry.getKey();
			String role = xrayReport.textureRoles().getOrDefault(resource, pathOf(resource));
			boolean selected = resource.equals(xraySelectedTexture);
			boolean hover = inside(mouseX, mouseY, tabX, tabY, tabW, 14);
			UiDraw.card(g, tabX, tabY, tabW, 14, selected ? theme.accentDim : (hover ? theme.panelAlt : theme.button),
					selected ? theme.accent : theme.border);
			g.drawString(this.font, UiDraw.ellipsize(this.font, role, tabW - 7), tabX + 4, tabY + 3,
					selected ? theme.accentText : theme.muted, false);
			final String chosenResource = resource;
			hit(tabX, tabY, tabW, 14, () -> {
				xraySelectedTexture = chosenResource;
				selectDefaultXrayTexture();
			});
			tabX += tabW + tabGap;
		}
		int sectionY = y + 34;
		int boxX = tx;
		int boxY = sectionY;
		UiDraw.card(g, boxX, boxY, previewSize, previewSize, theme.panelAlt, theme.border);
		if (xrayPreview != null && xrayPreview.ok()) {
			g.blit(xrayPreview.textureId(), boxX + 1, boxY + 1, boxX + previewSize - 1, boxY + previewSize - 1, 0.0F, 0.0F, 1.0F, 1.0F);
		} else {
			String none = "No preview";
			g.drawString(this.font, UiDraw.ellipsize(this.font, none, previewSize - 4), boxX + 3, boxY + previewSize / 2 - 4, theme.faint, false);
		}
		int infoX = boxX + previewSize + 8;
		int infoW = Math.max(20, tx + tw - infoX);
		int infoY = sectionY + 1;
		String selectedPath = xraySelectedTexture == null ? "None" : xraySelectedTexture;
		g.drawString(this.font, UiDraw.ellipsize(this.font, selectedPath, infoW), infoX, infoY, theme.text, false);
		infoY += 10;
		String packLine = xraySelectedCandidate == null ? "No candidate"
				: (xraySelectedCandidate.winning() ? "Winning: " : "Overridden: ")
				+ (xraySelectedCandidate.packName() == null ? xraySelectedCandidate.packId() : xraySelectedCandidate.packName());
		g.drawString(this.font, UiDraw.ellipsize(this.font, packLine, infoW), infoX, infoY,
				xraySelectedCandidate != null && xraySelectedCandidate.winning() ? theme.success : theme.accentText, false);
		infoY += 10;
		if (xrayPreview != null && xrayPreview.ok()) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "PNG " + xrayPreview.width() + "x" + xrayPreview.height(), infoW),
					infoX, infoY, theme.muted, false);
		} else {
			String err = xrayPreview == null ? "Select a candidate to preview." : xrayPreview.error();
			drawWrapped(g, err, infoX, infoY, infoW, theme.warn, sectionY + previewSize, 2);
		}
		int cy = sectionY + previewSize + 5;
		g.fill(tx, cy, tx + tw, cy + 1, theme.border);
		cy += 4;
		if (candidates.isEmpty()) {
			g.drawString(this.font, "No pack candidate for this texture.", tx, cy, theme.muted, false);
			cy += 14;
		} else {
			int shown = 0;
			for (PackXrayService.ResourceCandidate candidate : candidates) {
				if (shown++ >= 6) {
					g.drawString(this.font, "... " + (candidates.size() - 6) + " more candidates", tx + 4, cy + 1, theme.faint, false);
					cy += 14;
					break;
				}
				boolean selected = candidate.equals(xraySelectedCandidate);
				boolean hover = inside(mouseX, mouseY, tx, cy, tw, 13);
				if (selected) {
					UiDraw.rounded(g, tx, cy, tw, 13, theme.accentDim);
				} else if (hover) {
					UiDraw.rounded(g, tx, cy, tw, 13, theme.panelAlt);
				}
				String badge = candidate.winning() ? "WIN" : "OVERRIDDEN";
				int badgeW = this.font.width(badge);
				String pack = candidate.packName() == null || candidate.packName().isBlank() ? candidate.packId() : candidate.packName();
				g.drawString(this.font, UiDraw.ellipsize(this.font, pack, Math.max(20, tw - badgeW - 12)), tx + 4, cy + 2,
						selected ? theme.accentText : theme.text, false);
				g.drawString(this.font, badge, tx + tw - badgeW - 4, cy + 2,
						candidate.winning() ? theme.success : theme.faint, false);
				final PackXrayService.ResourceCandidate chosen = candidate;
				hit(tx, cy, tw, 13, () -> updateXrayPreview(chosen));
				cy += 14;
			}
		}
		return y + cardH;
	}

	private static String pathOf(String resourceId) {
		int colon = resourceId.indexOf(':');
		String path = colon >= 0 ? resourceId.substring(colon + 1) : resourceId;
		int slash = path.lastIndexOf('/');
		return slash >= 0 ? path.substring(slash + 1) : path;
	}

	// PAGE_PERFORMANCE
	private void updatePerfSnapshot(boolean force) {
		ControlClient control = ControlClient.getOrNull();
		if (control == null) {
			return;
		}
		long now = Util.getMillis();
		if (!force && now - perfSnapshotAt < 500L) {
			return;
		}
		perfSnapshotAt = now;
		perfCurrentFps = this.minecraft == null ? 0 : this.minecraft.getFps();
		PerformanceLabService service = control.performanceLab();
		if (!control.performanceLabModule().isEnabled() || !service.isActive()) {
			perfFrames = FrameStats.empty();
			perfTicks = TickStats.empty();
			perfUsedMb = 0;
			perfMaxMb = 0;
			perfAvgText = "--";
			perfLow1Text = "--";
			perfLow5Text = "--";
			perfMemoryText = "--";
			perfTickText = "--";
			perfCurrentSub = "Sampling disabled";
			perfWindowSub = "Opt-in Performance Lab";
		} else {
			perfFrames = service.frameStats();
			perfTicks = service.tickStats();
			perfUsedMb = PerformanceLabService.usedMemoryMb();
			perfMaxMb = PerformanceLabService.maxMemoryMb();
			perfAvgText = perfFrames.samples() > 0 ? String.format(Locale.ROOT, "%.1f", perfFrames.avgFps()) : "--";
			perfLow1Text = perfFrames.samples() > 0 ? String.format(Locale.ROOT, "%.1f", perfFrames.low1Fps()) : "--";
			perfLow5Text = perfFrames.samples() > 0 ? String.format(Locale.ROOT, "%.1f", perfFrames.low5Fps()) : "--";
			perfMemoryText = perfUsedMb + " / " + perfMaxMb + " MB";
			perfTickText = perfTicks.samples() > 0 ? String.format(Locale.ROOT, "%.2f ms", perfTicks.avgMs()) : "--";
			perfCurrentSub = "current " + perfCurrentFps + " fps";
			perfWindowSub = perfFrames.samples() > 0
					? String.format(Locale.ROOT, "%.1f s / %d samples", perfFrames.windowSeconds(), perfFrames.samples())
					: "No samples yet";
		}
		if (this.page == ControlPage.OVERVIEW) {
			updateOverviewStrings();
		}
	}

	private void refreshPerfSessions() {
		ControlClient control = ControlClient.getOrNull();
		if (control == null) {
			return;
		}
		List<BenchmarkSession> sessions = control.performanceLab().sessions();
		int size = sessions.size();
		if (size == 0) {
			perfCompareBefore = -1;
			perfCompareAfter = -1;
			perfComparison = List.of();
			perfSessionRows = List.of();
			return;
		}
		if (perfCompareBefore < 0 || perfCompareBefore >= size) {
			perfCompareBefore = Math.max(0, size - 2);
		}
		if (perfCompareAfter < 0 || perfCompareAfter >= size) {
			perfCompareAfter = size - 1;
		}
		if (perfCompareAfter == perfCompareBefore && size > 1) {
			perfCompareAfter = perfCompareBefore == size - 1 ? size - 2 : perfCompareBefore + 1;
		}
		List<SessionRow> rows = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			BenchmarkSession session = sessions.get(i);
			String metrics = String.format(Locale.ROOT, "%.1f avg / %.1f low1 fps - %.1f s", session.avgFps, session.low1Fps, session.windowSeconds);
			String time = UTC_FORMAT.format(Instant.ofEpochMilli(session.createdAtMillis));
			rows.add(new SessionRow(session, session.label, metrics, time, i == perfCompareBefore, i == perfCompareAfter));
		}
		perfSessionRows = List.copyOf(rows);
		perfComparison = size >= 2 ? BenchmarkComparison.compare(sessions.get(perfCompareBefore), sessions.get(perfCompareAfter)) : List.of();
	}

	// PAGE_PERFORMANCE_UI
	private void drawPerformancePage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 9;
		int tw = w - 18;
		if (!control.performanceLabModule().isEnabled()) {
			int msgH = 44;
			UiDraw.card(g, x, cy, w, msgH, theme.panel, theme.border);
			drawWrapped(g, "Performance Lab is disabled. Enable this opt-in module on the Modules page to sample local FPS, frame times, ticks and memory.",
					x + 10, cy + 9, w - 20, theme.muted, cy + msgH - 4, 3);
			endScroll(g, x, y, w, h, cy + msgH - y0);
			return;
		}
		updatePerfSnapshot(false);
		PerformanceLabService service = control.performanceLab();

		int gap = 6;
		int cols = w >= 310 ? 4 : 2;
		int cardW = Math.max(40, (w - gap * (cols - 1)) / cols);
		int cardH = 44;
		String[] labels = {"AVERAGE FPS", "1% LOW", "5% LOW", "JVM MEMORY"};
		String[] values = {perfAvgText, perfLow1Text, perfLow5Text, perfMemoryText};
		String[] subs = {perfCurrentSub, "p99 frame time", "p95 frame time", "used / max"};
		for (int i = 0; i < 4; i++) {
			int row = i / cols;
			int col = i % cols;
			int cx = x + col * (cardW + gap);
			int cyCard = cy + row * (cardH + gap);
			UiDraw.card(g, cx, cyCard, cardW, cardH, theme.panel, theme.border);
			g.drawString(this.font, UiDraw.ellipsize(this.font, labels[i], cardW - 16), cx + 8, cyCard + 7, theme.faint, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, values[i], cardW - 16), cx + 8, cyCard + 18, theme.text, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, subs[i], cardW - 16), cx + 8, cyCard + 32, theme.muted, false);
		}
		int rows = (4 + cols - 1) / cols;
		cy += rows * (cardH + gap) + 1;

		int graphH = 68;
		UiDraw.card(g, x, cy, w, graphH, theme.panel, theme.border);
		g.drawString(this.font, "Frame-time history", tx, cy + 7, theme.accent, false);
		String windowText = perfWindowSub;
		int windowW = this.font.width(windowText);
		if (windowW < tw - 70) {
			g.drawString(this.font, windowText, x + w - 9 - windowW, cy + 7, theme.muted, false);
		}
		int gx = tx;
		int gy = cy + 19;
		int gw = tw;
		int gh = 30;
		UiDraw.rounded(g, gx - 2, gy - 2, gw + 4, gh + 4, theme.panelAlt);
		for (int line = 1; line <= 3; line++) {
			int ly = gy + (gh * line) / 4;
			g.fill(gx, ly, gx + gw, ly + 1, theme.border);
		}
		int sampleCount = control.performanceLab().copyFrameHistory(graphSamples, graphSamples.length);
		if (sampleCount < 2) {
			String wait = "Collecting frames...";
			g.drawString(this.font, wait, gx + (gw - this.font.width(wait)) / 2, gy + 11, theme.faint, false);
		} else {
			long maxSample = 1L;
			for (int i = 0; i < sampleCount; i++) {
				if (graphSamples[i] > maxSample) {
					maxSample = graphSamples[i];
				}
			}
			long scale = Math.max(maxSample, 33_333_333L);
			long threshold = Math.max((long) (perfFrames.medianFrameMs() * 2_000_000.0), 33_333_333L);
			for (int i = 0; i < sampleCount; i++) {
				int bx = gx + (i * gw) / sampleCount;
				int bx2 = gx + ((i + 1) * gw) / sampleCount;
				int barH = (int) Math.round((graphSamples[i] / (double) scale) * gh);
				barH = Math.max(1, Math.min(gh, barH));
				g.fill(bx, gy + gh - barH, Math.max(bx + 1, bx2 - (sampleCount < 40 ? 1 : 0)), gy + gh,
						graphSamples[i] > threshold ? theme.warn : theme.accent);
			}
		}
		g.drawString(this.font, "Lower is better. Spikes are highlighted.", tx, cy + graphH - 10, theme.faint, false);
		cy += graphH + 6;

		int tickH = 45;
		UiDraw.card(g, x, cy, w, tickH, theme.panel, theme.border);
		g.drawString(this.font, "Tick and memory", tx, cy + 7, theme.accent, false);
		String tickLine = "Client tick avg " + perfTickText + " (p95 " + String.format(Locale.ROOT, "%.2f", perfTicks.p95Ms()) + " ms)";
		g.drawString(this.font, UiDraw.ellipsize(this.font, tickLine, tw), tx, cy + 19, theme.text, false);
		double memFraction = perfMaxMb > 0 ? perfUsedMb / (double) perfMaxMb : 0.0;
		int barW = Math.min(tw, 120);
		UiDraw.bar(g, tx, cy + 31, barW, 5, memFraction, theme.panelAlt, theme.accent);
		String memLine = "JVM " + perfMemoryText;
		if (tx + barW + 8 + this.font.width(memLine) <= tx + tw) {
			g.drawString(this.font, memLine, tx + barW + 8, cy + 30, theme.muted, false);
		}
		String capLine = "Bounded windows: " + PerformanceLabService.FRAME_CAPACITY + " frames, " + PerformanceLabService.TICK_CAPACITY + " ticks";
		if (w >= 300) {
			int capW = this.font.width(capLine);
			if (capW + 80 < tw) {
				g.drawString(this.font, capLine, x + w - 9 - capW, cy + 7, theme.faint, false);
			}
		}
		cy += tickH + 6;

		int controlsH = 50;
		UiDraw.card(g, x, cy, w, controlsH, theme.panel, theme.border);
		g.drawString(this.font, "Manual benchmark", tx, cy + 7, theme.accent, false);
		int by = cy + 19;
		int startW = Math.max(this.font.width("Start session"), this.font.width("Stop & save")) + 12;
		int resetW = this.font.width("Reset live") + 10;
		boolean recording = service.isRecordingSession();
		drawButton(g, recording ? "Stop & save" : "Start session", tx, by, startW, 15, mouseX, mouseY, !recording);
		hit(tx, by, startW, 15, () -> {
			ControlClient c = ControlClient.get();
			if (recording) {
				BenchmarkSession saved = c.performanceLab().stopSession();
				if (saved == null) {
					c.setFeedback("Need at least two frames; nothing saved.");
				} else {
					int size = c.performanceLab().sessions().size();
					perfCompareBefore = Math.max(0, size - 2);
					perfCompareAfter = size - 1;
					c.setFeedback("Saved session: " + saved.label);
				}
				refreshPerfSessions();
				updatePerfSnapshot(true);
			} else if (c.performanceLab().startSession(null)) {
				c.setFeedback("Recording session " + c.performanceLab().sessionLabel() + ". Play a comparable scene.");
				updatePerfSnapshot(true);
			}
		});
		int resetX = tx + startW + 5;
		if (resetX + resetW <= tx + tw) {
			drawButton(g, "Reset live", resetX, by, resetW, 15, mouseX, mouseY, false, !recording);
			if (!recording) {
				hit(resetX, by, resetW, 15, () -> {
					ControlClient.get().performanceLab().resetWindow();
					updatePerfSnapshot(true);
					ControlClient.get().setFeedback("Live performance stats reset.");
				});
			}
		}
		int clearX = resetX + resetW + 5;
		int clearW = this.font.width("Clear") + 10;
		if (clearX + clearW <= tx + tw && !perfSessionRows.isEmpty()) {
			drawButton(g, "Clear", clearX, by, clearW, 15, mouseX, mouseY, false, !recording);
			if (!recording) {
				hit(clearX, by, clearW, 15, () -> {
					ControlClient c = ControlClient.get();
					c.performanceLab().clearSessions();
					perfCompareBefore = -1;
					perfCompareAfter = -1;
					refreshPerfSessions();
					c.setFeedback("Saved benchmark sessions cleared.");
				});
			}
		}
		String status = recording ? "Recording " + service.sessionLabel() + " - " + perfFrames.samples() + " frames. Close Control to play."
				: "Sessions save locally to config/control-benchmarks.json.";
		g.drawString(this.font, UiDraw.ellipsize(this.font, status, tw), tx, by + 20,
				recording ? theme.warn : theme.muted, false);
		cy += controlsH + 6;

		if (perfSessionRows.size() >= 2 && !perfComparison.isEmpty()) {
			int compRows = perfComparison.size();
			int compH = 18 + compRows * 11 + 22;
			UiDraw.card(g, x, cy, w, compH, theme.panel, theme.border);
			g.drawString(this.font, "Before / after (A to B)", tx, cy + 7, theme.accent, false);
			int maxBefore = 0;
			int maxAfter = 0;
			int maxDelta = 0;
			for (BenchmarkComparison.Row row : perfComparison) {
				maxBefore = Math.max(maxBefore, this.font.width(row.beforeText()));
				maxAfter = Math.max(maxAfter, this.font.width(row.afterText()));
				maxDelta = Math.max(maxDelta, this.font.width(row.deltaText()));
			}
			int deltaRight = x + w - 9;
			int afterRight = deltaRight - maxDelta - 8;
			int beforeRight = afterRight - maxAfter - 10;
			int rowY = cy + 20;
			for (BenchmarkComparison.Row row : perfComparison) {
				g.drawString(this.font, UiDraw.ellipsize(this.font, row.metric(), Math.max(20, beforeRight - tx - 6)), tx, rowY, theme.text, false);
				String before = row.beforeText();
				String after = row.afterText();
				String delta = row.deltaText();
				g.drawString(this.font, before, beforeRight - this.font.width(before), rowY, theme.muted, false);
				g.drawString(this.font, after, afterRight - this.font.width(after), rowY, theme.text, false);
				int deltaColor = Math.abs(row.delta()) < 0.0001 ? theme.faint : (row.improved() ? theme.success : theme.warn);
				g.drawString(this.font, delta, deltaRight - this.font.width(delta), rowY, deltaColor, false);
				rowY += 11;
			}
			drawWrapped(g, "Observed differences only - not proof of cause. Use similar scenes and settings for meaningful comparisons.",
					tx, rowY + 2, tw, theme.muted, cy + compH - 3, 2);
			cy += compH + 6;
		}

		int sessionH = perfSessionRows.isEmpty() ? 32 : 20 + perfSessionRows.size() * 20 + 4;
		UiDraw.card(g, x, cy, w, sessionH, theme.panel, theme.border);
		g.drawString(this.font, "Saved sessions (" + perfSessionRows.size() + ")", tx, cy + 7, theme.accent, false);
		if (perfSessionRows.isEmpty()) {
			g.drawString(this.font, "No sessions saved yet. Start a session above.", tx, cy + 19, theme.muted, false);
		} else {
			int sy = cy + 19;
			int sessionCount = perfSessionRows.size();
			for (int i = 0; i < sessionCount; i++) {
				SessionRow row = perfSessionRows.get(i);
				int aX = x + w - 9 - 26;
				int bX = x + w - 9 - 13;
				String metrics = row.metrics();
				int labelMax = Math.max(18, aX - tx - 4);
				g.drawString(this.font, UiDraw.ellipsize(this.font, row.label(), labelMax), tx, sy + 2, theme.text, false);
				g.drawString(this.font, UiDraw.ellipsize(this.font, metrics + " - " + row.time(), labelMax), tx, sy + 11, theme.faint, false);
				drawButton(g, "A", aX, sy + 2, 12, 12, mouseX, mouseY, row.before());
				drawButton(g, "B", bX, sy + 2, 12, 12, mouseX, mouseY, row.after());
				final int index = i;
				hit(aX, sy + 2, 12, 12, () -> {
					int total = ControlClient.get().performanceLab().sessions().size();
					if (index == perfCompareAfter && total > 1) {
						perfCompareAfter = index == 0 ? 1 : index - 1;
					}
					perfCompareBefore = index;
					refreshPerfSessions();
				});
				hit(bX, sy + 2, 12, 12, () -> {
					int total = ControlClient.get().performanceLab().sessions().size();
					if (index == perfCompareBefore && total > 1) {
						perfCompareBefore = index == 0 ? 1 : index - 1;
					}
					perfCompareAfter = index;
					refreshPerfSessions();
				});
				sy += 20;
			}
		}
		cy += sessionH + 6;

		String envLine = "Renderer: " + EnvironmentInfo.rendererSummary(rendererInfo) + ". Vendor: " + rendererInfo.vendor() + " " + rendererInfo.version() + ".";
		String modsLine = optimizationMods.isEmpty() ? "No known optimization mods detected."
				: "Installed optimization mods: " + String.join(", ", optimizationMods) + ".";
		String envNote = "Renderer data comes from the graphics backend; shader and renderer-mod state are not inferred. Control never changes graphics settings automatically.";
		List<String> envLines = new ArrayList<>();
		envLines.addAll(cachedWrap(envLine, tw));
		envLines.addAll(cachedWrap(modsLine, tw));
		envLines.addAll(cachedWrap(envNote, tw));
		int normalEnvLines = envLines.size();
		if (!environmentNotes.isEmpty()) {
			envLines.addAll(cachedWrap("Compatibility notes: " + String.join(" ", environmentNotes), tw));
		}
		int envH = 19 + envLines.size() * 10 + 5;
		UiDraw.card(g, x, cy, w, envH, theme.panel, theme.border);
		g.drawString(this.font, "Environment and optimization mods", tx, cy + 7, theme.accent, false);
		int ey = cy + 19;
		for (int i = 0; i < envLines.size(); i++) {
			if (ey + 9 > cy + envH - 3) {
				break;
			}
			g.drawString(this.font, envLines.get(i), tx, ey, i < normalEnvLines ? theme.muted : theme.warn, false);
			ey += 10;
		}
		cy += envH + 6;

		String diagNote = "Local-only, privacy-reviewed: aggregate timing, memory, environment labels, optimization mod names and sessions. No player, server, world, chat, token or path data.";
		int diagH = 21 + wrappedHeight(diagNote, tw) + 7;
		UiDraw.card(g, x, cy, w, diagH, theme.panel, theme.border);
		g.drawString(this.font, "Local diagnostic export", tx, cy + 7, theme.accent, false);
		int copyW = Math.min(104, Math.max(74, tw / 2));
		int copyX = x + w - 9 - copyW;
		drawButton(g, "Copy diagnostics", copyX, cy + 5, copyW, 15, mouseX, mouseY, false);
		hit(copyX, cy + 5, copyW, 15, () -> {
			ControlClient c = ControlClient.get();
			if (c != null && c.performanceLab() != null && this.minecraft != null) {
				this.minecraft.keyboardHandler.setClipboard(c.performanceLab().diagnosticsJson());
				c.setFeedback("Copied diagnostics to clipboard.");
			}
		});
		drawWrapped(g, diagNote, tx, cy + 21, tw, theme.muted, cy + diagH - 3, 8);
		cy += diagH;
		endScroll(g, x, y, w, h, cy - y0);
	}

	// PAGE_RECEIPT
	private void refreshReceipt() {
		ControlClient control = ControlClient.getOrNull();
		if (control == null) {
			return;
		}
		receiptBaseline = control.changeReceipt().baseline().orElse(null);
		receiptCurrent = control.changeReceipt().captureCurrent(this.minecraft);
		receiptReportLines = List.of();
		receiptReportWidth = -1;
		if (receiptBaseline != null) {
			receiptDiff = ReceiptDiff.compare(receiptBaseline, receiptCurrent);
			receiptReport = ReceiptDiff.supportReport(receiptBaseline, receiptCurrent, receiptDiff, control.modVersion());
			receiptBaselineTime = UTC_FORMAT.format(Instant.ofEpochMilli(receiptBaseline.createdAtMillis));
			receiptDiffSummary = receiptDiff.added().size() + " added   " + receiptDiff.removed().size() + " removed   "
					+ receiptDiff.updated().size() + " updated   " + receiptDiff.settingChanges().size() + " settings";
		} else {
			receiptDiff = null;
			receiptReport = "";
			receiptBaselineTime = "";
			receiptDiffSummary = "";
		}
		receiptCurrentVersions = "Control " + receiptCurrent.controlVersion + " | MC " + receiptCurrent.minecraftVersion
				+ " | " + receiptCurrent.mods.size() + " mods";
	}

	private void drawReceiptPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 9;
		int tw = w - 18;
		if (!control.changeReceiptModule().isEnabled()) {
			int msgH = 42;
			UiDraw.card(g, x, cy, w, msgH, theme.panel, theme.border);
			drawWrapped(g, "Change Receipt is disabled. Enable it on the Modules page to save a local baseline and compare mods and supported settings.",
					x + 10, cy + 9, w - 20, theme.muted, cy + msgH - 4, 3);
			endScroll(g, x, y, w, h, cy + msgH - y0);
			return;
		}
		int headerH = 52;
		UiDraw.card(g, x, cy, w, headerH, theme.panel, theme.border);
		g.drawString(this.font, "Local baseline", tx, cy + 7, theme.accent, false);
		String baseState = receiptBaseline == null ? "Not saved" : "Saved " + receiptBaselineTime;
		int baseW = this.font.width(baseState);
		if (baseW + 70 <= tw) {
			g.drawString(this.font, baseState, x + w - 9 - baseW, cy + 7,
					receiptBaseline == null ? theme.muted : theme.success, false);
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, receiptCurrentVersions, tw), tx, cy + 19, theme.muted, false);
		int saveW = this.font.width("Save baseline") + 12;
		int refreshW = this.font.width("Refresh") + 10;
		int copyW = this.font.width("Copy report") + 12;
		int bx = tx;
		int by = cy + 33;
		drawButton(g, "Save baseline", bx, by, saveW, 15, mouseX, mouseY, receiptBaseline == null);
		hit(bx, by, saveW, 15, () -> {
			ControlClient c = ControlClient.get();
			c.changeReceipt().saveBaseline(this.minecraft);
			c.setFeedback(c.changeReceipt().notice() == null ? "Baseline saved locally." : c.changeReceipt().notice());
			refreshReceipt();
		});
		bx += saveW + 4;
		drawButton(g, "Refresh", bx, by, refreshW, 15, mouseX, mouseY, false);
		hit(bx, by, refreshW, 15, () -> {
			refreshReceipt();
			ControlClient.get().setFeedback("Comparison refreshed from current mods and settings.");
		});
		bx += refreshW + 4;
		if (bx + copyW <= tx + tw) {
			drawButton(g, "Copy report", bx, by, copyW, 15, mouseX, mouseY, false, receiptBaseline != null);
			if (receiptBaseline != null) {
				hit(bx, by, copyW, 15, () -> {
					ControlClient c = ControlClient.get();
					if (this.minecraft != null && receiptReport != null && !receiptReport.isEmpty()) {
						this.minecraft.keyboardHandler.setClipboard(receiptReport);
						c.setFeedback("Copied sanitized report.");
					}
				});
			}
		}
		cy += headerH + 6;

		String recovery = control.changeReceipt().recoveryNotice();
		if (recovery != null && !recovery.isBlank()) {
			int recoveryLines = Math.min(5, Math.max(1, cachedWrap(recovery, tw).size()));
			int recoveryH = recoveryLines * 10 + 10;
			UiDraw.card(g, x, cy, w, recoveryH, theme.panel, theme.border);
			drawWrapped(g, recovery, tx, cy + 5, tw, theme.warn, cy + recoveryH - 3, 5);
			cy += recoveryH + 6;
		}

		if (receiptBaseline == null || receiptDiff == null) {
			int infoH = 48;
			UiDraw.card(g, x, cy, w, infoH, theme.panel, theme.border);
			drawWrapped(g, "No baseline saved yet. Save a baseline while your setup works; future comparisons list added, removed and updated mods plus supported Minecraft settings. Control never installs, deletes or rolls back mods.",
					tx, cy + 9, tw, theme.muted, cy + infoH - 4, 4);
			cy += infoH;
			endScroll(g, x, y, w, h, cy - y0);
			return;
		}

		int summaryH = 24;
		UiDraw.card(g, x, cy, w, summaryH, theme.panel, theme.border);
		g.drawString(this.font, UiDraw.ellipsize(this.font, receiptDiffSummary, tw), tx, cy + 8,
				receiptDiff.isEmpty() ? theme.success : theme.text, false);
		cy += summaryH + 6;

		boolean noModChanges = receiptDiff.added().isEmpty() && receiptDiff.removed().isEmpty() && receiptDiff.updated().isEmpty();
		if (noModChanges) {
			int modDiffH = 34;
			UiDraw.card(g, x, cy, w, modDiffH, theme.panel, theme.border);
			g.drawString(this.font, "Mod changes", tx, cy + 7, theme.accent, false);
			g.drawString(this.font, "No added, removed or updated mods detected.", tx, cy + 19, theme.muted, false);
			cy += modDiffH + 6;
		} else {
			int addedRows = Math.min(receiptDiff.added().size(), 8) + (receiptDiff.added().size() > 8 ? 1 : 0);
			int removedRows = Math.min(receiptDiff.removed().size(), 8) + (receiptDiff.removed().size() > 8 ? 1 : 0);
			int updatedRows = Math.min(receiptDiff.updated().size(), 8) + (receiptDiff.updated().size() > 8 ? 1 : 0);
			int modDiffH = 17 + 30 + (addedRows + removedRows + updatedRows) * 10 + 5;
			UiDraw.card(g, x, cy, w, modDiffH, theme.panel, theme.border);
			int my = cy + 7;
			g.drawString(this.font, "Mod changes", tx, my, theme.accent, false);
			my += 12;
			my = drawReceiptModSection(g, "Added", receiptDiff.added(), true, tx, my, tw, 8);
			my = drawReceiptModSection(g, "Removed", receiptDiff.removed(), false, tx, my, tw, 8);
			drawReceiptUpdatedSection(g, receiptDiff.updated(), tx, my, tw, 8);
			cy += modDiffH + 6;
		}

		int settingRows = Math.min(receiptDiff.settingChanges().size(), 10) + (receiptDiff.settingChanges().size() > 10 ? 1 : 0);
		if (receiptDiff.settingChanges().isEmpty()) {
			settingRows = 0;
		}
		int settingH = 17 + 10 + Math.max(1, settingRows) * 10 + 5;
		UiDraw.card(g, x, cy, w, settingH, theme.panel, theme.border);
		g.drawString(this.font, "Settings changed (" + receiptDiff.settingChanges().size() + ")", tx, cy + 7, theme.accent, false);
		int sy = cy + 19;
		if (receiptDiff.settingChanges().isEmpty()) {
			g.drawString(this.font, "none", tx + 2, sy, theme.muted, false);
		} else {
			int shown = 0;
			for (ReceiptDiff.SettingChange change : receiptDiff.settingChanges()) {
				if (shown++ >= 10) {
					g.drawString(this.font, "... " + (receiptDiff.settingChanges().size() - 10) + " more in report", tx + 2, sy, theme.faint, false);
					break;
				}
				String line = change.key() + ": " + change.beforeValue() + " -> " + change.afterValue();
				g.drawString(this.font, UiDraw.ellipsize(this.font, line, tw - 4), tx + 2, sy, theme.text, false);
				sy += 10;
			}
		}
		cy += settingH + 6;

		if (receiptReportWidth != tw || receiptReportLines.isEmpty()) {
			receiptReportWidth = tw;
			receiptReportLines = receiptReport.isEmpty() ? List.of() : List.copyOf(UiDraw.wrap(this.font, receiptReport, tw));
		}
		int previewLimit = 24;
		int linesShown = Math.min(receiptReportLines.size(), previewLimit);
		int moreLines = receiptReportLines.size() > previewLimit ? 1 : 0;
		int reportH = 17 + Math.max(1, linesShown) * 10 + moreLines * 10 + 5;
		UiDraw.card(g, x, cy, w, reportH, theme.panel, theme.border);
		g.drawString(this.font, "Support report preview (sanitized)", tx, cy + 7, theme.accent, false);
		int ry = cy + 19;
		if (receiptReportLines.isEmpty()) {
			g.drawString(this.font, "Report unavailable.", tx, ry, theme.muted, false);
		} else {
			for (int i = 0; i < linesShown; i++) {
				g.drawString(this.font, receiptReportLines.get(i), tx, ry, theme.muted, false);
				ry += 10;
			}
			if (moreLines > 0) {
				g.drawString(this.font, "... report continues. Use Copy report for the full text.", tx, ry, theme.faint, false);
			}
		}
		cy += reportH + 6;

		int noteH = 42;
		UiDraw.card(g, x, cy, w, noteH, theme.panel, theme.border);
		drawWrapped(g, "Observed differences only: this receipt does not claim that a particular mod or setting caused a crash. No automatic mod installation, deletion or rollback is performed.",
				tx, cy + 8, tw, theme.muted, cy + noteH - 4, 3);
		cy += noteH;
		endScroll(g, x, y, w, h, cy - y0);
	}

	private int drawReceiptModSection(GuiGraphics g, String title, List<ReceiptDiff.ModChange> changes, boolean added,
			int x, int y, int w, int max) {
		int cy = y;
		String heading = title + " (" + changes.size() + ")" + (changes.isEmpty() ? ": none" : "");
		g.drawString(this.font, UiDraw.ellipsize(this.font, heading, w), x, cy, changes.isEmpty() ? theme.muted : theme.accentText, false);
		cy += 10;
		int shown = 0;
		for (ReceiptDiff.ModChange change : changes) {
			if (shown++ >= max) {
				g.drawString(this.font, "... " + (changes.size() - max) + " more in support report", x + 2, cy, theme.faint, false);
				cy += 10;
				break;
			}
			String version = added ? change.afterVersion() : change.beforeVersion();
			String line = (added ? "+ " : "- ") + change.name() + " [" + change.id() + "] " + version;
			g.drawString(this.font, UiDraw.ellipsize(this.font, line, w - 4), x + 2, cy, added ? theme.text : theme.muted, false);
			cy += 10;
		}
		return cy;
	}

	private void drawReceiptUpdatedSection(GuiGraphics g, List<ReceiptDiff.ModChange> changes, int x, int y, int w, int max) {
		int cy = y;
		String heading = "Updated (" + changes.size() + ")" + (changes.isEmpty() ? ": none" : "");
		g.drawString(this.font, UiDraw.ellipsize(this.font, heading, w), x, cy, changes.isEmpty() ? theme.muted : theme.accentText, false);
		cy += 10;
		int shown = 0;
		for (ReceiptDiff.ModChange change : changes) {
			if (shown++ >= max) {
				g.drawString(this.font, "... " + (changes.size() - max) + " more in support report", x + 2, cy, theme.faint, false);
				break;
			}
			String line = "~ " + change.name() + " [" + change.id() + "] " + change.beforeVersion() + " -> " + change.afterVersion();
			g.drawString(this.font, UiDraw.ellipsize(this.font, line, w - 4), x + 2, cy, theme.text, false);
			cy += 10;
		}
	}


	@Override
	public boolean keyPressed(KeyEvent event) {
		if (keybindRebindTarget != null) {
			if (event.isEscape()) {
				keybindRebindTarget = null;
				return true;
			}
			InputConstants.Key key = InputConstants.Type.KEYSYM.getOrCreate(event.key());
			if (key.equals(InputConstants.UNKNOWN)) {
				return true;
			}
			KeybindEntry target = keybindRebindTarget;
			keybindRebindTarget = null;
			rebindSelectedTo(target, key);
			return true;
		}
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
			refreshSelectedKeybindDetail();
			if (searchBox != null && searchVisible) {
				this.setFocused(searchBox);
			}
			return true;
		}
		if (event.isEscape()) {
			this.onClose();
			return true;
		}
		if (event.hasControlDown() && event.key() == GLFW.GLFW_KEY_K) {
			switchPage(ControlPage.QUICK_ACTIONS);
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
			if (!searchFocused && pageScrollable()) {
				scrollPage(event.isDown() ? 18 : -18);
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
		refreshSelectedKeybindDetail();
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
			case OVERVIEW -> {
				if (query(ControlPage.OVERVIEW).isBlank() || overviewResults.isEmpty()
						|| selectedIndex < 0 || selectedIndex >= overviewResults.size()) {
					return false;
				}
				executePalette(overviewResults.get(selectedIndex));
				return true;
			}
			case INSPECTOR -> {
				if (selectedKeybind != null) {
					keybindRebindTarget = selectedKeybind;
					this.setFocused(null);
					return true;
				}
				return false;
			}
			default -> {
				return false;
			}
		}
	}

	private void rebindSelectedTo(KeybindEntry target, InputConstants.Key key) {
		if (target == null || this.minecraft == null) {
			return;
		}
		if (KeybindCollector.rebind(this.minecraft, target, key)) {
			ControlClient.get().syncHotkeysFromMappings();
			ControlClient.get().setFeedback("Rebound " + target.name() + " to " + key.getDisplayName().getString() + ".");
			refreshKeybindData();
			refreshCaches();
			refreshSelectedKeybindDetail();
		}
	}

	private void cyclePage(int direction) {
		ControlPage[] pages = ControlPage.values();
		int next = (this.page.ordinal() + direction + pages.length) % pages.length;
		switchPage(pages[next]);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (keybindRebindTarget != null) {
			KeybindEntry target = keybindRebindTarget;
			keybindRebindTarget = null;
			rebindSelectedTo(target, InputConstants.Type.MOUSE.getOrCreate(event.button()));
			return true;
		}
		if (rebindTarget != null) {
			HotkeyKind kind = rebindTarget;
			rebindTarget = null;
			ControlClient.get().setHotkey(kind, InputConstants.Type.MOUSE.getOrCreate(event.button()));
			refreshKeybindData();
			refreshCaches();
			refreshSelectedKeybindDetail();
			if (searchBox != null && searchVisible) {
				this.setFocused(searchBox);
			}
			return true;
		}
		if (event.button() == 0) {
			for (int i = hits.size() - 1; i >= 0; i--) {
				Hit hit = hits.get(i);
				if (event.x() >= hit.x() && event.x() < hit.x() + hit.w()
						&& event.y() >= hit.y() && event.y() < hit.y() + hit.h()
						&& event.y() >= hit.clipTop && event.y() <= hit.clipBottom) {
					hit.action().run();
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if (verticalAmount == 0) {
			return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
		}
		if (pageScrollable()) {
			scrollPage(-(int) Math.signum(verticalAmount) * 12);
			return true;
		}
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

	private boolean pageScrollable() {
		return this.page == ControlPage.OVERVIEW || this.page == ControlPage.PACK_XRAY
				|| this.page == ControlPage.PERFORMANCE || this.page == ControlPage.RECEIPT
				|| this.page == ControlPage.SETTINGS || this.page == ControlPage.ABOUT;
	}

	private void scrollPage(int delta) {
		pageScroll = Math.max(0, Math.min(pageMaxScroll, pageScroll + delta));
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(previousScreen);
		}
	}
}
