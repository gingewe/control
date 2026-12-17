package com.gingewe.control.client;

import com.gingewe.control.health.ModHealthIssue;
import com.gingewe.control.health.ModHealthReport;
import com.gingewe.control.health.ModHealthScanner;
import com.gingewe.control.health.ModHealthSnapshot;
import com.gingewe.control.health.ResolvedDependency;
import com.gingewe.control.health.ResolvedMod;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModEnvironment;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.ModOrigin;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * On-demand local mod folder health scan. Read-only; never loads, changes or
 * downloads mods. The scan runs on a single bounded daemon worker so the client
 * render thread is not blocked. The latest result is kept across page switches
 * and screen reopen until the client stops.
 */
public final class ModHealthService {
	private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "Control-ModHealth");
		thread.setDaemon(true);
		return thread;
	});
	private final AtomicReference<ModHealthReport> report = new AtomicReference<>();
	private final AtomicLong reportVersion = new AtomicLong();
	private final AtomicBoolean scanning = new AtomicBoolean();
	private volatile Path modsDir;

	public void init(Path gameDir) {
		modsDir = gameDir == null ? null : gameDir.resolve("mods");
	}

	public Path modsDir() {
		return modsDir;
	}

	public ModHealthReport report() {
		return report.get();
	}

	public long reportVersion() {
		return reportVersion.get();
	}

	public boolean isScanning() {
		return scanning.get();
	}

	/** Starts one asynchronous scan. Returns false when a scan is already running. */
	public boolean requestScan() {
		Path dir = modsDir;
		if (dir == null) {
			return false;
		}
		if (!scanning.compareAndSet(false, true)) {
			return false;
		}
		try {
			executor.execute(() -> {
				ModHealthReport result;
				try {
					ModHealthSnapshot snapshot = captureSnapshot();
					result = ModHealthScanner.scan(dir, snapshot);
				} catch (Throwable t) {
					result = failureReport();
				}
				report.set(result);
				reportVersion.incrementAndGet();
				scanning.set(false);
			});
		} catch (RejectedExecutionException e) {
			scanning.set(false);
			return false;
		}
		return true;
	}

	public void shutdown() {
		executor.shutdownNow();
		scanning.set(false);
	}

	private static ModHealthReport failureReport() {
		return new ModHealthReport("mods", 0, 0, 0, 0, 1, 0, 0,
				List.of(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", "", "Mod health scan could not complete.")),
				List.of(), false);
	}

	/**
	 * Builds a sanitized snapshot from Fabric Loader's resolved mod list.
	 * Nested jar mods, provided aliases, built-in modules and version predicates
	 * are resolved by Loader; no files are read or written here.
	 */
	static ModHealthSnapshot captureSnapshot() {
		FabricLoader loader = FabricLoader.getInstance();
		List<ModContainer> containers = new ArrayList<>(loader.getAllMods());
		containers.sort(Comparator.comparing(container -> {
			String id = container.getMetadata().getId();
			return id == null ? "" : id.toLowerCase(java.util.Locale.ROOT);
		}));
		Map<String, ModContainer> aliases = new HashMap<>();
		for (ModContainer container : containers) {
			String id = container.getMetadata().getId();
			if (id != null && !id.isBlank()) {
				aliases.putIfAbsent(id.trim(), container);
			}
		}
		for (ModContainer container : containers) {
			for (String provided : container.getMetadata().getProvides()) {
				if (provided != null && !provided.isBlank()) {
					aliases.putIfAbsent(provided.trim(), container);
				}
			}
		}
		List<ResolvedMod> mods = new ArrayList<>();
		for (ModContainer container : containers) {
			if (mods.size() >= ModHealthScanner.MAX_RESOLVED_MODS) {
				break;
			}
			ModMetadata metadata = container.getMetadata();
			ModOrigin origin = container.getOrigin();
			String type = metadata.getType();
			boolean builtin = type != null && "builtin".equalsIgnoreCase(type);
			boolean nested = origin != null && origin.getKind() == ModOrigin.Kind.NESTED;
			boolean serverOnly = metadata.getEnvironment() == ModEnvironment.SERVER;
			List<ResolvedDependency> dependencies = new ArrayList<>();
			for (ModDependency dependency : metadata.getDependencies()) {
				if (dependencies.size() >= ModHealthScanner.MAX_DEPENDENCIES_PER_MOD) {
					break;
				}
				ResolvedDependency.Kind kind = switch (dependency.getKind()) {
					case DEPENDS -> ResolvedDependency.Kind.DEPENDS;
					case BREAKS -> ResolvedDependency.Kind.BREAKS;
					case CONFLICTS -> ResolvedDependency.Kind.CONFLICTS;
					default -> null;
				};
				if (kind == null) {
					continue;
				}
				String targetId = dependency.getModId();
				ModContainer target = targetId == null ? null : aliases.get(targetId.trim());
				boolean present = target != null;
				String targetVersion = present ? target.getMetadata().getVersion().getFriendlyString() : "";
				boolean matches = false;
				if (present) {
					try {
						matches = dependency.matches(target.getMetadata().getVersion());
					} catch (RuntimeException ignored) {
						matches = false;
					}
				}
				dependencies.add(new ResolvedDependency(kind, targetId, present, targetVersion, matches));
			}
			List<String> provides = new ArrayList<>();
			for (String provided : metadata.getProvides()) {
				if (provided != null && !provided.isBlank() && provides.size() < ModHealthScanner.MAX_PROVIDES_PER_MOD) {
					provides.add(provided.trim());
				}
			}
			try {
				mods.add(new ResolvedMod(metadata.getId(), metadata.getName(),
						metadata.getVersion().getFriendlyString(), rootFileName(container), provides, builtin, nested,
						serverOnly, dependencies));
			} catch (RuntimeException ignored) {
				// A malformed third-party metadata entry must not break the scan.
			}
		}
		return new ModHealthSnapshot(mods);
	}

	private static String rootFileName(ModContainer container) {
		ModContainer root = container;
		for (int i = 0; i < 8; i++) {
			var parent = root.getContainingMod();
			if (parent.isEmpty() || parent.get() == root) {
				break;
			}
			root = parent.get();
		}
		try {
			ModOrigin origin = root.getOrigin();
			if (origin != null && origin.getKind() == ModOrigin.Kind.PATH) {
				List<Path> paths = origin.getPaths();
				if (paths != null && !paths.isEmpty()) {
					Path fileName = paths.get(0).getFileName();
					if (fileName != null) {
						return fileName.toString();
					}
				}
			}
		} catch (RuntimeException ignored) {
			// Fall back to an empty file label; no absolute path is ever exposed.
		}
		return "";
	}
}
