package com.gingewe.control.client;

import com.gingewe.control.actions.ActionSpec;
import com.gingewe.control.actions.QuickActionRegistry;
import com.gingewe.control.config.ControlConfig;
import com.gingewe.control.health.ModHealthIssue;
import com.gingewe.control.health.ModHealthReport;
import com.gingewe.control.inspector.ConflictKind;
import com.gingewe.control.inspector.ConflictReport;
import com.gingewe.control.inspector.KeybindConflict;
import com.gingewe.control.inspector.KeybindEntry;
import com.gingewe.control.inspector.KeybindInspector;
import com.gingewe.control.module.ControlModule;
import com.gingewe.control.navigation.ControlPage;
import com.gingewe.control.navigation.ToolCatalog;
import com.gingewe.control.perf.BenchmarkComparison;
import com.gingewe.control.perf.BenchmarkSession;
import com.gingewe.control.perf.FrameHistory;
import com.gingewe.control.perf.FrameStats;
import com.gingewe.control.perf.TickStats;
import com.gingewe.control.receipt.ClientBaseline;
import com.gingewe.control.receipt.ReceiptDiff;
import com.gingewe.control.sound.SoundMixer;
import com.gingewe.control.sound.SoundResolver;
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
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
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
	private static final ControlPage[] PRIMARY_PAGES = ControlPage.primaryPages();
	private static final String TOOLS_HINT = "Star to favorite. Pin for a sidebar shortcut.";
	private static final String[] OVERVIEW_CARD_LABELS = {"MODULES", "KEYBINDS", "ENVIRONMENT", "PERFORMANCE"};
	private static final String[] OVERVIEW_NAV_LABELS = {"Tools", "Diagnostics", "Performance", "Command Palette"};
	private static final ControlPage[] OVERVIEW_NAV_TARGETS = {ControlPage.TOOLS, ControlPage.RECEIPT,
			ControlPage.PERFORMANCE, ControlPage.QUICK_ACTIONS};
	private static final String[] PERF_CARD_LABELS = {"AVERAGE FPS", "MINECRAFT NOW", "1% LOW", "5% LOW", "JVM MEMORY"};
	private static final String[] PERF_CARD_SUBS = {"", "1 s counter", "p99 in window", "p95 in window", "used / max"};
	private static final String PERF_LIMITS = "Measurements: client render-thread frame intervals (includes vsync and FPS-limit waits), client tick duration and whole-JVM memory. No GPU timing, server tick or per-mod breakdown. Paused screens are excluded. Live cards use up to a "
			+ (int) PerformanceLabService.LIVE_WINDOW_SECONDS + " s window, shortened above " + PerformanceLabService.LIVE_MAX_SAMPLES
			+ " frames; the AVERAGE FPS label shows the actual coverage. Minecraft updates its FPS counter once per second and keeps counting GUI frames while Control sampling is paused.";
	private static final String PERF_NON_RECORDING_NOTE = "Session stats cover the full recording; live cards use up to a "
			+ (int) PerformanceLabService.LIVE_WINDOW_SECONDS + " s time window (bounded at "
			+ PerformanceLabService.LIVE_MAX_SAMPLES + " frames; the AVERAGE FPS label shows actual coverage) and the graph uses the last "
			+ (int) FrameHistory.WINDOW_SECONDS + " s.";
	private static final String PERF_GRAPH_RANGE = "Last " + (int) FrameHistory.WINDOW_SECONDS + " s";
	private static final String PERF_GRAPH_NOTE = "Frame time in ms; lower is better. Amber marks spikes. Worst frame per "
			+ (FrameHistory.BUCKET_NANOS / 1_000_000L) + " ms bucket, last " + (int) FrameHistory.WINDOW_SECONDS + " s.";
	private static final String SOUND_MIXER_NOTE = "Percent is the channel setting. Effective volume is channel x Master; bars show effective level. Controls match vanilla Sound settings.";
	private static final int SOUND_LIST_ROWS = 6;
	private static final int SOUND_DETAIL_VARIANT_LIMIT = 8;

	private record Hit(int x, int y, int w, int h, int clipTop, int clipBottom, Runnable action) {
	}

	private record PaletteResult(String title, String category, String description, Runnable action, boolean infoOnly) {
	}

	private record SessionRow(BenchmarkSession session, String label, String metrics, String time, boolean before, boolean after) {
	}

	private record SoundMixerRow(String sourceId, String label, String shortLabel, int percent, int effectivePercent,
			String valueText) {
	}

	private enum SoundDetailStyle {
		TEXT, MUTED, ACCENT, SUCCESS, WARN
	}

	private record SoundDetailLine(String text, SoundDetailStyle style) {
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
	private final Map<String, Map<Integer, List<String>>> wrapCache = new LinkedHashMap<>(32, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Map<Integer, List<String>>> eldest) {
			return size() > 160;
		}
	};
	private String versionLabel = "";
	private UiTheme theme;
	private int bodyClipTop;
	private int bodyClipBottom = Integer.MAX_VALUE;

	private EditBox searchBox;
	private boolean updatingSearch;
	private boolean searchVisible;
	private int searchFieldX;
	private int searchFieldY;
	private int searchFieldW;
	private int searchFieldH;
	private int moduleRow0X;
	private int moduleRow0Y;
	private int moduleRow0W;
	private int moduleRow0H;
	private int disabledButtonX;
	private int disabledButtonY;
	private int disabledButtonW;
	private int disabledButtonH;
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
	private List<ToolCatalog.Tool> visibleTools = List.of();
	private List<ToolCatalog.Tool> sidebarShortcutTools = List.of();
	private String[] toolStatusLabels = new String[0];
	private String toolsFavoritesLabel = "Favorites 0";
	private boolean toolsFavoritesOnly;
	private int toolSelectedX;
	private int toolSelectedY;
	private int toolSelectedW;
	private int toolSelectedH;
	private int toolFavoriteSelectedX;
	private int toolFavoriteSelectedY;
	private int toolFavoriteSelectedW;
	private int toolFavoriteSelectedH;
	private int toolPinSelectedX;
	private int toolPinSelectedY;
	private int toolPinSelectedW;
	private int toolPinSelectedH;
	private int toolsCols = 1;
	private int toolsCardH = 80;
	private int toolsGap = 8;
	private int toolsGridTopOffset;
	private int toolsViewportH;
	private int sidebarShortcutsVisible;
	private int toolCard0X;
	private int toolCard0Y;
	private int toolCard0W;
	private int toolCard0H;
	private int toolFavorite0X;
	private int toolFavorite0Y;
	private int toolFavorite0W;
	private int toolFavorite0H;
	private int toolPin0X;
	private int toolPin0Y;
	private int toolPin0W;
	private int toolPin0H;
	private int toolsAllFilterX;
	private int toolsAllFilterY;
	private int toolsAllFilterW;
	private int toolsAllFilterH;
	private int toolsFavoritesFilterX;
	private int toolsFavoritesFilterY;
	private int toolsFavoritesFilterW;
	private int toolsFavoritesFilterH;
	private int sidebarShortcut0X;
	private int sidebarShortcut0Y;
	private int sidebarShortcut0W;
	private int sidebarShortcut0H;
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
	private String perfTickLine = "Client tick avg -- (p95 0.00 ms)";
	private final String[] perfCardValues = {"--", "--", "--", "--", "--"};
	private final String[] perfCardSubs = PERF_CARD_SUBS.clone();
	private String perfCurrentSub = "Enable sampling to measure";
	private String perfCurrentFpsText = "--";
	private int perfCurrentFps;
	private String perfRecordingStatus = "";
	private String perfRecordingPausedNote = "";
	private boolean perfRecordingPaused;
	private boolean perfRecording;
	private long perfRecordingSamples;
	private double perfRecordingSeconds;
	private final long[] graphSamples = new long[FrameHistory.BUCKET_COUNT];
	private int perfCompareBefore = -1;
	private int perfCompareAfter = -1;
	private List<BenchmarkComparison.Row> perfComparison = List.of();
	private List<SessionRow> perfSessionRows = List.of();
	private boolean perfComparisonStacked;
	private int perfComparisonTop = -1;
	private int perfComparisonH;
	private String perfGraphTopLabel = "";
	private String perfGraphMidLabel = "";
	private int perfGraphTop = -1;
	private boolean scrollbarVisible;
	private int scrollbarThumbY;
	private int scrollbarThumbH;
	private int scrollbarTrackY;
	private int scrollbarTrackH;

	private Identifier xrayTarget;
	private PackXrayService.BlockReport xrayReport;
	private int xrayGeneration = -1;
	private String xraySelectedTexture;
	private PackXrayService.ResourceCandidate xraySelectedCandidate;
	private PackXrayTextureCache.Preview xrayPreview;
	private int xrayPreviewBoxX;
	private int xrayPreviewBoxY;
	private int xrayPreviewBoxW;
	private int xrayPreviewBoxH;
	private boolean xrayRequested;
	private List<String> xrayNoteLines = List.of();
	private List<String> xrayChainLines = List.of();
	private int xrayLinesWidth = -1;
	private PackXrayService.BlockReport xrayLinesReport;

	private List<String> soundEvents = List.of();
	private String soundSelectedEvent;
	private SoundInspectorService.InspectedEvent soundReport;
	private int soundGeneration = -1;
	private int soundListX;
	private int soundListY;
	private int soundListW;
	private int soundListH;
	private int soundMixerTop = -1;
	private int soundDetailTop = -1;
	private int soundMixerRow0MinusX;
	private int soundMixerRow0MinusY;
	private int soundMixerRow0PlusX;
	private int soundMixerRow0PlusY;
	private int soundPreviewButtonX;
	private int soundPreviewButtonY;
	private int soundPreviewButtonW;
	private int soundPreviewButtonH;
	private List<SoundMixerRow> soundMixerRows = List.of();
	private String soundPreviewStatus = "";
	private List<SoundDetailLine> soundDetailLines = List.of();
	private SoundInspectorService.InspectedEvent soundDetailLinesReport;
	private int soundDetailLinesWidth = -1;
	private String soundDetailLinesStatus = "";

	private ClientBaseline receiptBaseline;
	private ClientBaseline receiptCurrent;
	private ReceiptDiff.Diff receiptDiff;
	private String receiptReport = "";
	private List<String> receiptReportLines = List.of();
	private int receiptReportWidth = -1;
	private String receiptBaselineTime = "";
	private String receiptCurrentVersions = "";
	private String receiptDiffSummary = "";
	private ModHealthReport modHealthReport;
	private long healthReportVersion;
	private int healthScanButtonX;
	private int healthScanButtonY;
	private int healthScanButtonW;
	private int healthScanButtonH;
	private int healthCopyButtonX;
	private int healthCopyButtonY;
	private int healthCopyButtonW;
	private int healthCopyButtonH;
	private boolean healthExpanded;
	private int healthExpandButtonX;
	private int healthExpandButtonY;
	private int healthExpandButtonW;
	private int healthExpandButtonH;
	private List<String> healthNoteLines = List.of();
	private boolean healthMoreNotes;
	private int healthNoteWidth = -1;
	private ModHealthReport healthNoteReport;
	private int modHealthCardTop;
	private int receiptDetailsBottom;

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
		versionLabel = "v" + ControlClient.get().modVersion();
		int contentX = contentX();
		int contentW = contentWidth();
		int searchW = searchWidth(contentW);
		int fieldX = contentX + contentW - searchW;
		int fieldY = margin() + 13;
		int textX = fieldX + 27;
		searchBox = new EditBox(this.font, textX, fieldY + 7, Math.max(20, searchW - 35), 10, Component.literal("Search"));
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
			// Search never steals focus on page open or page switch. Tab, typing
			// and clicking the search field still focus it deliberately.
			this.setFocused(null);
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
		} else if (this.page == ControlPage.SOUND) {
			soundSelectedEvent = null;
			soundReport = null;
			soundDetailLinesReport = null;
			soundPreviewStatus = "";
			soundGeneration = SoundInspectorService.cacheGeneration();
			refreshSoundData();
			refreshMixerRows();
		} else if (this.page == ControlPage.PERFORMANCE) {
			updatePerfSnapshot(true);
			refreshPerfSessions();
		} else if (this.page == ControlPage.RECEIPT) {
			refreshReceipt();
			ModHealthService.ReportSnapshot health = ControlClient.get().modHealth().snapshot();
			if (health.report() != modHealthReport || health.version() != healthReportVersion) {
				healthExpanded = false;
			}
			modHealthReport = health.report();
			healthReportVersion = health.version();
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
		visibleTools = filterTools(control);
		List<ToolCatalog.Tool> pinned = new ArrayList<>();
		for (String id : control.config().sidebarShortcuts) {
			ToolCatalog.Tool tool = ToolCatalog.byId(id);
			if (tool != null) {
				pinned.add(tool);
			}
		}
		sidebarShortcutTools = List.copyOf(pinned);
		toolsFavoritesLabel = "Favorites " + control.config().favoriteTools.size();
		String[] statusLabels = new String[ToolCatalog.TOOLS.size()];
		for (int i = 0; i < statusLabels.length; i++) {
			ToolCatalog.Tool tool = ToolCatalog.TOOLS.get(i);
			statusLabels[i] = tool.category() + "  |  " + toolStatus(control, tool);
		}
		toolStatusLabels = statusLabels;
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
		if (this.page == ControlPage.SOUND) {
			refreshSoundData();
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
		return target == ControlPage.OVERVIEW || target == ControlPage.TOOLS || target == ControlPage.MODULES
				|| target == ControlPage.INSPECTOR || target == ControlPage.QUICK_ACTIONS
				|| target == ControlPage.SOUND;
	}

	private static String searchHint(ControlPage target) {
		return switch (target) {
			case OVERVIEW -> "Search Control";
			case TOOLS -> "Search tools";
			case MODULES -> "Search modules";
			case INSPECTOR -> "Filter keybinds";
			case QUICK_ACTIONS -> "Search actions";
			case SOUND -> "Search sound events";
			default -> "Search";
		};
	}

	private int currentListSize() {
		return switch (this.page) {
			case OVERVIEW -> query(ControlPage.OVERVIEW).isBlank() ? 0 : overviewResults.size();
			case TOOLS -> visibleTools.size();
			case MODULES -> visibleModules.size();
			case INSPECTOR -> visibleKeybinds.size();
			case QUICK_ACTIONS -> paletteResults.size();
			case SOUND -> soundEvents.size();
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

	private void ensureToolSelectedVisible() {
		if (visibleTools.isEmpty() || toolsViewportH <= 0) {
			return;
		}
		int row = selectedIndex / Math.max(1, toolsCols);
		if (row == 0) {
			pageScroll = 0;
			return;
		}
		int top = toolsGridTopOffset + row * (toolsCardH + toolsGap);
		int bottom = top + toolsCardH;
		if (top < pageScroll) {
			pageScroll = top;
		}
		if (bottom > pageScroll + toolsViewportH) {
			pageScroll = bottom - toolsViewportH;
		}
		pageScroll = Math.max(0, Math.min(pageMaxScroll, pageScroll));
	}

	private int margin() {
		return this.width >= 420 ? 10 : 7;
	}

	private int sidebarWidth() {
		if (this.width < 360) {
			return Math.max(74, Math.min(96, this.width / 4));
		}
		return Math.max(100, Math.min(136, this.width / 4));
	}

	private int contentX() {
		return margin() + sidebarWidth() + 10;
	}

	private int contentWidth() {
		return Math.max(40, this.width - contentX() - margin());
	}

	private static int searchWidth(int contentW) {
		return Math.max(86, Math.min(214, (int) (contentW * 0.44F)));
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
		int headerH = 48;
		int bodyX = contentX;
		int bodyY = panelY + headerH;
		int bodyW = contentW;
		int bodyH = Math.max(20, panelH - headerH);

		bodyClipTop = bodyY;
		bodyClipBottom = bodyY + bodyH;

		drawSidebar(g, panelX, panelY, sidebarW, panelH, mouseX, mouseY);
		drawHeader(g, contentX, panelY, contentW, mouseX, mouseY);

		switch (this.page) {
			case OVERVIEW -> drawOverviewPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case TOOLS -> drawToolsPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case MODULES -> drawModulesPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case INSPECTOR -> drawInspectorPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case QUICK_ACTIONS -> drawQuickActionsPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case PACK_XRAY -> drawPackXrayPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case SOUND -> drawSoundPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case PERFORMANCE -> drawPerformancePage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case RECEIPT -> drawReceiptPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case SETTINGS -> drawSettingsPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
			case ABOUT -> drawAboutPage(g, bodyX, bodyY, bodyW, bodyH, mouseX, mouseY);
		}

		super.render(g, mouseX, mouseY, delta);
	}

	private void drawSidebar(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		UiDraw.card(g, x, y, w, h, theme.sidebar, theme.border);
		int pad = 9;
		int markSize = 22;
		UiDraw.rounded(g, x + pad, y + 11, markSize, markSize, theme.accentDim);
		drawBrandMark(g, x + pad + 3, y + 14, 16);
		int brandX = x + pad + markSize + 7;
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Control", x + w - brandX - 6), brandX, y + 12, theme.text, true);
		g.drawString(this.font, UiDraw.ellipsize(this.font, versionLabel, x + w - brandX - 6), brandX, y + 23, theme.faint, false);
		g.fill(x + pad, y + 41, x + w - pad, y + 42, theme.border);

		List<ToolCatalog.Tool> shortcuts = sidebarShortcutTools;
		sidebarShortcutsVisible = 0;
		int navTop = y + 48;
		int navBottom = y + h - 8;
		int totalRows = PRIMARY_PAGES.length + (shortcuts.isEmpty() ? 0 : shortcuts.size() + 1);
		int available = Math.max(totalRows, navBottom - navTop);
		int itemGap = available >= totalRows * 20 ? 3 : (available >= totalRows * 11 ? 1 : 0);
		int itemH = Math.max(7, Math.min(26, (available - itemGap * Math.max(0, totalRows - 1)) / Math.max(1, totalRows)));
		int itemY = navTop;
		for (ControlPage candidate : PRIMARY_PAGES) {
			if (itemY + itemH > navBottom) {
				break;
			}
			boolean selected = candidate == this.page || (candidate == ControlPage.TOOLS && this.page.isToolPage());
			int labelMax = x + w - 10 - (x + 12 + 9 + 6);
			String navLabel = sidebarLabel(candidate, labelMax);
			final ControlPage target = candidate;
			drawSidebarItem(g, x, itemY, w, itemH, pageIcon(candidate), navLabel, selected, mouseX, mouseY,
					() -> switchPage(target));
			itemY += itemH + itemGap;
		}
		if (!shortcuts.isEmpty()) {
			if (itemY + itemH <= navBottom) {
				g.drawString(this.font, UiDraw.ellipsize(this.font, "SHORTCUTS", w - 24), x + 12,
						itemY + Math.max(0, (itemH - 8) / 2), theme.faint, false);
				g.fill(x + 12, itemY + itemH - 2, x + w - 12, itemY + itemH - 1, theme.border);
				itemY += itemH + itemGap;
			}
			sidebarShortcut0X = 0;
			sidebarShortcut0Y = 0;
			sidebarShortcut0W = 0;
			sidebarShortcut0H = 0;
			for (int i = 0; i < shortcuts.size(); i++) {
				ToolCatalog.Tool tool = shortcuts.get(i);
				if (itemY + itemH > navBottom) {
					break;
				}
				if (i == 0) {
					sidebarShortcut0X = x + 6;
					sidebarShortcut0Y = itemY;
					sidebarShortcut0W = w - 12;
					sidebarShortcut0H = itemH;
				}
				boolean selected = toolMatchesPage(tool);
				drawSidebarItem(g, x, itemY, w, itemH, toolIcon(tool), tool.shortName(), selected, mouseX, mouseY,
						() -> openTool(tool));
				sidebarShortcutsVisible++;
				itemY += itemH + itemGap;
			}
		} else {
			sidebarShortcut0X = 0;
			sidebarShortcut0Y = 0;
			sidebarShortcut0W = 0;
			sidebarShortcut0H = 0;
		}
	}

	private void drawSidebarItem(GuiGraphics g, int x, int itemY, int w, int itemH, UiDraw.Icon icon, String label,
			boolean selected, int mouseX, int mouseY, Runnable action) {
		boolean hover = inside(mouseX, mouseY, x + 6, itemY, w - 12, itemH);
		if (selected) {
			UiDraw.rounded(g, x + 6, itemY, w - 12, itemH, theme.accentDim);
			g.fill(x + 6, itemY + 4, x + 8, itemY + itemH - 4, theme.accent);
		} else if (hover) {
			UiDraw.rounded(g, x + 6, itemY, w - 12, itemH, theme.panelAlt);
		}
		int textColor = selected ? theme.text : (hover ? theme.text : theme.muted);
		int iconColor = selected ? theme.accent : (hover ? theme.text : theme.faint);
		int iconSize = 9;
		int iconY = itemY + Math.max(0, (itemH - iconSize) / 2);
		UiDraw.icon(g, icon, x + 12, iconY, iconSize, iconColor);
		int labelX = x + 12 + iconSize + 6;
		int labelMax = x + w - 10 - labelX;
		g.drawString(this.font, UiDraw.ellipsize(this.font, label, labelMax),
				labelX, itemY + Math.max(0, (itemH - 8) / 2), textColor, false);
		rawHit(x + 6, itemY, w - 12, itemH, action);
	}

	private static String moduleListSubtitle(ControlModule module) {
		return switch (module.id()) {
			case "input_scope" -> "Experimental";
			case "inspector" -> "Screens, keys";
			case "quick_actions" -> "Action palette";
			case "pack_xray" -> "Pack files";
			case "sound_inspector" -> "Events and mixer";
			case "performance_lab" -> "FPS and ticks";
			case "change_receipt" -> "Diff and health";
			default -> module.description();
		};
	}

	private static String shortModuleName(ControlModule module) {
		return switch (module.id()) {
			case "performance_lab" -> "Performance";
			case "quick_actions" -> "Actions";
			case "change_receipt" -> "Receipt";
			case "sound_inspector" -> "Sound";
			default -> module.name();
		};
	}

	private int indexOfModule(ControlModule module) {
		int index = visibleModules.indexOf(module);
		return Math.max(0, index);
	}

	private static UiDraw.Icon moduleIcon(ControlModule module) {
		return switch (module.id()) {
			case "input_scope" -> UiDraw.Icon.INSPECTOR;
			case "inspector" -> UiDraw.Icon.SEARCH;
			case "quick_actions" -> UiDraw.Icon.COMMAND;
			case "pack_xray" -> UiDraw.Icon.CUBE;
			case "sound_inspector" -> UiDraw.Icon.SOUND;
			case "performance_lab" -> UiDraw.Icon.PULSE;
			case "change_receipt" -> UiDraw.Icon.RECEIPT;
			default -> UiDraw.Icon.MODULES;
		};
	}

	private static UiDraw.Icon pageIcon(ControlPage target) {
		return switch (target) {
			case OVERVIEW -> UiDraw.Icon.OVERVIEW;
			case TOOLS -> UiDraw.Icon.TOOLS;
			case MODULES -> UiDraw.Icon.MODULES;
			case INSPECTOR -> UiDraw.Icon.INSPECTOR;
			case QUICK_ACTIONS -> UiDraw.Icon.COMMAND;
			case PACK_XRAY -> UiDraw.Icon.CUBE;
			case SOUND -> UiDraw.Icon.SOUND;
			case PERFORMANCE -> UiDraw.Icon.PULSE;
			case RECEIPT -> UiDraw.Icon.DIAGNOSTICS;
			case SETTINGS -> UiDraw.Icon.GEAR;
			case ABOUT -> UiDraw.Icon.INFO;
		};
	}

	private String sidebarLabel(ControlPage candidate, int labelMax) {
		String full = candidate.title();
		if (this.font.width(full) <= labelMax) {
			return full;
		}
		String medium = switch (candidate) {
			case OVERVIEW -> "Home";
			case RECEIPT -> "Diagnostics";
			case PERFORMANCE -> "Performance";
			case QUICK_ACTIONS -> "Actions";
			default -> full;
		};
		if (this.font.width(medium) <= labelMax) {
			return medium;
		}
		return switch (candidate) {
			case RECEIPT -> "Diag";
			case PERFORMANCE -> "Perf";
			case SETTINGS -> "Set";
			default -> medium;
		};
	}

	private static UiDraw.Icon toolIcon(ToolCatalog.Tool tool) {
		return switch (tool.id()) {
			case "inspector" -> UiDraw.Icon.SEARCH;
			case "quick_actions" -> UiDraw.Icon.COMMAND;
			case "pack_xray" -> UiDraw.Icon.CUBE;
			case "sound_inspector" -> UiDraw.Icon.SOUND;
			case "input_scope" -> UiDraw.Icon.POWER;
			default -> UiDraw.Icon.MODULES;
		};
	}

	private static ControlPage toolTarget(ToolCatalog.Tool tool) {
		return switch (tool.id()) {
			case "inspector" -> ControlPage.INSPECTOR;
			case "quick_actions" -> ControlPage.QUICK_ACTIONS;
			case "pack_xray" -> ControlPage.PACK_XRAY;
			case "sound_inspector" -> ControlPage.SOUND;
			default -> ControlPage.MODULES;
		};
	}

	private List<ToolCatalog.Tool> filterTools(ControlClient control) {
		String needle = query(ControlPage.TOOLS).trim().toLowerCase(Locale.ROOT);
		List<ToolCatalog.Tool> result = new ArrayList<>();
		for (ToolCatalog.Tool tool : ToolCatalog.TOOLS) {
			if (toolsFavoritesOnly && !control.isToolFavorite(tool.id())) {
				continue;
			}
			if (!needle.isEmpty() && !matchesTool(tool, needle)) {
				continue;
			}
			result.add(tool);
		}
		return List.copyOf(result);
	}

	private static boolean matchesTool(ToolCatalog.Tool tool, String needle) {
		return contains(tool.id(), needle) || contains(tool.name(), needle) || contains(tool.shortName(), needle)
				|| contains(tool.category(), needle) || contains(tool.description(), needle);
	}

	private ToolCatalog.Tool selectedTool() {
		if (selectedIndex < 0 || selectedIndex >= visibleTools.size()) {
			return null;
		}
		return visibleTools.get(selectedIndex);
	}

	private boolean toolMatchesPage(ToolCatalog.Tool tool) {
		if ("input_scope".equals(tool.id())) {
			return this.page == ControlPage.MODULES
					&& query(ControlPage.MODULES).toLowerCase(Locale.ROOT).contains("input scope");
		}
		if ("modules".equals(tool.id())) {
			return this.page == ControlPage.MODULES
					&& !query(ControlPage.MODULES).toLowerCase(Locale.ROOT).contains("input scope");
		}
		return this.page == toolTarget(tool);
	}

	private void openTool(ToolCatalog.Tool tool) {
		if (tool == null) {
			return;
		}
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.clearFeedback();
		}
		if ("input_scope".equals(tool.id())) {
			queries.put(ControlPage.MODULES, "Input Scope");
			this.page = ControlPage.MODULES;
			applyPageState();
			return;
		}
		if ("modules".equals(tool.id())) {
			queries.put(ControlPage.MODULES, "");
		}
		ControlPage target = toolTarget(tool);
		if (this.page == target) {
			if ("modules".equals(tool.id())) {
				applyPageState();
			}
			return;
		}
		this.page = target;
		applyPageState();
	}

	private void toggleFavorite(ToolCatalog.Tool tool) {
		ControlClient control = ControlClient.get();
		ControlClient.ToggleResult result = control.toggleToolFavorite(tool.id());
		if (result == ControlClient.ToggleResult.ADDED) {
			control.setFeedback("Favorited " + tool.name() + ".");
		} else if (result == ControlClient.ToggleResult.REMOVED) {
			control.setFeedback("Unfavorited " + tool.name() + ".");
		} else if (result == ControlClient.ToggleResult.LIMIT_REACHED) {
			control.setFeedback("Favorite limit reached (" + ControlConfig.MAX_FAVORITE_TOOLS + ").");
		}
		refreshCaches();
	}

	private void toggleShortcut(ToolCatalog.Tool tool) {
		ControlClient control = ControlClient.get();
		ControlClient.ToggleResult result = control.toggleSidebarShortcut(tool.id());
		if (result == ControlClient.ToggleResult.ADDED) {
			control.setFeedback("Pinned " + tool.name() + " to sidebar.");
		} else if (result == ControlClient.ToggleResult.REMOVED) {
			control.setFeedback("Unpinned " + tool.name() + " from sidebar.");
		} else if (result == ControlClient.ToggleResult.LIMIT_REACHED) {
			control.setFeedback("Shortcut limit: " + ControlConfig.MAX_SIDEBAR_SHORTCUTS + " max.");
		}
		refreshCaches();
	}

	private int searchFieldX(int contentX, int contentW) {
		return contentX + contentW - searchWidth(contentW);
	}

	private void drawHeader(GuiGraphics g, int x, int y, int w, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		ControlClient active = control == null ? null : control;
		String title = this.page.title();
		int searchW = searchWidth(w);
		int fieldX = searchFieldX(x, w);
		int fieldY = y + 13;
		int titleMax = searchVisible ? Math.max(40, fieldX - 10 - x) : w;
		g.drawString(this.font, UiDraw.ellipsize(this.font, title, titleMax), x, y + 7, theme.text, true);
		String subtitle = this.page.subtitle();
		int subtitleColor = theme.muted;
		String feedback = active == null ? null : active.currentFeedback();
		if (feedback != null) {
			subtitle = feedback;
			subtitleColor = theme.success;
		} else if (active != null && active.configNotice() != null) {
			subtitle = "Config: " + active.configNotice();
			subtitleColor = theme.warn;
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, subtitle, titleMax), x, y + 20, subtitleColor, false);
		if (searchBox != null && searchVisible) {
			searchFieldX = fieldX;
			searchFieldY = fieldY;
			searchFieldW = searchW;
			searchFieldH = 22;
			int textX = fieldX + 25;
			int textY = fieldY + 7;
			boolean focused = this.getFocused() == searchBox;
			if (searchBox.getX() != textX || searchBox.getY() != textY) {
				searchBox.setX(textX);
				searchBox.setY(textY);
			}
			int fieldW = Math.max(20, searchW - 33);
			if (searchBox.getWidth() != fieldW) {
				searchBox.setWidth(fieldW);
			}
			if (focused) {
				UiDraw.rounded(g, fieldX - 1, fieldY - 1, searchW + 2, 24, theme.accentDim);
			}
			UiDraw.card(g, fieldX, fieldY, searchW, 22, theme.input, focused ? theme.accent : theme.border);
			UiDraw.icon(g, UiDraw.Icon.SEARCH, fieldX + 8, fieldY + 6, 9, focused ? theme.accent : theme.faint);
			if (searchBox.getValue().isEmpty()) {
				int placeholderX = textX + (focused ? 5 : 0);
				int placeholderW = Math.max(10, fieldW - (focused ? 5 : 0));
				g.drawString(this.font, UiDraw.ellipsize(this.font, searchHint(this.page), placeholderW),
						placeholderX, textY, focused ? theme.muted : theme.faint, false);
			}
		}
		boolean reduced = reducedMotion();
		float progress = reduced ? 1.0F : Math.min(1.0F, (Util.getMillis() - pageSwitchMillis) / 200.0F);
		float eased = 1.0F - (float) Math.pow(1.0F - progress, 3);
		int underline = Math.max(10, (int) (52 * eased));
		g.fill(x, y + 46, x + Math.min(w, underline), y + 48, theme.accent);
		if (!reduced && progress < 1.0F) {
			int soft = ((int) ((1.0F - eased) * 90.0F) << 24) | (theme.accent & 0x00FFFFFF);
			g.fill(x + underline, y + 47, Math.min(x + w, x + underline + 28), y + 48, soft);
		}
	}

	private boolean reducedMotion() {
		ControlClient control = ControlClient.getOrNull();
		return control != null && control.config().reducedMotion;
	}

	private int beginScroll(GuiGraphics g, int x, int y, int w, int h) {
		g.enableScissor(x, y, x + w, y + h);
		scrollbarVisible = false;
		scrollbarThumbY = 0;
		scrollbarThumbH = 0;
		scrollbarTrackY = 0;
		scrollbarTrackH = 0;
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
			scrollbarVisible = true;
			scrollbarThumbY = thumbY;
			scrollbarThumbH = thumbH;
			scrollbarTrackY = trackY;
			scrollbarTrackH = trackH;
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
			fill = theme.accent;
			border = hover ? theme.accentText : theme.accent;
			textColor = hover ? 0xFF101214 : 0xFF14161A;
		} else {
			fill = hover ? theme.buttonHover : theme.button;
			border = hover ? theme.borderStrong : theme.border;
		}
		UiDraw.card(g, x, y, w, h, fill, border);
		String clipped = UiDraw.ellipsize(this.font, label, w - 8);
		int textY = y + Math.max(0, (h - 8) / 2);
		int textX = x + Math.max(4, (w - this.font.width(clipped)) / 2);
		g.drawString(this.font, clipped, textX, textY, textColor, false);
		return hover;
	}

	private List<String> cachedWrap(String text, int width) {
		int safeWidth = Math.max(1, width);
		String key = text == null ? "" : text;
		Map<Integer, List<String>> byWidth = wrapCache.get(key);
		if (byWidth == null) {
			byWidth = new LinkedHashMap<>(4);
			wrapCache.put(key, byWidth);
		}
		List<String> cached = byWidth.get(safeWidth);
		if (cached == null) {
			cached = List.copyOf(UiDraw.wrap(this.font, key, safeWidth));
			byWidth.put(safeWidth, cached);
		}
		return cached;
	}

	private void drawBrandMark(GuiGraphics g, int x, int y, int size) {
		UiDraw.brand(g, x, y, size, theme.accentText, theme.accent, UiDraw.shade(theme.accent, 0.62F),
				theme.input, theme.text);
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

	private static String graphAxisMs(long nanos) {
		double ms = Math.max(0L, nanos) / 1_000_000.0;
		return ms >= 10.0 ? String.format(Locale.ROOT, "%.0f ms", ms) : String.format(Locale.ROOT, "%.1f ms", ms);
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
			this.setFocused(null);
		});
	}

	private void executePalette(PaletteResult result) {
		result.action().run();
		if (this.minecraft != null && this.minecraft.screen == this) {
			refreshCaches();
			refreshSelectedKeybindDetail();
		}
	}

	private void enableModuleFromPage(ControlModule module) {
		ControlClient control = ControlClient.get();
		control.setModuleEnabled(module, true);
		refreshEnvironment();
		refreshKeybindData();
		refreshCaches();
		refreshSelectedKeybindDetail();
		if (module == control.performanceLabModule()) {
			perfSnapshotAt = 0L;
			updatePerfSnapshot(true);
			refreshPerfSessions();
		} else if (module == control.changeReceiptModule()) {
			refreshReceipt();
		} else if (module == control.packXrayModule()) {
			xrayGeneration = -1;
			xrayRequested = false;
			xrayReport = null;
			ensureXrayReport();
		} else if (module == control.soundInspectorModule()) {
			soundGeneration = -1;
			soundSelectedEvent = null;
			soundReport = null;
			soundDetailLinesReport = null;
			refreshSoundData();
			refreshMixerRows();
		}
		control.setFeedback(module.name() + " enabled.");
	}

	private int drawDisabledPage(GuiGraphics g, int x, int y, int w, int h, ControlModule module, String message,
			UiDraw.Icon icon, int mouseX, int mouseY) {
		int pad = 14;
		int textW = Math.max(40, w - pad * 2);
		int msgLines = Math.max(1, cachedWrap(message, textW).size());
		int msgH = msgLines * 10;
		int iconSize = 26;
		int cardH = pad + iconSize + 10 + msgH + 10 + 21 + pad;
		UiDraw.card(g, x, y, w, cardH, theme.panel, theme.border);
		UiDraw.rounded(g, x + pad, y + pad, iconSize, iconSize, theme.accentDim);
		UiDraw.icon(g, icon, x + pad + 8, y + pad + 8, 10, theme.accent);
		int tx = x + pad + iconSize + 10;
		int titleW = Math.max(20, x + w - pad - tx);
		g.drawString(this.font, UiDraw.ellipsize(this.font, module.name() + " is off", titleW), tx, y + pad + 3, theme.text, true);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Enable it to use this page.", titleW), tx, y + pad + 15, theme.muted, false);
		int by = y + pad + iconSize + 10;
		drawWrapped(g, message, x + pad, by, textW, theme.muted, y + cardH - pad, msgLines);
		int buttonY = y + cardH - pad - 21;
		String label = "Enable " + module.name();
		int buttonW = Math.min(Math.max(104, this.font.width(label) + 24), Math.max(60, textW));
		disabledButtonX = x + pad;
		disabledButtonY = buttonY;
		disabledButtonW = buttonW;
		disabledButtonH = 21;
		drawButton(g, label, disabledButtonX, disabledButtonY, buttonW, 21, mouseX, mouseY, true);
		hit(disabledButtonX, disabledButtonY, buttonW, 21, () -> enableModuleFromPage(module));
		return y + cardH;
	}

	// PAGE_TOOLS
	private void drawToolsPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		toolsViewportH = h;
		toolSelectedX = 0;
		toolSelectedY = 0;
		toolSelectedW = 0;
		toolSelectedH = 0;
		toolFavoriteSelectedX = 0;
		toolFavoriteSelectedY = 0;
		toolFavoriteSelectedW = 0;
		toolFavoriteSelectedH = 0;
		toolPinSelectedX = 0;
		toolPinSelectedY = 0;
		toolPinSelectedW = 0;
		toolPinSelectedH = 0;
		toolCard0X = 0;
		toolCard0Y = 0;
		toolCard0W = 0;
		toolCard0H = 0;
		toolFavorite0X = 0;
		toolFavorite0Y = 0;
		toolFavorite0W = 0;
		toolFavorite0H = 0;
		toolPin0X = 0;
		toolPin0Y = 0;
		toolPin0W = 0;
		toolPin0H = 0;
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 12;
		int tw = w - 24;
		int chipY = cy + 8;
		int allW = Math.max(42, this.font.width("All") + 18);
		String favLabel = toolsFavoritesLabel;
		int favW = Math.max(64, this.font.width(favLabel) + 18);
		int hintX = tx + allW + favW + 16;
		boolean inlineHint = hintX + this.font.width(TOOLS_HINT) <= tx + tw;
		int toolbarH = inlineHint ? 34 : 44;
		UiDraw.card(g, x, cy, w, toolbarH, theme.panel, theme.border);
		toolsAllFilterX = tx;
		toolsAllFilterY = chipY;
		toolsAllFilterW = allW;
		toolsAllFilterH = 18;
		toolsFavoritesFilterX = tx + allW + 6;
		toolsFavoritesFilterY = chipY;
		toolsFavoritesFilterW = favW;
		toolsFavoritesFilterH = 18;
		drawButton(g, "All", tx, chipY, allW, 18, mouseX, mouseY, !toolsFavoritesOnly);
		hit(tx, chipY, allW, 18, () -> {
			toolsFavoritesOnly = false;
			selectedIndex = 0;
			pageScroll = 0;
			refreshCaches();
		});
		drawButton(g, favLabel, tx + allW + 6, chipY, favW, 18, mouseX, mouseY, toolsFavoritesOnly);
		hit(tx + allW + 6, chipY, favW, 18, () -> {
			toolsFavoritesOnly = true;
			selectedIndex = 0;
			pageScroll = 0;
			refreshCaches();
		});
		if (inlineHint) {
			g.drawString(this.font, TOOLS_HINT, hintX, chipY + 5, theme.faint, false);
		} else {
			g.drawString(this.font, UiDraw.ellipsize(this.font, TOOLS_HINT, tw), tx, cy + 29, theme.faint, false);
		}
		cy += toolbarH + 8;

		if (visibleTools.isEmpty()) {
			int emptyH = 44;
			UiDraw.card(g, x, cy, w, emptyH, theme.panel, theme.border);
			String message = toolsFavoritesOnly && query(ControlPage.TOOLS).isBlank()
					? "No favorite tools yet. Use the star on a tool card."
					: "No tools match this search.";
			drawWrapped(g, message, tx, cy + 10, tw, theme.muted, cy + emptyH - 4, 2);
			cy += emptyH;
			toolsGridTopOffset = cy - y0;
			endScroll(g, x, y, w, h, cy - y0);
			return;
		}

		int cols = w >= 340 ? 2 : 1;
		int gap = 8;
		int cardW = Math.max(60, (w - gap * (cols - 1)) / cols);
		int cardH = 80;
		toolsCols = cols;
		toolsGap = gap;
		toolsCardH = cardH;
		toolsGridTopOffset = cy - y0;
		for (int i = 0; i < visibleTools.size(); i++) {
			ToolCatalog.Tool tool = visibleTools.get(i);
			int row = i / cols;
			int col = i % cols;
			int cx = x + col * (cardW + gap);
			int cardY = cy + row * (cardH + gap);
			boolean selected = i == selectedIndex;
			boolean hover = inside(mouseX, mouseY, cx, cardY, cardW, cardH);
			if (i == 0) {
				toolCard0X = cx;
				toolCard0Y = cardY;
				toolCard0W = cardW;
				toolCard0H = cardH;
			}
			UiDraw.card(g, cx, cardY, cardW, cardH, selected ? theme.panelAlt : (hover ? theme.panelHover : theme.panel),
					selected ? theme.accent : (hover ? theme.borderStrong : theme.border));
			if (selected) {
				g.fill(cx + 1, cardY + 8, cx + 3, cardY + cardH - 8, theme.accent);
			}
			int iconTile = 22;
			UiDraw.rounded(g, cx + 10, cardY + 10, iconTile, iconTile, theme.accentDim);
			UiDraw.icon(g, toolIcon(tool), cx + 10 + 6, cardY + 10 + 6, 10, theme.accent);
			if (selected) {
				toolSelectedX = cx;
				toolSelectedY = cardY;
				toolSelectedW = cardW;
				toolSelectedH = cardH;
			}
			int nameX = cx + 10 + iconTile + 8;
			int nameMax = Math.max(20, cardW - 90);
			g.drawString(this.font, UiDraw.ellipsize(this.font, tool.name(), nameMax), nameX, cardY + 11, theme.text, true);
			String status = i < toolStatusLabels.length ? toolStatusLabels[i] : tool.category();
			g.drawString(this.font, UiDraw.ellipsize(this.font, status, nameMax), nameX,
					cardY + 23, toolStatusColor(control, tool), false);
			drawWrapped(g, tool.description(), cx + 10, cardY + 38, cardW - 20, theme.muted, cardY + cardH - 6, 3);

			int btnY = cardY + 8;
			int pinX = cx + cardW - 8 - 16;
			int starX = pinX - 4 - 16;
			boolean favorite = control.isToolFavorite(tool.id());
			boolean pinned = control.isSidebarShortcut(tool.id());
			drawIconToggle(g, starX, btnY, 16, 16, UiDraw.Icon.STAR, favorite, mouseX, mouseY);
			drawIconToggle(g, pinX, btnY, 16, 16, UiDraw.Icon.PIN, pinned, mouseX, mouseY);
			if (i == 0) {
				toolFavorite0X = starX;
				toolFavorite0Y = btnY;
				toolFavorite0W = 16;
				toolFavorite0H = 16;
				toolPin0X = pinX;
				toolPin0Y = btnY;
				toolPin0W = 16;
				toolPin0H = 16;
			}
			if (selected) {
				toolFavoriteSelectedX = starX;
				toolFavoriteSelectedY = btnY;
				toolFavoriteSelectedW = 16;
				toolFavoriteSelectedH = 16;
				toolPinSelectedX = pinX;
				toolPinSelectedY = btnY;
				toolPinSelectedW = 16;
				toolPinSelectedH = 16;
			}
			final int index = i;
			hit(cx, cardY, cardW, cardH, () -> {
				selectedIndex = index;
				openTool(tool);
			});
			hit(starX, btnY, 16, 16, () -> {
				selectedIndex = index;
				toggleFavorite(tool);
			});
			hit(pinX, btnY, 16, 16, () -> {
				selectedIndex = index;
				toggleShortcut(tool);
			});
		}
		int rows = (visibleTools.size() + cols - 1) / cols;
		cy += rows * (cardH + gap) - gap;
		endScroll(g, x, y, w, h, cy - y0);
	}

	private static String toolStatus(ControlClient control, ToolCatalog.Tool tool) {
		ControlModule module = tool.moduleId() == null ? null : control.modules().find(tool.moduleId());
		if (tool.experimental()) {
			return module != null && module.isEnabled() ? "On" : "Off";
		}
		if (module == null) {
			return control.modules().size() + " modules";
		}
		return module.isEnabled() ? "Enabled" : "Disabled";
	}

	private int toolStatusColor(ControlClient control, ToolCatalog.Tool tool) {
		ControlModule module = tool.moduleId() == null ? null : control.modules().find(tool.moduleId());
		if (tool.experimental()) {
			return theme.warn;
		}
		if (module == null) {
			return theme.accentText;
		}
		return module.isEnabled() ? theme.success : theme.faint;
	}

	private void drawIconToggle(GuiGraphics g, int x, int y, int w, int h, UiDraw.Icon icon, boolean active,
			int mouseX, int mouseY) {
		boolean hover = inside(mouseX, mouseY, x, y, w, h);
		UiDraw.card(g, x, y, w, h, active ? theme.accentDim : (hover ? theme.buttonHover : theme.button),
				active ? theme.accent : (hover ? theme.borderStrong : theme.border));
		UiDraw.icon(g, icon, x + (w - 9) / 2, y + (h - 9) / 2, 9,
				active ? theme.accent : (hover ? theme.text : theme.faint));
	}

	// PAGE_MODULES
	private void drawModulesPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		boolean twoCol = w >= 270;
		int listW = twoCol ? Math.min(212, Math.max(124, (int) (w * 0.42F))) : w;
		int listH = twoCol ? h : Math.max(56, Math.min(132, (int) (h * 0.48F)));
		UiDraw.card(g, x, y, listW, listH, theme.panel, theme.border);
		int pad = 4;
		int innerY = y + pad;
		int innerH = Math.max(12, listH - pad * 2);
		int rowH = Math.min(38, Math.max(24, innerH / Math.max(1, visibleModules.size())));
		boolean compactRows = rowH < 34;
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
				if (i == 0) {
					moduleRow0X = rowX;
					moduleRow0Y = rowY;
					moduleRow0W = rowW;
					moduleRow0H = rowH - 2;
				}
				if (selected) {
					UiDraw.rounded(g, rowX, rowY, rowW, rowH - 2, theme.accentDim);
					g.fill(rowX + 4, rowY + 5, rowX + 6, rowY + rowH - 7, theme.accent);
				} else if (hover) {
					UiDraw.rounded(g, rowX, rowY, rowW, rowH - 2, theme.panelAlt);
				}
				boolean showIcon = rowW >= 164;
				int iconX = rowX + 8;
				if (showIcon) {
					UiDraw.icon(g, moduleIcon(module), iconX, rowY + Math.max(0, (rowH - 9) / 2), 9,
							selected ? theme.accent : theme.faint);
				}
				int labelX = showIcon ? rowX + 22 : rowX + 8;
				int pillW = this.font.width(module.isEnabled() ? "ON" : "OFF") + 12;
				int pillX = rowX + rowW - pillW - 4;
				int pillY = rowY + Math.max(2, (rowH - 16) / 2);
				int textW = Math.max(20, pillX - labelX - 4);
				boolean showBadge = module.experimental() && rowW >= 190;
				String displayName = module.name();
				if (!showBadge && this.font.width(displayName) > textW) {
					displayName = shortModuleName(module);
				}
				String nameLabel = UiDraw.ellipsize(this.font, displayName, textW - (showBadge ? UiDraw.badgeWidth(this.font, "Experimental") + 5 : 0));
				int nameY = rowY + (compactRows ? 4 : 7);
				g.drawString(this.font, nameLabel, labelX, nameY, theme.text, false);
				if (showBadge) {
					UiDraw.badge(g, this.font, "Experimental", labelX + this.font.width(nameLabel) + 4, nameY - 1, theme.warn, 0x334F3C1C);
				}
				g.drawString(this.font, UiDraw.ellipsize(this.font, moduleListSubtitle(module), textW), labelX,
						rowY + (compactRows ? 15 : 21), theme.muted, false);
				int pillBg = module.isEnabled() ? 0x3356C596 : theme.button;
				int pillFg = module.isEnabled() ? theme.success : theme.faint;
				UiDraw.rounded(g, pillX, pillY, pillW, 14, pillBg);
				String pillText = module.isEnabled() ? "ON" : "OFF";
				g.drawString(this.font, pillText, pillX + (pillW - this.font.width(pillText)) / 2, pillY + 3, pillFg, false);
				final int index = indexOfModule(module);
				hit(rowX, rowY, rowW, rowH - 2, () -> selectedIndex = index);
				hit(pillX, pillY, pillW, 14, () -> {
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
		int tx = detailX + 12;
		int ty = detailY + 11;
		int tw = detailW - 24;
		int bottom = detailY + detailH - 11;
		boolean hotkeyModule = selected == control.inputScopeModule();
		int controlsHeight = 20 + 7 + (hotkeyModule ? 31 : 0);
		int controlsY = bottom - controlsHeight;
		if (controlsY < detailY + 22) {
			controlsY = detailY + 22;
		}
		int textBottom = Math.max(ty + 10, controlsY - 4);
		boolean showBadge = selected.experimental() && tw > 110;
		int badgeW = UiDraw.badgeWidth(this.font, "Experimental");
		boolean badgeSameLine = !showBadge || this.font.width(selected.name()) + 6 + badgeW <= tw;
		String detailName = UiDraw.ellipsize(this.font, selected.name(), badgeSameLine && showBadge ? tw - badgeW - 6 : tw);
		g.drawString(this.font, detailName, tx, ty, theme.text, true);
		if (showBadge && badgeSameLine) {
			UiDraw.badge(g, this.font, "Experimental", tx + this.font.width(detailName) + 5, ty, theme.warn, 0x33352A12);
		}
		ty += 11;
		if (showBadge && !badgeSameLine && ty + 10 <= textBottom) {
			UiDraw.badge(g, this.font, "Experimental", tx, ty, theme.warn, 0x33352A12);
			ty += 12;
		}
		ty = drawWrapped(g, selected.description(), tx, ty, tw, theme.muted, textBottom, 6);
		ty = Math.min(ty + 4, controlsY);
		int infoBottom = Math.max(ty + 9, controlsY - 3);
		String status = selected.isEnabled() ? "Status: Enabled" : "Status: Disabled";
		if (ty + 10 <= infoBottom) {
			g.fill(tx, ty + 2, tx + 4, ty + 6, selected.isEnabled() ? theme.success : theme.faint);
			g.drawString(this.font, UiDraw.ellipsize(this.font, status, tw - 8), tx + 8, ty,
					selected.isEnabled() ? theme.success : theme.muted, false);
			ty += 11;
		}
		if (ty + 10 <= infoBottom && selected == control.performanceLabModule()) {
			String sampling = control.performanceLab().isActive() ? "Sampling: Active (bounded, opt-in)" : "Sampling: Off";
			g.drawString(this.font, UiDraw.ellipsize(this.font, sampling, tw), tx, ty,
					control.performanceLab().isActive() ? theme.accentText : theme.muted, false);
			ty += 10;
		} else if (ty + 10 <= infoBottom && selected == control.changeReceiptModule()) {
			String base = control.changeReceipt().hasBaseline() ? "Baseline: Saved locally" : "Baseline: Not saved yet";
			g.drawString(this.font, UiDraw.ellipsize(this.font, base, tw), tx, ty,
					control.changeReceipt().hasBaseline() ? theme.success : theme.muted, false);
			ty += 10;
		} else if (ty + 10 <= infoBottom && selected == control.packXrayModule()) {
			String info = "Backend: resource-pack models and textures";
			g.drawString(this.font, UiDraw.ellipsize(this.font, info, tw), tx, ty, theme.muted, false);
			ty += 10;
		} else if (ty + 10 <= infoBottom && selected == control.inspectorModule()) {
			String info = conflictReport.confirmed().size() + " confirmed, " + conflictReport.potential().size()
					+ " potential, " + conflictReport.contextSeparated().size() + " context";
			g.drawString(this.font, UiDraw.ellipsize(this.font, info, tw), tx, ty, theme.muted, false);
			ty += 10;
		}
		ty = Math.min(ty + 2, controlsY);
		int btnW = Math.min(146, tw);
		int btnH = 20;
		if (ty + btnH > bottom) {
			return;
		}
		drawButton(g, selected.isEnabled() ? "Disable module" : "Enable module", tx, ty, btnW, btnH, mouseX, mouseY, !selected.isEnabled());
		hit(tx, ty, btnW, btnH, () -> {
			control.toggleModule(selected);
			refreshCaches();
			updatePerfSnapshot(false);
		});
		ty += btnH + 7;
		if (hotkeyModule && ty + 27 <= bottom) {
			drawHotkeyRow(g, tx, ty, tw, "Arm hotkey", control.inputScopeKeyMapping().getTranslatedKeyMessage().getString(),
					HotkeyKind.INPUT_SCOPE, mouseX, mouseY);
		}
	}

	// PAGE_INSPECTOR
	private void drawInspectorPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		if (!control.inspectorModule().isEnabled()) {
			drawDisabledPage(g, x, y, w, h, control.inspectorModule(),
					"Inspect open screens, keybinds, origins, conflicts and Input Scope routes without changing bindings on its own.",
					UiDraw.Icon.SEARCH, mouseX, mouseY);
			return;
		}
		boolean twoCol = w >= 280;
		int gap = 10;
		int leftW = twoCol ? Math.max(112, Math.min(168, (int) (w * 0.36F))) : w;
		int leftH = twoCol ? h : Math.min(96, Math.max(62, (int) (h * 0.36F)));
		int rightX = twoCol ? x + leftW + gap : x;
		int rightY = twoCol ? y : y + leftH + gap;
		int rightW = twoCol ? w - leftW - gap : w;
		int rightH = twoCol ? h : Math.max(0, h - leftH - gap);
		drawInspectorSidePanel(g, x, y, leftW, leftH, control);
		if (rightH <= 28) {
			return;
		}
		UiDraw.card(g, rightX, rightY, rightW, rightH, theme.panel, theme.border);
		int rx = rightX + 12;
		int ry = rightY + 10;
		int rw = rightW - 24;
		int rBottom = rightY + rightH - 10;
		int filterW = Math.min(84, Math.max(56, rw / 2));
		int filterX = rx + rw - filterW;
		int titleMax = Math.max(20, filterX - rx - 6);
		String title = "Keybinds " + visibleKeybinds.size() + "/" + allKeybinds.size();
		if (this.font.width(title) > titleMax) {
			title = "Keybinds";
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, title, titleMax), rx, ry + 3,
				conflicts.isEmpty() ? theme.success : theme.text, true);
		drawButton(g, "Filter: " + inspectorFilter.label, filterX, ry, filterW, 16, mouseX, mouseY, false);
		hit(filterX, ry, filterW, 16, () -> {
			inspectorFilter = inspectorFilter.next();
			selectedIndex = 0;
			scrollOffset = 0;
			refreshCaches();
			refreshSelectedKeybindDetail();
		});
		ry += 19;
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
		int listTop = ry + 4;
		int detailH = Math.min(56, Math.max(0, rightH - 72));
		int detailY = rightY + rightH - detailH - 8;
		int listBottom = (detailH > 0 ? detailY - 5 : rBottom);
		int listH = Math.max(8, listBottom - listTop);
		boolean compactRows = listH < 50;
		int rowH = compactRows ? 15 : 23;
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
					g.fill(rx + 2, rowY + 4, rx + 4, rowY + rowH - 5, theme.accent);
				} else if (hover) {
					UiDraw.rounded(g, rx, rowY, rw, rowH - 1, theme.panelAlt);
				}
				int markerColor = kind == ConflictKind.CONFIRMED ? theme.warn
						: (kind == ConflictKind.POTENTIAL ? theme.accentText
						: (kind == ConflictKind.CONTEXT_SEPARATED ? theme.faint : theme.success));
				g.fill(rx + 3, rowY + (rowH - 10) / 2, rx + 5, rowY + (rowH - 10) / 2 + 7, markerColor);
				String display = entry.boundKeyDisplay();
				int displayW = this.font.width(display);
				int keyW = Math.min(displayW + 10, Math.max(18, rw / 3));
				int keyX = rx + rw - keyW - 4;
				int nameMax = Math.max(20, keyX - rx - 10);
				String label = (kind == ConflictKind.CONFIRMED ? "! " : (kind == ConflictKind.CONTEXT_SEPARATED ? "~ " : "")) + entry.name();
				int rowTextY = rowY + (compactRows ? 3 : 4);
				g.drawString(this.font, UiDraw.ellipsize(this.font, label, nameMax), rx + 9, rowTextY,
						kind == ConflictKind.CONFIRMED ? theme.warn : theme.text, false);
				UiDraw.rounded(g, keyX, rowY + Math.max(1, (rowH - 12) / 2), keyW, 12, theme.button);
				String keyLabel = UiDraw.ellipsize(this.font, display, keyW - 6);
				g.drawString(this.font, keyLabel, keyX + Math.max(1, (keyW - this.font.width(keyLabel)) / 2),
						rowY + Math.max(1, (rowH - 12) / 2) + 2, entry.unbound() ? theme.faint : theme.accentText, false);
				if (!compactRows) {
					g.drawString(this.font, UiDraw.ellipsize(this.font, entry.category() + " - " + entry.originOrUnknown(), nameMax + 4),
							rx + 9, rowY + 14, theme.muted, false);
				}
				final int index = i;
				hit(rx, rowY, rw, rowH - 1, () -> {
					selectedIndex = index;
					keybindRebindTarget = null;
					refreshSelectedKeybindDetail();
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
		if (!control.quickActionsModule().isEnabled()) {
			drawDisabledPage(g, x, y, w, h, control.quickActionsModule(),
					"Search Control pages, vanilla settings, keybinds and installed mod metadata from one local palette.",
					UiDraw.Icon.COMMAND, mouseX, mouseY);
			return;
		}
		UiDraw.card(g, x, y, w, h, theme.panel, theme.border);
		int tx = x + 12;
		int tw = w - 24;
		int listTop = y + 12;
		int detailH = 24;
		int listBottom = y + h - detailH - 2;
		int rowH = 26;
		int visible = Math.max(1, (listBottom - listTop) / rowH);
		visibleListRows = visible;
		clampScroll(visible);
		if (paletteResults.isEmpty()) {
			drawWrapped(g, "No results. Try \"video\", \"key\", \"sodium\" or a mod name.",
					tx, y + 12, tw, theme.muted, listBottom, 4);
		} else {
			g.enableScissor(tx, listTop, tx + tw, listBottom);
			int end = Math.min(paletteResults.size(), scrollOffset + visible);
			for (int i = scrollOffset; i < end; i++) {
				PaletteResult result = paletteResults.get(i);
				int rowY = listTop + (i - scrollOffset) * rowH;
				if (rowY + rowH > listBottom) {
					break;
				}
				boolean selected = i == selectedIndex;
				boolean hover = inside(mouseX, mouseY, tx, rowY, tw, rowH - 3);
				if (selected) {
					UiDraw.rounded(g, tx, rowY, tw, rowH - 3, theme.accentDim);
					g.fill(tx + 4, rowY + 5, tx + 6, rowY + rowH - 8, theme.accent);
				} else if (hover) {
					UiDraw.rounded(g, tx, rowY, tw, rowH - 3, theme.panelAlt);
				}
				String category = result.category();
				int catW = this.font.width(category);
				int titleMax = Math.max(30, tw - catW - 22);
				g.drawString(this.font, UiDraw.ellipsize(this.font, result.title(), titleMax), tx + 12, rowY + 4, selected ? theme.accentText : theme.text, false);
				g.drawString(this.font, category, tx + tw - catW - 8, rowY + 4,
						result.infoOnly() ? theme.muted : (selected ? theme.accentText : theme.faint), false);
				g.drawString(this.font, UiDraw.ellipsize(this.font, result.description(), tw - 22), tx + 12, rowY + 14, theme.muted, false);
				final int index = i;
				final PaletteResult captured = result;
				hit(tx, rowY, tw, rowH - 3, () -> {
					selectedIndex = index;
					executePalette(captured);
				});
			}
			g.disableScissor();
			drawListScrollbar(g, x + w - 7, listTop, Math.max(8, listBottom - listTop - 2), scrollOffset, visible, paletteResults.size());
		}
		String detail = "No results";
		if (!paletteResults.isEmpty() && selectedIndex >= 0 && selectedIndex < paletteResults.size()) {
			PaletteResult selected = paletteResults.get(selectedIndex);
			detail = selected.description() + (selected.infoOnly() ? " (information only)" : "");
		}
		g.fill(tx, y + h - detailH - 1, tx + tw, y + h - detailH, theme.border);
		g.drawString(this.font, UiDraw.ellipsize(this.font, detail, tw), tx, y + h - 15, theme.muted, false);
	}

	// PAGE_SETTINGS
	private void drawSettingsPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 12;
		int tw = w - 24;
		int hotkeyCardH = 96;
		UiDraw.card(g, x, cy, w, hotkeyCardH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Hotkeys", tx, cy + 9, theme.accent);
		int row1Y = cy + 24;
		int row2Y = cy + 54;
		drawHotkeyRow(g, tx, row1Y, tw, "Control Home hotkey",
				control.controlKeyMapping().getTranslatedKeyMessage().getString(), HotkeyKind.CONTROL_HOME, mouseX, mouseY);
		drawHotkeyRow(g, tx, row2Y, tw, "Input Scope arm hotkey",
				control.inputScopeKeyMapping().getTranslatedKeyMessage().getString(), HotkeyKind.INPUT_SCOPE, mouseX, mouseY);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Default F10. /control always works.", tw),
				tx, cy + 83, theme.muted, false);
		cy += hotkeyCardH + 8;

		int appearanceH = 92;
		UiDraw.card(g, x, cy, w, appearanceH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Appearance", tx, cy + 9, theme.accent);
		g.drawString(this.font, "Accent", tx, cy + 28, theme.text, false);
		int swatchX = tx + 48;
		for (AccentPalette palette : AccentPalette.values()) {
			int swatchY = cy + 24;
			boolean active = palette == theme.palette;
			boolean hover = inside(mouseX, mouseY, swatchX - 2, swatchY - 2, 18, 18);
			UiDraw.rounded(g, swatchX - 2, swatchY - 2, 18, 18, active ? theme.text : (hover ? theme.borderStrong : theme.border));
			UiDraw.rounded(g, swatchX, swatchY, 14, 14, palette.accent());
			final String key = palette.key();
			hit(swatchX - 2, swatchY - 2, 18, 18, () -> {
				control.setAccentColor(key);
				theme = UiTheme.current();
				control.setFeedback("Accent color: " + palette.label());
			});
			swatchX += 21;
		}
		if (swatchX + 14 <= tx + tw) {
			g.drawString(this.font, theme.palette.label(), swatchX + 2, cy + 28, theme.accentText, false);
		}
		g.drawString(this.font, "Reduced motion", tx, cy + 49, theme.text, false);
		boolean reduced = control.config().reducedMotion;
		int toggleW = 40;
		int toggleX = tx + 82;
		drawButton(g, reduced ? "ON" : "OFF", toggleX, cy + 44, toggleW, 16, mouseX, mouseY, reduced);
		hit(toggleX, cy + 44, toggleW, 16, () -> {
			control.setReducedMotion(!control.config().reducedMotion);
			control.setFeedback("Reduced motion: " + (control.config().reducedMotion ? "ON" : "OFF"));
		});
		drawWrapped(g, "Graphite theme only. Page animation is skipped when reduced motion is on.",
				tx, cy + 65, tw, theme.muted, cy + appearanceH - 4, 2);
		cy += appearanceH + 8;

		ControlConfig config = control.config();
		int configH = 78;
		UiDraw.card(g, x, cy, w, configH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Configuration - version " + config.configVersion, tx, cy + 9, theme.accent);
		int ky = cy + 24;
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
		int tx = x + 12;
		int tw = w - 24;
		String heroIntro = "No accounts, telemetry, backend, relay or paid APIs. Fabric API is the only additional required dependency.";
		int heroH = 40 + wrappedHeight(heroIntro, tw) + 8;
		UiDraw.card(g, x, cy, w, heroH, theme.panel, theme.border);
		drawBrandMark(g, tx, cy + 7, 16);
		g.drawString(this.font, "Control " + control.modVersion(), tx + 22, cy + 11, theme.text, true);
		String tagline = "Independent client-side Fabric mod";
		g.drawString(this.font, UiDraw.ellipsize(this.font, tagline, tw), tx, cy + 26, theme.accentText, false);
		int ty = cy + 40;
		drawWrapped(g, heroIntro, tx, ty, tw, theme.muted, cy + heroH - 5, 8);
		cy += heroH + 8;

		String launcher = EnvironmentInfo.launcherLabel();
		String modpack = EnvironmentInfo.modpackLabel();
		String renderer = EnvironmentInfo.rendererSummary(rendererInfo);
		String gpu = rendererInfo.vendor() + ("Unknown".equals(rendererInfo.version()) ? "" : " - " + rendererInfo.version());
		String graphics = "Graphics: " + gpu + ". Shader-pack and renderer-mod state are not inferred.";
		String compatNotes = environmentNotes.isEmpty() ? "" : "Compatibility notes: " + String.join(" ", environmentNotes);
		int compatNotesH = environmentNotes.isEmpty() ? 0 : wrappedHeight(compatNotes, tw);
		int envH = 24 + keyValueHeight("Launcher", launcher, tw) + keyValueHeight("Modpack", modpack, tw)
				+ keyValueHeight("Renderer", renderer, tw) + wrappedHeight(graphics, tw) + compatNotesH + 6;
		UiDraw.card(g, x, cy, w, envH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Environment", tx, cy + 9, theme.accent);
		int ey = cy + 24;
		int ebottom = cy + envH - 4;
		ey = drawKeyValue(g, "Launcher", launcher, tx, ey, tw, ebottom, theme.muted);
		ey = drawKeyValue(g, "Modpack", modpack, tx, ey, tw, ebottom, theme.muted);
		ey = drawKeyValue(g, "Renderer", renderer, tx, ey, tw, ebottom, theme.text);
		ey = drawWrapped(g, graphics, tx, ey, tw, theme.muted, ebottom, 6);
		if (!environmentNotes.isEmpty()) {
			drawWrapped(g, compatNotes, tx, ey, tw, theme.warn, ebottom, 6);
		}
		cy += envH + 8;

		String componentsNote = "Integrations are guarded and never required. Modpack components are shown separately; Control does not guess modpack identity.";
		int compH = 24 + environmentComponents.size() * 11 + 2 + wrappedHeight(componentsNote, tw) + 5;
		UiDraw.card(g, x, cy, w, compH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Optional components", tx, cy + 9, theme.accent);
		int py = cy + 24;
		for (EnvironmentInfo.ComponentInfo component : environmentComponents) {
			boolean detected = component.detected();
			String line = component.name() + ": " + (detected ? "detected " + component.version() : "not detected (optional)");
			g.drawString(this.font, UiDraw.ellipsize(this.font, line, tw), tx, py, detected ? theme.success : theme.muted, false);
			py += 11;
		}
		drawWrapped(g, componentsNote, tx, py + 2, tw, theme.muted, cy + compH - 4, 6);
		cy += compH + 8;

		String versions = "Minecraft " + control.minecraftVersion() + " - Fabric Loader " + control.loaderVersion();
		String deps = "Fabric API " + EnvironmentInfo.fabricApiVersion() + " (required) - Java 21 - MIT License - client-side only";
		int techH = 24 + keyValueHeight("Versions", versions, tw) + keyValueHeight("Dependencies", deps, tw) + 7;
		UiDraw.card(g, x, cy, w, techH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Technical", tx, cy + 9, theme.accent);
		int ky = cy + 24;
		int kbottom = cy + techH - 4;
		ky = drawKeyValue(g, "Versions", versions, tx, ky, tw, kbottom, theme.text);
		drawKeyValue(g, "Dependencies", deps, tx, ky, tw, kbottom, theme.muted);
		cy += techH;
		if (control.configNotice() != null) {
			cy += 6;
			cy = drawWrapped(g, "Config: " + control.configNotice(), tx, cy, tw, theme.warn, cy + 30, 2);
		}
		endScroll(g, x, y, w, h, cy - y0);
	}

	// PAGE_OVERVIEW
	private void drawOverviewPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		updatePerfSnapshot(false);
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 12;
		int tw = w - 24;
		int heroH = 50;
		UiDraw.card(g, x, cy, w, heroH, theme.panel, theme.border);
		g.fill(x + 1, cy + 12, x + 3, cy + heroH - 12, theme.accent);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Control at a glance", tw - 56), tx, cy + 11, theme.text, true);
		g.drawString(this.font, UiDraw.ellipsize(this.font, "Local overview. No telemetry.", tw - 56), tx, cy + 26, theme.muted, false);
		String version = "v" + control.modVersion();
		int versionW = this.font.width(version);
		if (w >= 190) {
			UiDraw.badge(g, this.font, version, x + w - versionW - 16, cy + 11, theme.accentText, theme.accentDim);
		}
		cy += heroH + 8;

		if (!query(ControlPage.OVERVIEW).isBlank()) {
			int count = overviewResults.size();
			int rows = Math.max(1, count);
			int cardH = 30 + rows * 26 + (count == 0 ? 4 : 6);
			UiDraw.card(g, x, cy, w, cardH, theme.panel, theme.border);
			String header = count == 0 ? "No results" : "Search results (" + count + ")";
			UiDraw.cardTitle(g, this.font, UiDraw.ellipsize(this.font, header, tw), tx, cy + 9, theme.accent);
			if (count == 0) {
				drawWrapped(g, "Try a module, action, mod or keybind name.", tx, cy + 24, tw, theme.muted, cy + cardH - 4, 2);
			} else {
				int listTop = cy + 24;
				for (int i = 0; i < count; i++) {
					PaletteResult result = overviewResults.get(i);
					int rowY = listTop + i * 26;
					boolean selected = i == selectedIndex;
					boolean hover = inside(mouseX, mouseY, tx, rowY, tw, 24);
					if (selected) {
						UiDraw.rounded(g, tx, rowY, tw, 24, theme.accentDim);
						g.fill(tx + 4, rowY + 4, tx + 6, rowY + 20, theme.accent);
					} else if (hover) {
						UiDraw.rounded(g, tx, rowY, tw, 24, theme.panelAlt);
					}
					String category = result.category();
					int catW = this.font.width(category);
					g.drawString(this.font, UiDraw.ellipsize(this.font, result.title(), Math.max(20, tw - catW - 18)),
							tx + 11, rowY + 3, selected ? theme.accentText : theme.text, false);
					g.drawString(this.font, category, tx + tw - catW - 7, rowY + 3, theme.accentText, false);
					g.drawString(this.font, UiDraw.ellipsize(this.font, result.description(), tw - 20), tx + 11, rowY + 13, theme.muted, false);
					final int index = i;
					final PaletteResult captured = result;
					hit(tx, rowY, tw, 24, () -> {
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
		int gap = 8;
		int cardW = Math.max(40, (w - gap * (cols - 1)) / cols);
		int cardH = 52;
		for (int i = 0; i < 4; i++) {
			int row = i / cols;
			int col = i % cols;
			int cx = x + col * (cardW + gap);
			int cyCard = cy + row * (cardH + gap);
			String value = switch (i) {
				case 0 -> ovModules;
				case 1 -> ovKeys;
				case 2 -> ovStatus;
				default -> ovPerf;
			};
			String sub = switch (i) {
				case 0 -> ovModulesSub;
				case 1 -> ovKeysSub;
				case 2 -> ovStatusSub;
				default -> ovPerfSub;
			};
			UiDraw.card(g, cx, cyCard, cardW, cardH, theme.panel, theme.border);
			g.fill(cx + 10, cyCard + 9, cx + 15, cyCard + 10, theme.accent);
			g.drawString(this.font, UiDraw.ellipsize(this.font, OVERVIEW_CARD_LABELS[i], cardW - 20), cx + 10, cyCard + 9, theme.faint, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, value, cardW - 20), cx + 10, cyCard + 21, theme.text, true);
			g.drawString(this.font, UiDraw.ellipsize(this.font, sub, cardW - 20), cx + 10, cyCard + 37, theme.muted, false);
		}
		int rows = (4 + cols - 1) / cols;
		cy += rows * (cardH + gap) + 1;

		int navCols = w >= 300 ? 4 : 2;
		int navRows = (OVERVIEW_NAV_LABELS.length + navCols - 1) / navCols;
		int navH = navRows * 26 + 12;
		UiDraw.card(g, x, cy, w, navH, theme.panel, theme.border);
		int navW = Math.max(36, (tw - gap * (navCols - 1)) / navCols);
		for (int i = 0; i < OVERVIEW_NAV_LABELS.length; i++) {
			int row = i / navCols;
			int col = i % navCols;
			int bx = tx + col * (navW + gap);
			int by = cy + 8 + row * 26;
			drawButton(g, OVERVIEW_NAV_LABELS[i], bx, by, navW, 20, mouseX, mouseY, false);
			final ControlPage target = OVERVIEW_NAV_TARGETS[i];
			hit(bx, by, navW, 20, () -> switchPage(target));
		}
		cy += navH + 8;

		boolean twoCol = w >= 280;
		int panelW = twoCol ? (w - 8) / 2 : w;
		int modulesH = 28 + allModules.size() * 12 + 2;
		int envH = 84;
		int rowH = Math.max(modulesH, envH);
		UiDraw.card(g, x, cy, panelW, rowH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Modules", tx, cy + 9, theme.accent);
		int my = cy + 25;
		for (ControlModule module : allModules) {
			if (my + 9 > cy + rowH - 4) {
				break;
			}
			g.fill(tx, my + 2, tx + 3, my + 5, module.isEnabled() ? theme.success : theme.faint);
			int nameMax = panelW - 56;
			String moduleName = module.name();
			if (this.font.width(moduleName) > nameMax) {
				moduleName = switch (module.id()) {
					case "performance_lab" -> "Performance";
					case "quick_actions" -> "Actions";
					case "change_receipt" -> "Receipt";
					default -> moduleName;
				};
			}
			g.drawString(this.font, UiDraw.ellipsize(this.font, moduleName, nameMax), tx + 8, my, theme.text, false);
			String state = module.isEnabled() ? "ON" : "OFF";
			int stateW = this.font.width(state);
			g.drawString(this.font, state, x + panelW - stateW - 10, my, module.isEnabled() ? theme.success : theme.faint, false);
			my += 12;
		}
		int envX = twoCol ? x + panelW + 8 : x;
		int envY = twoCol ? cy : cy + rowH + 8;
		UiDraw.card(g, envX, envY, panelW, envH, theme.panel, theme.border);
		int ex = envX + 12;
		int ew = panelW - 24;
		UiDraw.cardTitle(g, this.font, "Environment", ex, envY + 9, theme.accent);
		int ey = envY + 25;
		ey = drawKeyValue(g, "Hotkey", control.controlKeyMapping().getTranslatedKeyMessage().getString(), ex, ey, ew, envY + envH - 4, theme.accentText);
		ey = drawKeyValue(g, "Renderer", rendererInfo.backend(), ex, ey, ew, envY + envH - 4, theme.text);
		ey = drawKeyValue(g, "Launcher", "Unknown", ex, ey, ew, envY + envH - 4, theme.muted);
		drawKeyValue(g, "Modpack", "Unknown", ex, ey, ew, envY + envH - 4, theme.muted);
		cy += rowH + (twoCol ? 0 : envH + 8);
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
			ovPerfSub = control.performanceLab().isRecordingSession() ? "recording avg" : "avg, " + perfCurrentSub;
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
			int disabledBottom = drawDisabledPage(g, x, cy, w, h, control.packXrayModule(),
					"Inspect blockstate, model and texture files from your resource packs for the block under your crosshair. Reads resource-pack files only and never reveals hidden world data.",
					UiDraw.Icon.CUBE, mouseX, mouseY);
			endScroll(g, x, y, w, h, disabledBottom - y0);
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
		int tx = x + 12;
		int tw = w - 24;
		int toolbarH = 48;
		UiDraw.card(g, x, cy, w, toolbarH, theme.panel, theme.border);
		int btnW = Math.min(98, Math.max(66, tw / 3));
		int btnX = x + w - 12 - btnW;
		int btnY = cy + 9;
		String targetText = xrayTarget == null ? "No block targeted" : xrayTarget.toString();
		g.drawString(this.font, "TARGETED BLOCK", tx, cy + 8, theme.faint, false);
		g.drawString(this.font, UiDraw.ellipsize(this.font, targetText, Math.max(20, btnX - tx - 8)),
				tx, cy + 19, xrayTarget == null ? theme.muted : theme.accentText, true);
		drawButton(g, "Inspect target", btnX, btnY, btnW, 20, mouseX, mouseY, true);
		hit(btnX, btnY, btnW, 20, () -> {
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
		g.drawString(this.font, UiDraw.ellipsize(this.font, summary, tw), tx, cy + 34,
				xrayReport != null && xrayReport.supported() ? theme.success : theme.muted, false);
		cy += toolbarH + 8;

		if (xrayReport == null) {
			String msg = reloaded ? "Resource packs changed. The cached report was cleared; click Inspect target to read the new winning pack."
					: "Pack X-Ray reads blockstate, model and texture files from your selected resource packs for the block under your crosshair. Point at a block in the world, then open this page or click Inspect target. Missing, multipart and complex models are labeled honestly.";
			int infoLines = Math.max(1, cachedWrap(msg, tw).size());
			int infoH = 23 + infoLines * 10 + 6;
			UiDraw.card(g, x, cy, w, infoH, theme.panel, theme.border);
			UiDraw.cardTitle(g, this.font, "How it reads packs", tx, cy + 9, theme.accent);
			drawWrapped(g, msg, tx, cy + 23, tw, theme.muted, cy + infoH - 5, infoLines);
			cy += infoH;
			endScroll(g, x, y, w, h, cy - y0);
			return;
		}
		ensureXrayDerivedLines(tw);
		if (!xrayNoteLines.isEmpty()) {
			int shownNoteLines = Math.min(xrayNoteLines.size(), 8);
			int moreNoteLines = xrayNoteLines.size() > shownNoteLines ? 1 : 0;
			int noteH = 22 + shownNoteLines * 10 + moreNoteLines * 10 + 4;
			UiDraw.card(g, x, cy, w, noteH, theme.panel, theme.border);
			UiDraw.cardTitle(g, this.font, "Notes", tx, cy + 9, theme.warn);
			int ny = cy + 22;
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
		int modelH = 23 + blockH + blockstateH + 10 + bsRows * 12 + modelKvH + 10 + modelRows * 12 + 10 + chainLineCount * 10 + 7;
		UiDraw.card(g, x, cy, w, modelH, theme.panel, theme.border);
		int my = cy + 9;
		UiDraw.cardTitle(g, this.font, "Model and packs", tx, my, theme.accent);
		my += 14;
		my = drawKeyValue(g, "Block", xrayReport.blockId() == null ? "Unknown" : xrayReport.blockId().toString(), tx, my, tw, cy + modelH - 5, theme.text);
		my = drawKeyValue(g, "Blockstate", xrayReport.blockstatePath() + " (variant " + variant + ")", tx, my, tw, cy + modelH - 5, theme.muted);
		g.drawString(this.font, "BLOCKSTATE PACKS", tx, my, theme.faint, false);
		my += 10;
		my = drawCandidateRows(g, bsCandidates, tx, my, tw, 6);
		my = drawKeyValue(g, "Model", xrayReport.modelPath().isEmpty() ? "Not resolved" : xrayReport.modelPath(), tx, my, tw, cy + modelH - 5, theme.text);
		g.drawString(this.font, "MODEL PACKS", tx, my, theme.faint, false);
		my += 10;
		my = drawCandidateRows(g, modelCandidates, tx, my, tw, 6);
		g.drawString(this.font, "MODEL CHAIN", tx, my, theme.faint, false);
		my += 10;
		if (xrayChainLines.isEmpty()) {
			g.drawString(this.font, "Not resolved", tx + 4, my, theme.muted, false);
		} else {
			for (String line : xrayChainLines) {
				if (my + 9 > cy + modelH - 5) {
					break;
				}
				g.drawString(this.font, line, tx + 4, my, theme.muted, false);
				my += 10;
			}
		}
		cy += modelH + 8;

		if (xrayReport.textureCandidates().isEmpty()) {
			String emptyMsg = "No texture resources were resolved for this model. Missing or complex models are reported above.";
			int emptyLines = Math.max(1, cachedWrap(emptyMsg, tw).size());
			int emptyH = 23 + emptyLines * 10 + 5;
			UiDraw.card(g, x, cy, w, emptyH, theme.panel, theme.border);
			UiDraw.cardTitle(g, this.font, "Textures and preview", tx, cy + 9, theme.accent);
			drawWrapped(g, emptyMsg, tx, cy + 23, tw, theme.muted, cy + emptyH - 5, emptyLines);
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
				cy += 12;
				break;
			}
			String badge = candidate.winning() ? "WIN" : "OVERRIDDEN";
			int badgeW = this.font.width(badge);
			String pack = candidate.packName() == null || candidate.packName().isBlank() ? candidate.packId() : candidate.packName();
			g.drawString(this.font, UiDraw.ellipsize(this.font, pack, Math.max(20, w - badgeW - 12)), x + 4, cy + 1,
					candidate.winning() ? theme.text : theme.muted, false);
			g.drawString(this.font, badge, x + w - badgeW - 4, cy + 1,
					candidate.winning() ? theme.success : theme.faint, false);
			cy += 12;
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
		int previewSize = Math.min(76, Math.max(46, w / 3));
		int candRows = candidates.isEmpty() ? 1 : Math.min(candidates.size(), 6) + (candidates.size() > 6 ? 1 : 0);
		int cardH = 42 + previewSize + 12 + candRows * 15 + 8;
		UiDraw.card(g, x, y, w, cardH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Textures and preview", tx, y + 9, theme.accent);
		int tabY = y + 20;
		int tabH = 16;
		int tabGap = 4;
		int tabCount = textures.size();
		int tabW = Math.min(70, Math.max(28, (tw - tabGap * (tabCount - 1)) / Math.max(1, tabCount)));
		int tabX = tx;
		for (Map.Entry<String, List<PackXrayService.ResourceCandidate>> entry : textures.entrySet()) {
			if (tabX + tabW > tx + tw + 1) {
				break;
			}
			String resource = entry.getKey();
			String role = xrayReport.textureRoles().getOrDefault(resource, pathOf(resource));
			boolean selected = resource.equals(xraySelectedTexture);
			boolean hover = inside(mouseX, mouseY, tabX, tabY, tabW, tabH);
			UiDraw.card(g, tabX, tabY, tabW, tabH, selected ? theme.accentDim : (hover ? theme.panelAlt : theme.button),
					selected ? theme.accent : theme.border);
			g.drawString(this.font, UiDraw.ellipsize(this.font, role, tabW - 8), tabX + 4, tabY + 4,
					selected ? theme.accentText : theme.muted, false);
			final String chosenResource = resource;
			hit(tabX, tabY, tabW, tabH, () -> {
				xraySelectedTexture = chosenResource;
				selectDefaultXrayTexture();
			});
			tabX += tabW + tabGap;
		}
		int sectionY = y + 42;
		int boxX = tx;
		int boxY = sectionY;
		UiDraw.card(g, boxX, boxY, previewSize, previewSize, theme.panelAlt, theme.border);
		xrayPreviewBoxX = boxX + 1;
		xrayPreviewBoxY = boxY + 1;
		xrayPreviewBoxW = previewSize - 2;
		xrayPreviewBoxH = previewSize - 2;
		if (xrayPreview != null && xrayPreview.ok()) {
			UiDraw.preview(g, xrayPreview.textureId(), xrayPreviewBoxX, xrayPreviewBoxY, xrayPreviewBoxW, xrayPreviewBoxH);
		} else {
			String none = "No preview";
			g.drawString(this.font, UiDraw.ellipsize(this.font, none, previewSize - 8), boxX + 4, boxY + previewSize / 2 - 4, theme.faint, false);
		}
		int infoX = boxX + previewSize + 10;
		int infoW = Math.max(20, tx + tw - infoX);
		int infoY = sectionY + 1;
		g.drawString(this.font, "TEXTURE", infoX, infoY, theme.faint, false);
		infoY += 10;
		String selectedPath = xraySelectedTexture == null ? "None" : xraySelectedTexture;
		g.drawString(this.font, UiDraw.ellipsize(this.font, selectedPath, infoW), infoX, infoY, theme.text, true);
		infoY += 12;
		String packLine = xraySelectedCandidate == null ? "No candidate"
				: (xraySelectedCandidate.winning() ? "Winning: " : "Overridden: ")
				+ (xraySelectedCandidate.packName() == null ? xraySelectedCandidate.packId() : xraySelectedCandidate.packName());
		g.drawString(this.font, UiDraw.ellipsize(this.font, packLine, infoW), infoX, infoY,
				xraySelectedCandidate != null && xraySelectedCandidate.winning() ? theme.success : theme.accentText, false);
		infoY += 11;
		if (xrayPreview != null && xrayPreview.ok()) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "PNG " + xrayPreview.width() + "x" + xrayPreview.height(), infoW),
					infoX, infoY, theme.muted, false);
		} else {
			String err = xrayPreview == null ? "Select a candidate to preview." : xrayPreview.error();
			drawWrapped(g, err, infoX, infoY, infoW, theme.warn, sectionY + previewSize, 2);
		}
		int cy = sectionY + previewSize + 7;
		g.fill(tx, cy, tx + tw, cy + 1, theme.border);
		cy += 5;
		if (candidates.isEmpty()) {
			g.drawString(this.font, "No pack candidate for this texture.", tx + 4, cy + 1, theme.muted, false);
			cy += 15;
		} else {
			int shown = 0;
			for (PackXrayService.ResourceCandidate candidate : candidates) {
				if (shown++ >= 6) {
					g.drawString(this.font, "... " + (candidates.size() - 6) + " more candidates", tx + 4, cy + 2, theme.faint, false);
					cy += 15;
					break;
				}
				boolean selected = candidate.equals(xraySelectedCandidate);
				boolean hover = inside(mouseX, mouseY, tx, cy, tw, 14);
				if (selected) {
					UiDraw.rounded(g, tx, cy, tw, 14, theme.accentDim);
					g.fill(tx + 3, cy + 4, tx + 5, cy + 10, theme.accent);
				} else if (hover) {
					UiDraw.rounded(g, tx, cy, tw, 14, theme.panelAlt);
				}
				String badge = candidate.winning() ? "WIN" : "OVERRIDDEN";
				int badgeW = this.font.width(badge);
				String pack = candidate.packName() == null || candidate.packName().isBlank() ? candidate.packId() : candidate.packName();
				g.drawString(this.font, UiDraw.ellipsize(this.font, pack, Math.max(20, tw - badgeW - 18)), tx + 9, cy + 3,
						selected ? theme.accentText : theme.text, false);
				g.drawString(this.font, badge, tx + tw - badgeW - 5, cy + 3,
						candidate.winning() ? theme.success : theme.faint, false);
				final PackXrayService.ResourceCandidate chosen = candidate;
				hit(tx, cy, tw, 14, () -> updateXrayPreview(chosen));
				cy += 15;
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

	// PAGE_SOUND
	private void drawSoundPage(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
		ControlClient control = ControlClient.get();
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		if (!control.soundInspectorModule().isEnabled()) {
			int disabledBottom = drawDisabledPage(g, x, cy, w, h, control.soundInspectorModule(),
					"Inspect sound event definitions, sound files and pack layers, preview events and adjust vanilla channel volumes. Reads local resource-pack files only.",
					UiDraw.Icon.SOUND, mouseX, mouseY);
			endScroll(g, x, y, w, h, disabledBottom - y0);
			return;
		}
		int generation = SoundInspectorService.cacheGeneration();
		if (soundGeneration != generation) {
			soundGeneration = generation;
			soundSelectedEvent = null;
			soundReport = null;
			soundDetailLinesReport = null;
			soundPreviewStatus = "";
			soundEvents = List.of();
			selectedIndex = 0;
			scrollOffset = 0;
			refreshSoundData();
			refreshMixerRows();
		}
		if (soundMixerRows.isEmpty()) {
			refreshMixerRows();
		}
		int tx = x + 12;
		int tw = w - 24;

		// Mixer card: vanilla channel volumes with effective-level bars.
		soundMixerTop = cy;
		boolean twoCols = tw >= 250;
		int colCount = twoCols ? 2 : 1;
		int rowCount = (soundMixerRows.size() + colCount - 1) / colCount;
		int rowH = 19;
		int noteLines = Math.max(1, cachedWrap(SOUND_MIXER_NOTE, tw).size());
		int mixerH = 27 + rowCount * rowH + noteLines * 10 + 5;
		UiDraw.card(g, x, cy, w, mixerH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Mixer", tx, cy + 9, theme.accent);
		String settingsLabel = "Sound settings";
		int settingsW = Math.min(Math.max(64, this.font.width(settingsLabel) + 14), Math.max(50, tw / 2));
		int settingsX = x + w - 12 - settingsW;
		int settingsY = cy + 5;
		drawButton(g, settingsLabel, settingsX, settingsY, settingsW, 16, mouseX, mouseY, false);
		hit(settingsX, settingsY, settingsW, 16, () -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(new SoundOptionsScreen(this, this.minecraft.options));
			}
		});
		int gridTop = cy + 26;
		int gap = 8;
		int cellW = Math.max(60, (tw - (colCount - 1) * gap) / colCount);
		for (int i = 0; i < soundMixerRows.size(); i++) {
			SoundMixerRow row = soundMixerRows.get(i);
			int col = i / Math.max(1, rowCount);
			int r = i % Math.max(1, rowCount);
			int cx = tx + col * (cellW + gap);
			int ry = gridTop + r * rowH;
			int minusX = cx + cellW - 70;
			int plusX = cx + cellW - 17;
			int valueX = minusX + 21;
			int labelW = Math.max(10, minusX - cx - 4);
			String shownLabel = this.font.width(row.label()) <= labelW ? row.label() : row.shortLabel();
			g.drawString(this.font, UiDraw.ellipsize(this.font, shownLabel, labelW), cx, ry + 4, theme.text, false);
			drawButton(g, "-", minusX, ry + 1, 17, 13, mouseX, mouseY, false);
			g.drawString(this.font, row.valueText(), valueX, ry + 4, theme.accentText, false);
			drawButton(g, "+", plusX, ry + 1, 17, 13, mouseX, mouseY, false);
			UiDraw.bar(g, cx, ry + 15, cellW, 2, row.effectivePercent() / 100.0, theme.panelAlt, theme.accent);
			if (i == 0) {
				soundMixerRow0MinusX = minusX;
				soundMixerRow0MinusY = ry + 1;
				soundMixerRow0PlusX = plusX;
				soundMixerRow0PlusY = ry + 1;
			}
			SoundSource source = SoundSource.values()[i];
			hit(minusX, ry + 1, 17, 13, () -> changeMixerVolume(source, -1));
			hit(plusX, ry + 1, 17, 13, () -> changeMixerVolume(source, 1));
		}
		int noteY = gridTop + rowCount * rowH + 2;
		drawWrapped(g, SOUND_MIXER_NOTE, tx, noteY, tw, theme.muted, cy + mixerH - 4, noteLines);
		cy += mixerH + 8;

		// Searchable sound event list.
		int visibleRows = SOUND_LIST_ROWS;
		visibleListRows = visibleRows;
		int listH = 24 + visibleRows * 14 + 6;
		soundListX = x;
		soundListY = cy;
		soundListW = w;
		soundListH = listH;
		UiDraw.card(g, x, cy, w, listH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Sound events", tx, cy + 9, theme.accent);
		String countText = soundEvents.size() + (soundEvents.size() == 1 ? " event" : " events");
		String shownCount = UiDraw.ellipsize(this.font, countText, Math.max(20, tw - 90));
		g.drawString(this.font, shownCount, x + w - 12 - this.font.width(shownCount), cy + 9, theme.faint, false);
		int listTop = cy + 23;
		int maxListScroll = Math.max(0, soundEvents.size() - visibleRows);
		if (scrollOffset > maxListScroll) {
			scrollOffset = maxListScroll;
		}
		if (scrollOffset < 0) {
			scrollOffset = 0;
		}
		if (soundEvents.isEmpty()) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, "No sound events match this search.", tw), tx, listTop + 4, theme.muted, false);
		} else {
			int end = Math.min(soundEvents.size(), scrollOffset + visibleRows);
			for (int i = scrollOffset; i < end; i++) {
				int rowY = listTop + (i - scrollOffset) * 14;
				boolean selected = i == selectedIndex;
				boolean hover = inside(mouseX, mouseY, tx - 4, rowY, tw + 8, 13);
				if (selected) {
					UiDraw.rounded(g, tx - 4, rowY, tw + 8, 13, theme.accentDim);
					g.fill(tx - 4, rowY + 3, tx - 2, rowY + 10, theme.accent);
				} else if (hover) {
					UiDraw.rounded(g, tx - 4, rowY, tw + 8, 13, theme.panelAlt);
				}
				String id = soundEvents.get(i);
				g.drawString(this.font, UiDraw.ellipsize(this.font, id, tw - 8), tx + 2, rowY + 3,
						selected ? theme.text : theme.muted, false);
				final int index = i;
				hit(tx - 4, rowY, tw + 8, 13, () -> {
					selectedIndex = index;
					ensureSelectedVisible(visibleRows);
					refreshSoundSelection();
				});
			}
			drawListScrollbar(g, x + w - 5, listTop, visibleRows * 14, scrollOffset, visibleRows, soundEvents.size());
		}
		cy += listH + 8;

		// Selected event detail card.
		soundDetailTop = cy;
		if (soundReport == null) {
			String msg = "Select a sound event to inspect its sounds.json layers, variants and sound files.";
			int infoH = 23 + wrappedHeight(msg, tw) + 6;
			UiDraw.card(g, x, cy, w, infoH, theme.panel, theme.border);
			UiDraw.cardTitle(g, this.font, "Selected event", tx, cy + 9, theme.accent);
			drawWrapped(g, msg, tx, cy + 23, tw, theme.muted, cy + infoH - 5, 4);
			cy += infoH;
			endScroll(g, x, y, w, h, cy - y0);
			return;
		}
		ensureSoundDetailLines(tw);
		int detailH = 27 + soundDetailLines.size() * 10 + 5;
		UiDraw.card(g, x, cy, w, detailH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Selected event", tx, cy + 9, theme.accent);
		String previewLabel = "Preview";
		int previewW = Math.min(64, Math.max(46, this.font.width(previewLabel) + 14));
		soundPreviewButtonW = previewW;
		soundPreviewButtonH = 16;
		soundPreviewButtonX = x + w - 12 - previewW;
		soundPreviewButtonY = cy + 5;
		drawButton(g, previewLabel, soundPreviewButtonX, soundPreviewButtonY, previewW, 16, mouseX, mouseY, false);
		hit(soundPreviewButtonX, soundPreviewButtonY, previewW, 16, this::previewSelectedSound);
		int dy = cy + 27;
		for (SoundDetailLine line : soundDetailLines) {
			g.drawString(this.font, line.text(), tx, dy, soundDetailColor(line.style()), false);
			dy += 10;
		}
		cy += detailH;
		endScroll(g, x, y, w, h, cy - y0);
	}

	private int soundDetailColor(SoundDetailStyle style) {
		return switch (style) {
			case TEXT -> theme.text;
			case MUTED -> theme.muted;
			case ACCENT -> theme.accentText;
			case SUCCESS -> theme.success;
			case WARN -> theme.warn;
		};
	}

	private void refreshMixerRows() {
		if (this.minecraft == null || this.minecraft.options == null) {
			soundMixerRows = List.of();
			return;
		}
		double master = SoundInspectorService.sourceVolume(this.minecraft, SoundSource.MASTER);
		List<SoundMixerRow> rows = new ArrayList<>();
		for (SoundSource source : SoundSource.values()) {
			double value = SoundInspectorService.sourceVolume(this.minecraft, source);
			double effective = SoundMixer.effective(value, master, source == SoundSource.MASTER);
			rows.add(new SoundMixerRow(source.getName(), SoundInspectorService.categoryLabel(source),
					SoundInspectorService.shortCategoryLabel(source), SoundMixer.percent(value),
					SoundMixer.percent(effective), SoundMixer.percentText(value)));
		}
		soundMixerRows = List.copyOf(rows);
	}

	private void changeMixerVolume(SoundSource source, int direction) {
		if (this.minecraft == null || source == null) {
			return;
		}
		double current = SoundInspectorService.sourceVolume(this.minecraft, source);
		double next = SoundMixer.step(current, direction);
		ControlClient control = ControlClient.getOrNull();
		if (Math.abs(next - current) < 1e-9) {
			if (control != null) {
				control.setFeedback(SoundInspectorService.categoryLabel(source) + " is at " + SoundMixer.percentText(next) + ".");
			}
			return;
		}
		if (SoundInspectorService.setSourceVolume(this.minecraft, source, next)) {
			refreshMixerRows();
			if (control != null) {
				control.setFeedback(SoundInspectorService.categoryLabel(source) + ": " + SoundMixer.percentText(next));
			}
		}
	}

	private void refreshSoundData() {
		ControlClient control = ControlClient.getOrNull();
		if (control == null || this.minecraft == null) {
			return;
		}
		if (!control.soundInspectorModule().isEnabled()) {
			soundEvents = List.of();
			soundSelectedEvent = null;
			soundReport = null;
			soundDetailLinesReport = null;
			soundPreviewStatus = "";
			return;
		}
		List<String> all = SoundInspectorService.events(this.minecraft);
		soundEvents = SoundResolver.filter(all, query(ControlPage.SOUND));
		if (soundEvents.isEmpty()) {
			selectedIndex = 0;
			scrollOffset = 0;
			soundSelectedEvent = null;
			soundReport = null;
			soundDetailLinesReport = null;
			soundPreviewStatus = "";
			return;
		}
		if (selectedIndex < 0) {
			selectedIndex = 0;
		}
		if (selectedIndex >= soundEvents.size()) {
			selectedIndex = soundEvents.size() - 1;
		}
		if (query(ControlPage.SOUND).isBlank() && soundSelectedEvent == null) {
			int preferred = soundEvents.indexOf("minecraft:ui.button.click");
			if (preferred >= 0) {
				selectedIndex = preferred;
				ensureSelectedVisible(SOUND_LIST_ROWS);
			}
		}
		refreshSoundSelection();
	}

	private void refreshSoundSelection() {
		if (this.minecraft == null || soundEvents.isEmpty()) {
			soundSelectedEvent = null;
			soundReport = null;
			soundDetailLinesReport = null;
			return;
		}
		if (selectedIndex < 0) {
			selectedIndex = 0;
		}
		if (selectedIndex >= soundEvents.size()) {
			selectedIndex = soundEvents.size() - 1;
		}
		String id = soundEvents.get(selectedIndex);
		if (id.equals(soundSelectedEvent) && soundReport != null) {
			return;
		}
		soundSelectedEvent = id;
		soundPreviewStatus = "";
		soundDetailLinesReport = null;
		try {
			soundReport = SoundInspectorService.inspect(this.minecraft, Identifier.parse(id));
		} catch (RuntimeException e) {
			soundReport = null;
		}
	}

	private void previewSelectedSound() {
		if (this.minecraft == null || soundSelectedEvent == null) {
			return;
		}
		SoundInspectorService.PreviewResult result;
		try {
			result = SoundInspectorService.preview(this.minecraft, Identifier.parse(soundSelectedEvent));
		} catch (RuntimeException e) {
			result = new SoundInspectorService.PreviewResult(false, "Preview unavailable: invalid event id.");
		}
		soundPreviewStatus = result.message();
		soundDetailLinesReport = null;
		ControlClient control = ControlClient.getOrNull();
		if (control != null) {
			control.setFeedback(result.message());
		}
	}

	private void ensureSoundDetailLines(int width) {
		if (soundReport == null) {
			soundDetailLines = List.of();
			soundDetailLinesReport = null;
			return;
		}
		if (soundDetailLinesReport == soundReport && soundDetailLinesWidth == width
				&& soundPreviewStatus.equals(soundDetailLinesStatus)) {
			return;
		}
		List<SoundDetailLine> lines = new ArrayList<>();
		SoundResolver.Report report = soundReport.report();
		addDetailKeyValue(lines, "Event", report.eventId(), width, SoundDetailStyle.TEXT);
		addDetailKeyValue(lines, "Registry", report.registered() ? "Registered sound event" : "Not in built-in sound-event registry",
				width, report.registered() ? SoundDetailStyle.TEXT : SoundDetailStyle.WARN);
		String subtitle = report.subtitleKey();
		if (subtitle == null || subtitle.isBlank()) {
			addDetailKeyValue(lines, "Subtitle", "none in sounds.json", width, SoundDetailStyle.MUTED);
		} else {
			String translated = SoundInspectorService.subtitleText(subtitle);
			String subtitleValue = translated.isEmpty() ? subtitle : translated + " (" + subtitle + ")";
			addDetailKeyValue(lines, "Subtitle", subtitleValue, width, SoundDetailStyle.TEXT);
		}
		PackXrayService.ResourceCandidate winningJson = soundReport.winningSoundsJsonCandidate();
		if (winningJson == null) {
			addDetailKeyValue(lines, "sounds.json", "no resource found", width, SoundDetailStyle.WARN);
		} else {
			int layerCount = soundReport.soundsJsonCandidates().size();
			String jsonValue = winningJson.packName() + " (" + layerCount + (layerCount == 1 ? " layer)" : " layers)");
			addDetailKeyValue(lines, "sounds.json", jsonValue, width, SoundDetailStyle.TEXT);
			if (layerCount > 1) {
				List<String> shadowed = new ArrayList<>();
				for (PackXrayService.ResourceCandidate candidate : soundReport.soundsJsonCandidates()) {
					if (!candidate.winning()) {
						shadowed.add(candidate.packName());
					}
				}
				if (!shadowed.isEmpty()) {
					addDetailKeyValue(lines, "Shadowed", String.join(", ", shadowed), width, SoundDetailStyle.MUTED);
				}
			}
		}
		if (!soundPreviewStatus.isEmpty()) {
			addWrappedDetail(lines, "Preview", soundPreviewStatus, width,
					soundPreviewStatus.startsWith("Preview requested") ? SoundDetailStyle.SUCCESS : SoundDetailStyle.WARN);
		}
		for (String note : soundReport.allNotes()) {
			addWrappedDetail(lines, "Note", note, width, SoundDetailStyle.WARN);
		}
		int variants = report.variants().size();
		addDetailHeader(lines, "Variants (" + variants + ")", width);
		if (variants == 0) {
			addWrappedDetail(lines, "", "No active variants.", width, SoundDetailStyle.MUTED);
		}
		int shown = 0;
		for (int i = 0; i < soundReport.variantResources().size() && shown < SOUND_DETAIL_VARIANT_LIMIT; i++) {
			SoundInspectorService.VariantResources entry = soundReport.variantResources().get(i);
			SoundResolver.Variant variant = entry.variant();
			String target = variant.file() ? variant.resourcePath() : "event -> " + variant.name();
			addWrappedDetail(lines, "#" + (i + 1), target, width, variant.file() ? SoundDetailStyle.TEXT : SoundDetailStyle.ACCENT);
			String params = "pack " + variant.packName() + " | vol " + formatSoundNumber(variant.volume())
					+ " pitch " + formatSoundNumber(variant.pitch()) + " weight " + variant.weight()
					+ " attenuation " + variant.attenuationDistance()
					+ (variant.stream() ? " | stream" : "") + (variant.preload() ? " | preload" : "");
			addWrappedDetail(lines, "", params, width, SoundDetailStyle.MUTED);
			if (variant.file()) {
				PackXrayService.ResourceCandidate winner = null;
				List<String> others = new ArrayList<>();
				for (PackXrayService.ResourceCandidate candidate : entry.candidates()) {
					if (candidate.winning()) {
						winner = candidate;
					} else {
						others.add(candidate.packName());
					}
				}
				if (winner == null) {
					addWrappedDetail(lines, "", "Missing file in selected packs; Minecraft skips missing files.", width, SoundDetailStyle.WARN);
				} else {
					String winnerText = "Winner: " + winner.packName()
							+ (others.isEmpty() ? "" : " | shadowed: " + String.join(", ", others));
					addWrappedDetail(lines, "", winnerText, width, SoundDetailStyle.SUCCESS);
				}
			}
			shown++;
		}
		if (soundReport.variantResources().size() > shown) {
			addWrappedDetail(lines, "", "... " + (soundReport.variantResources().size() - shown) + " more variants not shown.",
					width, SoundDetailStyle.MUTED);
		}
		addWrappedDetail(lines, "Note", "Playback category is chosen by game code or /playsound, not by sounds.json. Preview uses the UI and Master channels.",
				width, SoundDetailStyle.MUTED);
		soundDetailLines = List.copyOf(lines);
		soundDetailLinesReport = soundReport;
		soundDetailLinesWidth = width;
		soundDetailLinesStatus = soundPreviewStatus;
	}

	private void addDetailKeyValue(List<SoundDetailLine> lines, String key, String value, int width, SoundDetailStyle style) {
		addWrappedDetail(lines, key, value, width, style);
	}

	private void addDetailHeader(List<SoundDetailLine> lines, String text, int width) {
		lines.add(new SoundDetailLine(UiDraw.ellipsize(this.font, text, width), SoundDetailStyle.ACCENT));
	}

	private void addWrappedDetail(List<SoundDetailLine> lines, String key, String value, int width, SoundDetailStyle style) {
		String prefix = key == null || key.isBlank() ? "" : key + ": ";
		int prefixW = prefix.isEmpty() ? 0 : this.font.width(prefix);
		List<String> wrapped = cachedWrap(value == null ? "" : value, Math.max(20, width - prefixW - 8));
		if (wrapped.isEmpty()) {
			if (!prefix.isEmpty()) {
				lines.add(new SoundDetailLine(prefix.trim(), style));
			}
			return;
		}
		lines.add(new SoundDetailLine(prefix + wrapped.get(0), style));
		for (int i = 1; i < wrapped.size(); i++) {
			lines.add(new SoundDetailLine("  " + wrapped.get(i), style));
		}
	}

	private static String formatSoundNumber(float value) {
		if (value == Math.rint(value)) {
			return String.valueOf((int) value);
		}
		String text = String.format(Locale.ROOT, "%.2f", value);
		while (text.endsWith("0")) {
			text = text.substring(0, text.length() - 1);
		}
		if (text.endsWith(".")) {
			text = text.substring(0, text.length() - 1);
		}
		return text;
	}

	// PAGE_PERFORMANCE
	private static String perfWindowLabel(FrameStats stats) {
		if (stats == null || stats.samples() == 0 || stats.windowSeconds() <= 0.0) {
			return "no samples yet";
		}
		double seconds = stats.windowSeconds();
		if (seconds < 0.995) {
			return String.format(Locale.ROOT, "last %.2f s", seconds);
		}
		if (seconds < 9.95) {
			return String.format(Locale.ROOT, "last %.1f s", seconds);
		}
		return "last " + Math.round(seconds) + " s";
	}

	private void updatePerfSnapshot(boolean force) {
		ControlClient control = ControlClient.getOrNull();
		if (control == null) {
			return;
		}
		long now = Util.getMillis();
		PerformanceLabService service = control.performanceLab();
		boolean stateChanged = service.isRecordingSession() != perfRecording || service.isPaused() != perfRecordingPaused;
		if (!force && !stateChanged && now - perfSnapshotAt < 500L) {
			return;
		}
		perfSnapshotAt = now;
		perfCurrentFps = this.minecraft == null ? 0 : this.minecraft.getFps();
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
			System.arraycopy(PERF_CARD_SUBS, 0, perfCardSubs, 0, perfCardSubs.length);
			perfCardSubs[0] = perfCurrentSub;
			perfCurrentFpsText = "--";
			perfTickLine = "Client tick avg -- (p95 0.00 ms)";
			perfCardValues[0] = "--";
			perfCardValues[1] = "--";
			perfCardValues[2] = "--";
			perfCardValues[3] = "--";
			perfCardValues[4] = "--";
			perfRecording = false;
			perfRecordingPaused = false;
			perfRecordingSamples = 0L;
			perfRecordingSeconds = 0.0;
			perfRecordingStatus = "";
			perfRecordingPausedNote = "";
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
			perfTickLine = "Client tick avg " + perfTickText + " (p95 "
					+ String.format(Locale.ROOT, "%.2f", perfTicks.p95Ms()) + " ms)";
			perfCurrentFpsText = perfCurrentFps + " fps";
			perfCardValues[0] = perfAvgText;
			perfCardValues[1] = perfCurrentFpsText;
			perfCardValues[2] = perfLow1Text;
			perfCardValues[3] = perfLow5Text;
			perfCardValues[4] = perfMemoryText;
			perfCurrentSub = perfWindowLabel(perfFrames);
			System.arraycopy(PERF_CARD_SUBS, 0, perfCardSubs, 0, perfCardSubs.length);
			perfCardSubs[0] = perfCurrentSub;
			perfRecording = service.isRecordingSession();
			perfRecordingPaused = service.isPaused();
			if (perfRecording) {
				perfRecordingSamples = service.recordingSampleCount();
				perfRecordingSeconds = service.recordingActiveSeconds();
				perfRecordingStatus = String.format(Locale.ROOT, "%.1f s active / %.1f s elapsed - %d frames",
						perfRecordingSeconds, service.recordingElapsedSeconds(), perfRecordingSamples);
				perfRecordingPausedNote = perfRecordingPaused
						? "Paused: a screen is open or no world is active. Paused time is not recorded."
						: "Sampling every rendered gameplay frame. Close Control to play.";
			} else {
				perfRecordingSamples = 0L;
				perfRecordingSeconds = 0.0;
				perfRecordingStatus = "";
				perfRecordingPausedNote = "";
			}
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
			String metrics = String.format(Locale.ROOT, "%.1f avg / %.1f low1 fps - %.1f s, %d frames",
					session.avgFps, session.low1Fps, session.windowSeconds, session.samples);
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
		int tx = x + 12;
		int tw = w - 24;
		if (!control.performanceLabModule().isEnabled()) {
			int disabledBottom = drawDisabledPage(g, x, cy, w, h, control.performanceLabModule(),
					"Measure local frame times, 1% and 5% lows, client tick timing and JVM memory. Opt-in only; Control never changes graphics settings.",
					UiDraw.Icon.PULSE, mouseX, mouseY);
			endScroll(g, x, y, w, h, disabledBottom - y0);
			return;
		}
		updatePerfSnapshot(false);
		PerformanceLabService service = control.performanceLab();
		perfComparisonTop = -1;
		perfComparisonStacked = false;

		int gap = 8;
		int cardCount = PERF_CARD_LABELS.length;
		int cols = w >= 560 ? cardCount : (w >= 310 ? 3 : 2);
		int cardW = Math.max(40, (w - gap * (cols - 1)) / cols);
		int cardH = 50;
		for (int i = 0; i < cardCount; i++) {
			int row = i / cols;
			int col = i % cols;
			int cx = x + col * (cardW + gap);
			int cyCard = cy + row * (cardH + gap);
			String sub = perfCardSubs[i];
			UiDraw.card(g, cx, cyCard, cardW, cardH, theme.panel, theme.border);
			g.fill(cx + 10, cyCard + 9, cx + 14, cyCard + 10, theme.accent);
			g.drawString(this.font, UiDraw.ellipsize(this.font, PERF_CARD_LABELS[i], cardW - 20), cx + 10, cyCard + 8, theme.faint, false);
			g.drawString(this.font, UiDraw.ellipsize(this.font, perfCardValues[i], cardW - 20), cx + 10, cyCard + 20, theme.text, true);
			g.drawString(this.font, UiDraw.ellipsize(this.font, sub, cardW - 20), cx + 10, cyCard + 36, theme.muted, false);
		}
		int rows = (cardCount + cols - 1) / cols;
		cy += rows * (cardH + gap) + 1;

		int graphNoteLines = Math.max(1, cachedWrap(PERF_GRAPH_NOTE, tw).size());
		int graphH = 24 + 38 + 8 + graphNoteLines * 10 + 4;
		perfGraphTop = cy;
		UiDraw.card(g, x, cy, w, graphH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Frame-time history", tx, cy + 9, theme.accent);
		int rangeW = this.font.width(PERF_GRAPH_RANGE);
		if (rangeW + 80 < tw) {
			g.drawString(this.font, PERF_GRAPH_RANGE, x + w - 12 - rangeW, cy + 9, theme.muted, false);
		}
		int bucketCount = control.performanceLab().copyGraphHistory(graphSamples, graphSamples.length);
		long maxSample = 0L;
		for (int i = 0; i < bucketCount; i++) {
			if (graphSamples[i] > maxSample) {
				maxSample = graphSamples[i];
			}
		}
		long scale = Math.max(maxSample, 33_333_333L);
		String topLabel = graphAxisMs(scale);
		String midLabel = graphAxisMs(scale / 2L);
		String bottomLabel = "0 ms";
		perfGraphTopLabel = topLabel;
		perfGraphMidLabel = midLabel;
		int axisW = Math.max(this.font.width(topLabel), Math.max(this.font.width(midLabel), this.font.width(bottomLabel)));
		int gx = tx + axisW + 6;
		int gy = cy + 24;
		int gw = Math.max(20, tw - axisW - 6);
		int gh = 38;
		UiDraw.rounded(g, gx - 2, gy - 2, gw + 4, gh + 4, theme.panelAlt);
		for (int line = 1; line <= 3; line++) {
			int ly = gy + (gh * line) / 4;
			g.fill(gx, ly, gx + gw, ly + 1, theme.border);
		}
		g.drawString(this.font, topLabel, gx - 5 - this.font.width(topLabel), gy - 4, theme.faint, false);
		g.drawString(this.font, midLabel, gx - 5 - this.font.width(midLabel), gy + gh / 2 - 4, theme.faint, false);
		g.drawString(this.font, bottomLabel, gx - 5 - this.font.width(bottomLabel), gy + gh - 4, theme.faint, false);
		if (bucketCount <= 0 || maxSample <= 0L) {
			String wait = "Collecting frames...";
			g.drawString(this.font, wait, gx + (gw - this.font.width(wait)) / 2, gy + 15, theme.faint, false);
		} else {
			long threshold = Math.max((long) (perfFrames.medianFrameMs() * 2_000_000.0), 33_333_333L);
			for (int i = 0; i < bucketCount; i++) {
				long value = graphSamples[i];
				if (value <= 0L) {
					continue;
				}
				int bx = gx + (i * gw) / bucketCount;
				int bx2 = gx + ((i + 1) * gw) / bucketCount;
				int barH = (int) Math.round((value / (double) scale) * gh);
				barH = Math.max(1, Math.min(gh, barH));
				g.fill(bx, gy + gh - barH, Math.max(bx + 1, bx2 - 1), gy + gh,
						value > threshold ? theme.warn : theme.accent);
			}
		}
		drawWrapped(g, PERF_GRAPH_NOTE, tx, cy + 24 + 38 + 8, tw, theme.faint, cy + graphH - 2, graphNoteLines);
		cy += graphH + 8;

		int tickH = 52;
		UiDraw.card(g, x, cy, w, tickH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Tick and memory", tx, cy + 9, theme.accent);
		g.drawString(this.font, UiDraw.ellipsize(this.font, perfTickLine, tw), tx, cy + 24, theme.text, false);
		double memFraction = perfMaxMb > 0 ? perfUsedMb / (double) perfMaxMb : 0.0;
		int barW = Math.min(tw, 120);
		UiDraw.bar(g, tx, cy + 38, barW, 5, memFraction, theme.panelAlt, theme.accent);
		cy += tickH + 8;

		boolean recording = service.isRecordingSession();
		int status2Offset = recording ? 49 : 38;
		String status2 = recording ? perfRecordingPausedNote : PERF_NON_RECORDING_NOTE;
		int status2Lines = status2 == null || status2.isBlank() ? 0 : cachedWrap(status2, tw).size();
		int controlsH = 24 + status2Offset + status2Lines * 10 + 5;
		UiDraw.card(g, x, cy, w, controlsH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Benchmark session", tx, cy + 9, theme.accent);
		int by = cy + 24;
		int startW = Math.max(this.font.width("Start session"), this.font.width("Stop & save")) + 20;
		int resetW = this.font.width("Reset live") + 14;
		drawButton(g, recording ? "Stop & save" : "Start session", tx, by, startW, 20, mouseX, mouseY, !recording);
		hit(tx, by, startW, 20, () -> {
			ControlClient c = ControlClient.get();
			if (recording) {
				BenchmarkSession saved = c.performanceLab().stopSession();
				if (saved == null) {
					c.setFeedback("Need at least two frames; nothing saved.");
				} else {
					int size = c.performanceLab().sessions().size();
					perfCompareBefore = Math.max(0, size - 2);
					perfCompareAfter = size - 1;
					c.setFeedback("Saved session: " + saved.label + " (" + saved.samples + " frames, "
							+ String.format(Locale.ROOT, "%.1f s", saved.windowSeconds) + ").");
				}
				refreshPerfSessions();
				updatePerfSnapshot(true);
			} else if (c.performanceLab().startSession(null)) {
				c.setFeedback("Recording session " + c.performanceLab().sessionLabel() + ". Play a comparable scene.");
				updatePerfSnapshot(true);
			}
		});
		int resetX = tx + startW + 6;
		if (resetX + resetW <= tx + tw) {
			drawButton(g, "Reset live", resetX, by, resetW, 20, mouseX, mouseY, false, !recording);
			if (!recording) {
				hit(resetX, by, resetW, 20, () -> {
					ControlClient.get().performanceLab().resetWindow();
					perfSnapshotAt = 0L;
					updatePerfSnapshot(true);
					ControlClient.get().setFeedback("Live performance stats reset.");
				});
			}
		}
		int clearX = resetX + resetW + 6;
		int clearW = this.font.width("Clear") + 14;
		if (clearX + clearW <= tx + tw && !perfSessionRows.isEmpty()) {
			drawButton(g, "Clear", clearX, by, clearW, 20, mouseX, mouseY, false, !recording);
			if (!recording) {
				hit(clearX, by, clearW, 20, () -> {
					ControlClient c = ControlClient.get();
					c.performanceLab().clearSessions();
					perfCompareBefore = -1;
					perfCompareAfter = -1;
					refreshPerfSessions();
					c.setFeedback("Saved benchmark sessions cleared.");
				});
			}
		}
		String status = recording
				? "Recording \"" + service.sessionLabel() + "\""
				: "Sessions save to config/control-benchmarks.json.";
		g.drawString(this.font, UiDraw.ellipsize(this.font, status, tw), tx, by + 27,
				recording ? theme.warn : theme.muted, false);
		if (recording) {
			g.drawString(this.font, UiDraw.ellipsize(this.font, perfRecordingStatus, tw), tx, by + 38, theme.text, false);
		}
		if (status2Lines > 0) {
			drawWrapped(g, status2, tx, by + status2Offset, tw, (recording && perfRecordingPaused) ? theme.warn : theme.muted,
					cy + controlsH - 4, status2Lines);
		}
		cy += controlsH + 8;

		int limitsLines = Math.max(1, cachedWrap(PERF_LIMITS, tw).size());
		int limitsH = 23 + limitsLines * 10 + 6;
		UiDraw.card(g, x, cy, w, limitsH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Measurement notes", tx, cy + 9, theme.muted);
		drawWrapped(g, PERF_LIMITS, tx, cy + 23, tw, theme.muted, cy + limitsH - 5, limitsLines);
		cy += limitsH + 8;

		if (perfSessionRows.size() >= 2 && !perfComparison.isEmpty()) {
			int compRows = perfComparison.size();
			String beforeLabel = "";
			String afterLabel = "";
			for (SessionRow sessionRow : perfSessionRows) {
				if (sessionRow.before()) {
					beforeLabel = sessionRow.label();
				}
				if (sessionRow.after()) {
					afterLabel = sessionRow.label();
				}
			}
			String compNote = "Observed differences only, not proof of cause. Compare similar scenes and settings.";
			int compNoteH = wrappedHeight(compNote, tw);
			boolean stacked = tw < 300;
			int compH = stacked ? 41 + compRows * 22 + compNoteH : 51 + compRows * 11 + compNoteH;
			perfComparisonTop = cy;
			perfComparisonH = compH;
			perfComparisonStacked = stacked;
			UiDraw.card(g, x, cy, w, compH, theme.panel, theme.border);
			UiDraw.cardTitle(g, this.font, "Before / after (A to B)", tx, cy + 9, theme.accent);
			g.drawString(this.font, UiDraw.ellipsize(this.font, "A: " + beforeLabel + "   B: " + afterLabel, tw),
					tx, cy + 21, theme.muted, false);
			if (stacked) {
				int rowY = cy + 34;
				for (BenchmarkComparison.Row row : perfComparison) {
					String delta = row.deltaText();
					int deltaColor = !row.changed() ? theme.faint : (row.improved() ? theme.success : theme.warn);
					int deltaW = this.font.width(delta);
					g.drawString(this.font, UiDraw.ellipsize(this.font, row.metric(), Math.max(20, tw - deltaW - 6)),
							tx, rowY, theme.text, false);
					g.drawString(this.font, delta, x + w - 12 - deltaW, rowY, deltaColor, false);
					String ab = "A " + row.beforeText() + "   B " + row.afterText();
					g.drawString(this.font, UiDraw.ellipsize(this.font, ab, tw), tx, rowY + 10, theme.muted, false);
					rowY += 22;
				}
				drawWrapped(g, compNote, tx, rowY + 3, tw, theme.muted, cy + compH - 4, 4);
			} else {
				int maxBefore = this.font.width("A");
				int maxAfter = this.font.width("B");
				int maxDelta = this.font.width("Delta");
				for (BenchmarkComparison.Row row : perfComparison) {
					maxBefore = Math.max(maxBefore, this.font.width(row.beforeText()));
					maxAfter = Math.max(maxAfter, this.font.width(row.afterText()));
					maxDelta = Math.max(maxDelta, this.font.width(row.deltaText()));
				}
				int deltaRight = x + w - 12;
				int afterRight = deltaRight - maxDelta - 8;
				int beforeRight = afterRight - maxAfter - 8;
				int metricWidth = Math.max(20, beforeRight - maxBefore - tx - 6);
				int headerY = cy + 34;
				g.drawString(this.font, "Metric", tx, headerY, theme.faint, false);
				g.drawString(this.font, "A", beforeRight - this.font.width("A"), headerY, theme.faint, false);
				g.drawString(this.font, "B", afterRight - this.font.width("B"), headerY, theme.faint, false);
				g.drawString(this.font, "Delta", deltaRight - this.font.width("Delta"), headerY, theme.faint, false);
				int rowY = cy + 45;
				for (BenchmarkComparison.Row row : perfComparison) {
					g.drawString(this.font, UiDraw.ellipsize(this.font, row.metric(), metricWidth), tx, rowY, theme.text, false);
					String before = row.beforeText();
					String after = row.afterText();
					String delta = row.deltaText();
					g.drawString(this.font, before, beforeRight - this.font.width(before), rowY, theme.muted, false);
					g.drawString(this.font, after, afterRight - this.font.width(after), rowY, theme.text, false);
					int deltaColor = !row.changed() ? theme.faint : (row.improved() ? theme.success : theme.warn);
					g.drawString(this.font, delta, deltaRight - this.font.width(delta), rowY, deltaColor, false);
					rowY += 11;
				}
				drawWrapped(g, compNote, tx, rowY + 3, tw, theme.muted, cy + compH - 4, 4);
			}
			cy += compH + 8;
		}

		int sessionH = perfSessionRows.isEmpty() ? 36 : 24 + perfSessionRows.size() * 34 + 6;
		UiDraw.card(g, x, cy, w, sessionH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Saved sessions" + (perfSessionRows.isEmpty() ? "" : " - " + perfSessionRows.size()), tx, cy + 9, theme.accent);
		if (perfSessionRows.isEmpty()) {
			g.drawString(this.font, "No sessions saved yet. Start a session above.", tx, cy + 22, theme.muted, false);
		} else {
			int sy = cy + 22;
			int sessionCount = perfSessionRows.size();
			int abW = 18;
			int abH = 16;
			int abGap = 6;
			for (int i = 0; i < sessionCount; i++) {
				SessionRow row = perfSessionRows.get(i);
				int bX = x + w - 12 - abW;
				int aX = bX - abGap - abW;
				int abY = sy + 8;
				String metrics = row.metrics();
				int labelMax = Math.max(18, aX - tx - 8);
				g.drawString(this.font, UiDraw.ellipsize(this.font, row.label(), labelMax), tx, sy + 2, theme.text, false);
				g.drawString(this.font, UiDraw.ellipsize(this.font, metrics, labelMax), tx, sy + 12, theme.muted, false);
				g.drawString(this.font, UiDraw.ellipsize(this.font, row.time(), labelMax), tx, sy + 22, theme.faint, false);
				drawButton(g, "A", aX, abY, abW, abH, mouseX, mouseY, row.before());
				drawButton(g, "B", bX, abY, abW, abH, mouseX, mouseY, row.after());
				final int index = i;
				hit(aX, abY, abW, abH, () -> {
					int total = ControlClient.get().performanceLab().sessions().size();
					if (index == perfCompareAfter && total > 1) {
						perfCompareAfter = index == 0 ? 1 : index - 1;
					}
					perfCompareBefore = index;
					refreshPerfSessions();
				});
				hit(bX, abY, abW, abH, () -> {
					int total = ControlClient.get().performanceLab().sessions().size();
					if (index == perfCompareBefore && total > 1) {
						perfCompareBefore = index == 0 ? 1 : index - 1;
					}
					perfCompareAfter = index;
					refreshPerfSessions();
				});
				sy += 34;
			}
		}
		cy += sessionH + 8;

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
		int envH = 23 + envLines.size() * 10 + 6;
		UiDraw.card(g, x, cy, w, envH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Environment and optimization mods", tx, cy + 9, theme.accent);
		int ey = cy + 23;
		for (int i = 0; i < envLines.size(); i++) {
			if (ey + 9 > cy + envH - 4) {
				break;
			}
			g.drawString(this.font, envLines.get(i), tx, ey, i < normalEnvLines ? theme.muted : theme.warn, false);
			ey += 10;
		}
		cy += envH + 8;

		String diagNote = "Local-only, privacy-reviewed: aggregate timing, memory, environment labels, optimization mod names and sessions. No player, server, world, chat, token or path data.";
		int diagLines = Math.max(1, cachedWrap(diagNote, tw).size());
		int diagH = Math.max(52, 29 + diagLines * 10 + 5);
		UiDraw.card(g, x, cy, w, diagH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Local diagnostic export", tx, cy + 9, theme.accent);
		int copyW = Math.min(112, Math.max(78, tw / 2));
		int copyX = x + w - 12 - copyW;
		drawButton(g, "Copy diagnostics", copyX, cy + 7, copyW, 18, mouseX, mouseY, false);
		hit(copyX, cy + 7, copyW, 18, () -> {
			ControlClient c = ControlClient.get();
			if (c != null && c.performanceLab() != null && this.minecraft != null) {
				this.minecraft.keyboardHandler.setClipboard(c.performanceLab().diagnosticsJson());
				c.setFeedback("Copied diagnostics to clipboard.");
			}
		});
		drawWrapped(g, diagNote, tx, cy + 29, tw, theme.muted, cy + diagH - 5, diagLines);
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
		receiptDetailsBottom = 0;
		modHealthCardTop = 0;
		int y0 = beginScroll(g, x, y, w, h);
		int cy = y0;
		int tx = x + 9;
		int tw = w - 18;
		if (!control.changeReceiptModule().isEnabled()) {
			int disabledBottom = drawDisabledPage(g, x, cy, w, h, control.changeReceiptModule(),
					"Save a local baseline, compare mods and supported settings over time, and scan local mod folder metadata read-only. Control never installs, deletes or rolls back mods.",
					UiDraw.Icon.RECEIPT, mouseX, mouseY);
			cy = disabledBottom + 8;
			cy = drawModHealthCard(g, x, cy, w, mouseX, mouseY, tx, tw);
			endScroll(g, x, y, w, h, cy - y0);
			return;
		}
		int headerH = 60;
		UiDraw.card(g, x, cy, w, headerH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Change Receipt", tx, cy + 9, theme.accent);
		String baseState = receiptBaseline == null ? "Not saved" : "Saved " + receiptBaselineTime;
		int baseW = this.font.width(baseState);
		if (baseW + 80 <= tw) {
			g.drawString(this.font, baseState, x + w - 12 - baseW, cy + 9,
					receiptBaseline == null ? theme.muted : theme.success, false);
		}
		g.drawString(this.font, UiDraw.ellipsize(this.font, receiptCurrentVersions, tw), tx, cy + 23, theme.muted, false);
		int saveW = this.font.width("Save baseline") + 18;
		int refreshW = this.font.width("Refresh") + 14;
		int copyW = this.font.width("Copy report") + 18;
		int bx = tx;
		int by = cy + 36;
		drawButton(g, "Save baseline", bx, by, saveW, 18, mouseX, mouseY, receiptBaseline == null);
		hit(bx, by, saveW, 18, () -> {
			ControlClient c = ControlClient.get();
			c.changeReceipt().saveBaseline(this.minecraft);
			c.setFeedback(c.changeReceipt().notice() == null ? "Baseline saved locally." : c.changeReceipt().notice());
			refreshReceipt();
		});
		bx += saveW + 6;
		drawButton(g, "Refresh", bx, by, refreshW, 18, mouseX, mouseY, false);
		hit(bx, by, refreshW, 18, () -> {
			refreshReceipt();
			ControlClient.get().setFeedback("Comparison refreshed from current mods and settings.");
		});
		bx += refreshW + 6;
		if (bx + copyW <= tx + tw) {
			drawButton(g, "Copy report", bx, by, copyW, 18, mouseX, mouseY, false, receiptBaseline != null);
			if (receiptBaseline != null) {
				hit(bx, by, copyW, 18, () -> {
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
			int recoveryLines = Math.max(1, cachedWrap(recovery, tw).size());
			int recoveryH = recoveryLines * 10 + 10;
			UiDraw.card(g, x, cy, w, recoveryH, theme.panel, theme.border);
			drawWrapped(g, recovery, tx, cy + 5, tw, theme.warn, cy + recoveryH - 3, recoveryLines);
			cy += recoveryH + 6;
		}

		if (receiptBaseline == null || receiptDiff == null) {
			String noBaseline = "No baseline saved yet. Save a baseline while your setup works; future comparisons list added, removed and updated mods plus supported Minecraft settings. Control never installs, deletes or rolls back mods.";
			int infoLines = Math.max(1, cachedWrap(noBaseline, tw).size());
			int infoH = 9 + infoLines * 10 + 5;
			UiDraw.card(g, x, cy, w, infoH, theme.panel, theme.border);
			drawWrapped(g, noBaseline, tx, cy + 9, tw, theme.muted, cy + infoH - 4, infoLines);
			cy += infoH + 6;
			receiptDetailsBottom = cy;
			cy = drawModHealthCard(g, x, cy, w, mouseX, mouseY, tx, tw);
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

		String note = "Observed differences only: this receipt does not claim that a particular mod or setting caused a crash. No automatic mod installation, deletion or rollback is performed.";
		int noteLines = Math.max(1, cachedWrap(note, tw).size());
		int noteH = 8 + noteLines * 10 + 6;
		UiDraw.card(g, x, cy, w, noteH, theme.panel, theme.border);
		drawWrapped(g, note, tx, cy + 8, tw, theme.muted, cy + noteH - 4, noteLines);
		cy += noteH + 6;
		receiptDetailsBottom = cy;
		cy = drawModHealthCard(g, x, cy, w, mouseX, mouseY, tx, tw);
		endScroll(g, x, y, w, h, cy - y0);
	}

	private int drawModHealthCard(GuiGraphics g, int x, int cy, int w, int mouseX, int mouseY, int tx, int tw) {
		ControlClient control = ControlClient.get();
		modHealthCardTop = cy;
		ModHealthService healthService = control.modHealth();
		ModHealthService.ReportSnapshot snapshot = healthService.snapshot();
		ModHealthReport latestReport = snapshot.report();
		long latestVersion = snapshot.version();
		if (latestReport != modHealthReport || latestVersion != healthReportVersion) {
			boolean reportArrived = latestReport != null && latestVersion != healthReportVersion;
			modHealthReport = latestReport;
			healthReportVersion = latestVersion;
			healthExpanded = false;
			if (reportArrived) {
				control.setFeedback("Scanned " + latestReport.summary() + ".");
			}
		}
		healthExpandButtonX = 0;
		healthExpandButtonY = 0;
		healthExpandButtonW = 0;
		healthExpandButtonH = 0;
		boolean scanning = healthService.isScanning();
		String description = "Read-only scan using Fabric Loader's resolved mods and local mods/ metadata: missing dependencies, version mismatches, breaks, conflicts, duplicate ids, missing files and resource overlaps. No files are changed.";
		int descH = wrappedHeight(description, tw);
		if (modHealthReport == null) {
			healthNoteLines = List.of();
			healthMoreNotes = false;
			healthNoteReport = null;
			healthNoteWidth = -1;
		} else {
			rebuildHealthNotes(modHealthReport, tw);
		}
		int buttonsY = cy + 23 + descH + 4;
		int scanW = Math.min(140, Math.max(90, Math.max(this.font.width("Scan mods folder"), this.font.width("Scanning...")) + 18));
		int copyW = Math.min(130, Math.max(84, this.font.width("Copy health report") + 18));
		int totalIssues = modHealthReport == null ? 0 : modHealthReport.issues().size();
		boolean hasMore = totalIssues > 6;
		boolean expanded = hasMore && healthExpanded;
		int shown = expanded ? totalIssues : Math.min(totalIssues, 6);
		String toggleText = expanded ? "Show less" : "Show all " + totalIssues;
		int toggleW = Math.min(tw, this.font.width(toggleText) + 16);
		int summaryLines = modHealthReport == null ? 0 : Math.min(2, cachedWrap(modHealthReport.summary(), tw).size());
		int summaryH = summaryLines * 10;
		int issueAreaH = 0;
		if (modHealthReport != null) {
			if (totalIssues == 0) {
				issueAreaH = 10;
			} else if (expanded) {
				for (ModHealthIssue issue : modHealthReport.issues()) {
					issueAreaH += healthIssueHeight(issue, tw);
				}
			} else {
				issueAreaH = shown * 10;
			}
		}
		int toggleBlockH = hasMore ? 4 + 16 + 4 : 0;
		int noteAreaH = healthNoteLines.isEmpty() ? 0 : 6 + healthNoteLines.size() * 10 + (healthMoreNotes ? 10 : 0);
		int resultH = modHealthReport == null ? 0 : 6 + summaryH + toggleBlockH + issueAreaH + noteAreaH + 4;
		int cardH = 23 + descH + 4 + 18 + resultH + 6;
		UiDraw.card(g, x, cy, w, cardH, theme.panel, theme.border);
		UiDraw.cardTitle(g, this.font, "Mod Health", tx, cy + 9, theme.accent);
		drawWrapped(g, description, tx, cy + 23, tw, theme.muted, cy + 23 + descH, Math.max(1, descH / 10));
		boolean hasReport = modHealthReport != null;
		int bx = tx;
		healthScanButtonX = bx;
		healthScanButtonY = buttonsY;
		healthScanButtonW = scanW;
		healthScanButtonH = 18;
		drawButton(g, scanning ? "Scanning..." : "Scan mods folder", bx, buttonsY, scanW, 18, mouseX, mouseY,
				!hasReport && !scanning, !scanning);
		if (!scanning) {
			hit(bx, buttonsY, scanW, 18, () -> {
				ControlClient c = ControlClient.get();
				if (c.modHealth().requestScan()) {
					healthExpanded = false;
					c.setFeedback("Scanning mods folder...");
				}
			});
		}
		bx += scanW + 6;
		healthCopyButtonX = bx;
		healthCopyButtonY = buttonsY;
		healthCopyButtonW = copyW;
		healthCopyButtonH = 18;
		if (bx + copyW <= tx + tw) {
			drawButton(g, "Copy health report", bx, buttonsY, copyW, 18, mouseX, mouseY, false, hasReport);
			if (hasReport) {
				hit(bx, buttonsY, copyW, 18, () -> {
					ControlClient c = ControlClient.get();
					if (this.minecraft != null && modHealthReport != null) {
						this.minecraft.keyboardHandler.setClipboard(modHealthReport.toText());
						c.setFeedback("Copied sanitized mod health report.");
					}
				});
			}
		}
		if (hasReport) {
			int ry = buttonsY + 18 + 6;
			int summaryColor = modHealthReport.errors() > 0 ? UiDraw.DANGER
					: (modHealthReport.warnings() > 0 ? theme.warn : theme.success);
			ry = drawWrapped(g, modHealthReport.summary(), tx, ry, tw, summaryColor, ry + summaryH, 2);
			if (hasMore) {
				int toggleY = ry + 4;
				healthExpandButtonX = tx;
				healthExpandButtonY = toggleY;
				healthExpandButtonW = toggleW;
				healthExpandButtonH = 16;
				drawButton(g, toggleText, tx, toggleY, toggleW, 16, mouseX, mouseY, false);
				hit(tx, toggleY, toggleW, 16, () -> healthExpanded = !healthExpanded);
				ry = toggleY + 16 + 4;
			}
			if (totalIssues == 0) {
				g.drawString(this.font, "No structural issues found.", tx + 2, ry, theme.muted, false);
				ry += 10;
			} else if (expanded) {
				for (ModHealthIssue issue : modHealthReport.issues()) {
					int color = switch (issue.severity()) {
						case ERROR -> UiDraw.DANGER;
						case WARNING -> theme.warn;
						case INFO -> theme.muted;
					};
					int lineH = healthIssueHeight(issue, tw);
					ry = drawWrapped(g, issue.line(), tx + 2, ry, tw - 4, color, ry + lineH, 12);
				}
			} else {
				for (int i = 0; i < shown; i++) {
					ModHealthIssue issue = modHealthReport.issues().get(i);
					int color = switch (issue.severity()) {
						case ERROR -> UiDraw.DANGER;
						case WARNING -> theme.warn;
						case INFO -> theme.muted;
					};
					g.drawString(this.font, UiDraw.ellipsize(this.font, issue.line(), tw - 4), tx + 2, ry, color, false);
					ry += 10;
				}
			}
			if (!healthNoteLines.isEmpty()) {
				ry += 6;
				for (String noteLine : healthNoteLines) {
					g.drawString(this.font, UiDraw.ellipsize(this.font, noteLine, tw - 4), tx + 2, ry, theme.faint, false);
					ry += 10;
				}
				if (healthMoreNotes) {
					g.drawString(this.font, UiDraw.ellipsize(this.font, "... more notes in copied report.", tw - 4), tx + 2, ry, theme.faint, false);
				}
			}
		}
		return cy + cardH + 6;
	}

	private void rebuildHealthNotes(ModHealthReport report, int tw) {
		if (report == healthNoteReport && tw == healthNoteWidth) {
			return;
		}
		healthNoteReport = report;
		healthNoteWidth = tw;
		List<String> wrapped = new ArrayList<>();
		int width = Math.max(20, tw - 4);
		if (report.truncated()) {
			wrapped.addAll(cachedWrap("Results were truncated by scan limits.", width));
		}
		for (String note : report.notes()) {
			if (note != null && !note.isBlank()) {
				wrapped.addAll(cachedWrap("Note: " + note, width));
			}
		}
		final int maxLines = 4;
		healthMoreNotes = wrapped.size() > maxLines;
		healthNoteLines = List.copyOf(wrapped.subList(0, Math.min(maxLines, wrapped.size())));
	}

	private int healthIssueHeight(ModHealthIssue issue, int tw) {
		return Math.min(12, cachedWrap(issue.line(), Math.max(20, tw - 4)).size()) * 10;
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
	public boolean charTyped(CharacterEvent event) {
		boolean searchFocused = searchBox != null && searchVisible && this.getFocused() == searchBox;
		if (!searchFocused && searchBox != null && searchVisible
				&& keybindRebindTarget == null && rebindTarget == null
				&& event.codepoint() >= 32 && event.isAllowedChatCharacter()) {
			this.setFocused(searchBox);
		}
		return super.charTyped(event);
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
		if (this.page == ControlPage.TOOLS) {
			ensureToolSelectedVisible();
		} else {
			ensureSelectedVisible(visibleListRows);
		}
		refreshSelectedKeybindDetail();
		if (this.page == ControlPage.SOUND) {
			refreshSoundSelection();
		}
		return true;
	}

	private boolean activateSelection() {
		switch (this.page) {
			case TOOLS -> {
				ToolCatalog.Tool selected = selectedTool();
				if (selected == null) {
					return false;
				}
				openTool(selected);
				return true;
			}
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
			case SOUND -> {
				if (soundSelectedEvent == null) {
					return false;
				}
				previewSelectedSound();
				return true;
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
		int current = -1;
		for (int i = 0; i < PRIMARY_PAGES.length; i++) {
			if (PRIMARY_PAGES[i] == this.page) {
				current = i;
				break;
			}
		}
		if (current < 0) {
			ControlPage parent = this.page.isToolPage() ? ControlPage.TOOLS : ControlPage.OVERVIEW;
			for (int i = 0; i < PRIMARY_PAGES.length; i++) {
				if (PRIMARY_PAGES[i] == parent) {
					current = i;
					break;
				}
			}
		}
		int next = (Math.max(0, current) + direction + PRIMARY_PAGES.length) % PRIMARY_PAGES.length;
		switchPage(PRIMARY_PAGES[next]);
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
			return true;
		}
		if (event.button() == 0) {
			boolean inSearchField = searchVisible && searchBox != null
					&& inside((int) event.x(), (int) event.y(), searchFieldX, searchFieldY, searchFieldW, searchFieldH);
			if (inSearchField) {
				boolean inBox = inside((int) event.x(), (int) event.y(), searchBox.getX(), searchBox.getY(),
						searchBox.getWidth(), Math.max(searchBox.getHeight(), 10));
				if (!inBox) {
					this.setFocused(searchBox);
					return true;
				}
				return super.mouseClicked(event, doubleClick);
			}
			if (this.getFocused() == searchBox) {
				this.setFocused(null);
			}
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
		if (this.page == ControlPage.SOUND && mouseY >= bodyClipTop && mouseY <= bodyClipBottom
				&& inside((int) mouseX, (int) mouseY, soundListX, soundListY, soundListW, soundListH)) {
			int rows = Math.max(1, visibleListRows);
			int maxScroll = Math.max(0, soundEvents.size() - rows);
			int next = Math.max(0, Math.min(maxScroll, scrollOffset - (int) Math.signum(verticalAmount)));
			scrollOffset = next;
			return true;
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
		return this.page == ControlPage.OVERVIEW || this.page == ControlPage.TOOLS || this.page == ControlPage.PACK_XRAY
				|| this.page == ControlPage.SOUND || this.page == ControlPage.PERFORMANCE
				|| this.page == ControlPage.RECEIPT || this.page == ControlPage.SETTINGS
				|| this.page == ControlPage.ABOUT;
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
