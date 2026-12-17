package com.gingewe.control.health;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipError;
import java.util.zip.ZipFile;

/**
 * Pure-Java, read-only structural scan of a local mods folder. The scan reads
 * top-level JAR metadata (fabric.mod.json) and entry names, and evaluates
 * dependencies against Fabric Loader's resolved mod metadata supplied in a
 * {@link ModHealthSnapshot}. It never loads mod classes, executes code, changes
 * files or uses the network.
 *
 * Active mods use Loader-resolved metadata: nested jar mods, provided aliases,
 * built-in modules and version predicates are handled the same way as Loader.
 * Installed JARs that are not active in this session are reported as
 * unverified; their dependencies are not treated as confirmed failures.
 */
public final class ModHealthScanner {
	public static final int MAX_JARS = 512;
	public static final int MAX_METADATA_BYTES = 256 * 1024;
	public static final int MAX_ENTRIES_PER_JAR = 20_000;
	public static final int MAX_RESOURCE_PATHS = 50_000;
	public static final int MAX_ISSUES = 200;
	public static final int MAX_RESOURCE_ISSUES = 40;
	public static final int MAX_RESOLVED_MODS = 4096;
	public static final int MAX_DEPENDENCIES_PER_MOD = 128;
	public static final int MAX_DEPENDENCY_CHECKS = 20_000;
	public static final int MAX_PROVIDES_PER_MOD = 64;
	public static final int MAX_MIXIN_CHECKS = 32;

	private static final Set<String> BUILTIN_DEPENDENCIES = Set.of("minecraft", "java", "fabricloader");
	private static final String FABRIC_MOD_JSON = "fabric.mod.json";

	private record ConflictEvent(ResolvedDependency.Kind kind, String sourceId, String sourceName, String targetId,
			String targetVersion, boolean mutual) {
	}

	private ModHealthScanner() {
	}

	public static ModHealthReport scan(Path modsDir) {
		return scan(modsDir, ModHealthSnapshot.empty());
	}

	public static ModHealthReport scan(Path modsDir, ModHealthSnapshot snapshot) {
		List<String> notes = new ArrayList<>();
		List<ModHealthIssue> issues = new ArrayList<>();
		boolean truncated = false;

		ModHealthSnapshot safeSnapshot = snapshot == null ? ModHealthSnapshot.empty() : snapshot;
		List<ResolvedMod> resolved = new ArrayList<>();
		Map<String, ResolvedMod> aliases = new LinkedHashMap<>();
		Set<String> activeRootFiles = new HashSet<>();
		int activeMods = 0;
		int nestedMods = 0;
		int builtinMods = 0;
		for (ResolvedMod mod : safeSnapshot.mods()) {
			if (mod == null) {
				continue;
			}
			if (resolved.size() >= MAX_RESOLVED_MODS) {
				truncated = true;
				notes.add("Fabric Loader mod list was truncated at " + MAX_RESOLVED_MODS + " entries.");
				break;
			}
			String id = cleanText(mod.id(), 96);
			if (id.isEmpty()) {
				continue;
			}
			String name = cleanText(mod.name(), 96);
			if (name.isEmpty()) {
				name = id;
			}
			String version = cleanText(mod.version(), 48);
			String file = cleanFileName(mod.installedFile());
			List<String> provides = new ArrayList<>();
			boolean providesTruncated = false;
			for (String provided : mod.provides()) {
				String cleaned = cleanText(provided, 96);
				if (cleaned.isEmpty()) {
					continue;
				}
				if (provides.size() < MAX_PROVIDES_PER_MOD) {
					provides.add(cleaned);
				} else {
					providesTruncated = true;
				}
			}
			if (providesTruncated) {
				truncated = true;
				notes.add("Provided aliases were truncated for " + id + ".");
			}
			List<ResolvedDependency> dependencies = mod.dependencies().size() > MAX_DEPENDENCIES_PER_MOD
					? new ArrayList<>(mod.dependencies().subList(0, MAX_DEPENDENCIES_PER_MOD))
					: new ArrayList<>(mod.dependencies());
			if (mod.dependencies().size() > MAX_DEPENDENCIES_PER_MOD) {
				truncated = true;
				notes.add("Dependency list was truncated for " + id + ".");
			}
			ResolvedMod cleaned = new ResolvedMod(id, name, version, file, provides, mod.builtin(), mod.nested(),
					mod.serverOnly(), dependencies);
			resolved.add(cleaned);
			if (cleaned.builtin()) {
				builtinMods++;
			} else {
				activeMods++;
				if (cleaned.nested()) {
					nestedMods++;
				}
				if (!cleaned.nested() && !cleaned.installedFile().isEmpty()) {
					activeRootFiles.add(cleaned.installedFile().toLowerCase(Locale.ROOT));
				}
			}
		}
		for (ResolvedMod mod : resolved) {
			aliases.putIfAbsent(mod.id(), mod);
		}
		for (ResolvedMod mod : resolved) {
			for (String provided : mod.provides()) {
				aliases.putIfAbsent(provided, mod);
			}
		}
		if (resolved.isEmpty()) {
			notes.add("No Fabric Loader resolved mod metadata was supplied; dependency checks were skipped.");
		}

		boolean folderAvailable = modsDir != null && Files.isDirectory(modsDir);
		int jarsScanned = 0;
		boolean nestedJarsSeen = false;
		if (!folderAvailable) {
			notes.add("Mods folder was not found.");
		} else {
			List<Path> jars = new ArrayList<>();
			boolean listed = true;
			try (Stream<Path> stream = Files.list(modsDir)) {
				stream.filter(Files::isRegularFile)
						.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
						.sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
						.forEach(jars::add);
			} catch (IOException | RuntimeException e) {
				listed = false;
				notes.add("Mods folder could not be listed.");
			}
			if (listed) {
				if (jars.size() > MAX_JARS) {
					jars = new ArrayList<>(jars.subList(0, MAX_JARS));
					truncated = true;
					notes.add("Installed JAR scan stopped at " + MAX_JARS + " files.");
				}
				Map<String, String> firstFileById = new HashMap<>();
				Map<String, String> resourceOwner = new HashMap<>();
				int resourceIssues = 0;
				int skippedResourceIssues = 0;
				boolean resourceLimitHit = false;

				for (Path jarPath : jars) {
					jarsScanned++;
					String fileName = cleanFileName(jarPath.getFileName().toString());
					boolean loadedRoot = activeRootFiles.contains(fileName.toLowerCase(Locale.ROOT));
					try (ZipFile zip = new ZipFile(jarPath.toFile())) {
						ZipEntry modEntry = zip.getEntry(FABRIC_MOD_JSON);
						if (modEntry == null || modEntry.isDirectory()) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.INFO, "", fileName,
									"No fabric.mod.json found; not a Fabric mod."));
							continue;
						}
						JsonObject root;
						if (modEntry.getSize() > MAX_METADATA_BYTES) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
									"fabric.mod.json is too large to inspect (> 256 KB)."));
							continue;
						}
						try (InputStream in = zip.getInputStream(modEntry)) {
							byte[] metadataBytes = in.readNBytes(MAX_METADATA_BYTES + 1);
							if (metadataBytes.length > MAX_METADATA_BYTES) {
								issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
										"fabric.mod.json is too large to inspect (> 256 KB)."));
								continue;
							}
							JsonElement parsed = JsonParser.parseString(new String(metadataBytes, StandardCharsets.UTF_8));
							if (parsed == null || !parsed.isJsonObject()) {
								issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
										"fabric.mod.json is not a JSON object."));
								continue;
							}
							root = parsed.getAsJsonObject();
						} catch (RuntimeException | StackOverflowError e) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
									"fabric.mod.json is not valid JSON."));
							continue;
						}

						String id = string(root, "id");
						String name = string(root, "name");
						String version = string(root, "version");
						if (id.isEmpty()) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
									"fabric.mod.json has no mod id."));
							continue;
						}
						if (name.isEmpty()) {
							name = id;
						}
						if (version.isEmpty()) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, id, name,
									"fabric.mod.json has no version."));
						}
						String previousFile = firstFileById.putIfAbsent(id, fileName);
						if (previousFile != null && !previousFile.equalsIgnoreCase(fileName)) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, id, name,
									"Duplicate mod id in " + previousFile + " and " + fileName + "."));
						}
						if (!loadedRoot) {
							ResolvedMod active = aliases.get(id);
							if (active != null && !active.builtin()) {
								issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, id, name,
										"Mod id '" + id + "' is already loaded from "
												+ (active.installedFile().isEmpty() ? "an active mod" : active.installedFile())
												+ "; this installed JAR is not loaded in this session."));
							}
						}
						String environment = string(root, "environment");
						if ("server".equals(environment)) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, id, name,
									"Server-only mod in the client mods folder."));
						}

						List<String> mixinConfigs = mixinConfigs(root);
						for (int i = 0; i < mixinConfigs.size() && i < MAX_MIXIN_CHECKS; i++) {
							String config = mixinConfigs.get(i);
							if (zip.getEntry(stripLeadingSlash(config)) == null) {
								issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, id, name,
										"Mixin config '" + config + "' is declared but not found in this JAR."));
							}
						}
						String accessWidener = string(root, "accessWidener");
						if (!accessWidener.isEmpty() && zip.getEntry(stripLeadingSlash(accessWidener)) == null) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, id, name,
									"Access widener '" + accessWidener + "' is declared but not found in this JAR."));
						}

						int entryCount = 0;
						var entries = zip.entries();
						while (entries.hasMoreElements()) {
							ZipEntry entry = entries.nextElement();
							if (++entryCount > MAX_ENTRIES_PER_JAR) {
								truncated = true;
								notes.add("Entry scan stopped at " + MAX_ENTRIES_PER_JAR + " entries for " + fileName + ".");
								break;
							}
							String entryName = entry.getName();
							if (entry.isDirectory()) {
								continue;
							}
							if (entryName.startsWith("META-INF/jars/")
									&& entryName.toLowerCase(Locale.ROOT).endsWith(".jar")) {
								nestedJarsSeen = true;
								continue;
							}
							if (!(entryName.startsWith("assets/") || entryName.startsWith("data/"))) {
								continue;
							}
							if (resourceOwner.size() >= MAX_RESOURCE_PATHS) {
								resourceLimitHit = true;
								continue;
							}
							String owner = resourceOwner.putIfAbsent(entryName, fileName);
							if (owner != null && !owner.equalsIgnoreCase(fileName)) {
								if (resourceIssues < MAX_RESOURCE_ISSUES) {
									issues.add(new ModHealthIssue(ModHealthIssue.Severity.INFO, id, name,
											"Resource file '" + entryName + "' also exists in " + owner
													+ "; duplicate resources are resolved by mod order and are usually harmless."));
									resourceIssues++;
								} else {
									skippedResourceIssues++;
								}
							}
						}

						if (!loadedRoot) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.INFO, id, name,
									"Installed JAR is not loaded in this session; restart Minecraft and scan again to verify its dependencies and version ranges."));
						}
					} catch (IOException | RuntimeException | ZipError e) {
						issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
								"JAR could not be opened as a ZIP archive."));
					}
				}

				if (nestedJarsSeen) {
					notes.add("Nested jar entries were seen; nested mods are taken from Fabric Loader's resolved metadata, not read directly.");
				}
				if (resourceLimitHit) {
					truncated = true;
					notes.add("Resource path tracking stopped at " + MAX_RESOURCE_PATHS + " paths.");
				}
				if (skippedResourceIssues > 0) {
					truncated = true;
					notes.add(skippedResourceIssues + " additional resource overlap(s) were omitted.");
				}
			}
		}

		Map<String, ConflictEvent> conflictEvents = new LinkedHashMap<>();
		int dependencyChecks = 0;
		boolean dependencyLimitHit = false;
		for (ResolvedMod mod : resolved) {
			if (mod.builtin()) {
				continue;
			}
			if (mod.serverOnly()) {
				issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, mod.id(), mod.name(),
						"Server-only mod is active in the client environment."));
			}
			for (ResolvedDependency dependency : mod.dependencies()) {
				if (dependency == null) {
					continue;
				}
				if (++dependencyChecks > MAX_DEPENDENCY_CHECKS) {
					dependencyLimitHit = true;
					break;
				}
				String targetId = cleanText(dependency.modId(), 96);
				if (targetId.isEmpty()) {
					continue;
				}
				ResolvedDependency.Kind kind = dependency.kind() == null ? ResolvedDependency.Kind.DEPENDS : dependency.kind();
				ResolvedMod target = aliases.get(targetId);
				boolean present = target != null && dependency.targetPresent();
				String targetVersion = present
						? (!target.version().isEmpty() ? target.version() : cleanText(dependency.targetVersion(), 48))
						: "";
				if (kind == ResolvedDependency.Kind.DEPENDS) {
					if (!present) {
						if (BUILTIN_DEPENDENCIES.contains(targetId)) {
							continue;
						}
						issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, mod.id(), mod.name(),
								"Required dependency '" + targetId + "' was not found in Fabric Loader's resolved mod list."));
					} else if (!dependency.matches()) {
						issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, mod.id(), mod.name(),
								"Required dependency '" + targetId + "' is loaded at version " + versionText(targetVersion)
										+ " but does not satisfy the declared version range."));
					}
					continue;
				}
				if (!present || !dependency.matches() || targetId.equals(mod.id())) {
					continue;
				}
				String first = mod.id().compareTo(targetId) <= 0 ? mod.id() : targetId;
				String second = mod.id().compareTo(targetId) <= 0 ? targetId : mod.id();
				String key = kind.name() + ":" + first + "|" + second;
				ConflictEvent existing = conflictEvents.get(key);
				if (existing == null) {
					conflictEvents.put(key, new ConflictEvent(kind, mod.id(), mod.name(), targetId,
							versionText(targetVersion), false));
				} else if (!existing.sourceId().equals(mod.id())) {
					conflictEvents.put(key, new ConflictEvent(kind, existing.sourceId(), existing.sourceName(),
							existing.targetId(), existing.targetVersion(), true));
				}
			}
			if (dependencyLimitHit) {
				break;
			}
		}
		if (dependencyLimitHit) {
			truncated = true;
			notes.add("Dependency checks stopped at " + MAX_DEPENDENCY_CHECKS + " entries.");
		}
		for (ConflictEvent event : conflictEvents.values()) {
			if (event.kind() == ResolvedDependency.Kind.BREAKS) {
				String message = event.mutual()
						? "Mutual declared break with '" + event.targetId() + "' " + event.targetVersion()
								+ "; both mods declare the installed versions incompatible."
						: "Declares a break with '" + event.targetId() + "' " + event.targetVersion()
								+ "; the installed version matches the declared incompatible range.";
				issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, event.sourceId(), event.sourceName(), message));
			} else if (event.kind() == ResolvedDependency.Kind.CONFLICTS) {
				String message = event.mutual()
						? "Mutual declared conflict with '" + event.targetId() + "' " + event.targetVersion()
								+ " (soft; Fabric Loader does not block loading)."
						: "Declares a conflict with '" + event.targetId() + "' " + event.targetVersion()
								+ " (soft; Fabric Loader does not block loading).";
				issues.add(new ModHealthIssue(ModHealthIssue.Severity.INFO, event.sourceId(), event.sourceName(), message));
			}
		}

		issues.sort(Comparator.comparingInt((ModHealthIssue issue) -> issue.severity().ordinal())
				.thenComparing(ModHealthIssue::modId, String.CASE_INSENSITIVE_ORDER)
				.thenComparing(ModHealthIssue::message, String.CASE_INSENSITIVE_ORDER));
		int errors = 0;
		int warnings = 0;
		int infos = 0;
		for (ModHealthIssue issue : issues) {
			switch (issue.severity()) {
				case ERROR -> errors++;
				case WARNING -> warnings++;
				case INFO -> infos++;
			}
		}
		List<ModHealthIssue> limited = issues;
		if (issues.size() > MAX_ISSUES) {
			limited = new ArrayList<>(issues.subList(0, MAX_ISSUES));
			truncated = true;
			notes.add((issues.size() - MAX_ISSUES) + " additional issue(s) were omitted.");
		}
		return new ModHealthReport("mods", jarsScanned, activeMods, nestedMods, builtinMods, errors, warnings, infos,
				limited, notes, truncated);
	}

	private static String versionText(String version) {
		return version == null || version.isBlank() ? "unknown" : version;
	}

	private static String string(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
			return "";
		}
		return cleanText(element.getAsString(), 160);
	}

	private static List<String> mixinConfigs(JsonObject object) {
		List<String> result = new ArrayList<>();
		JsonElement element = object.get("mixins");
		if (element == null || !element.isJsonArray()) {
			return result;
		}
		for (JsonElement item : element.getAsJsonArray()) {
			String config = "";
			if (item != null && item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) {
				config = cleanText(item.getAsString(), 160);
			} else if (item != null && item.isJsonObject()) {
				config = string(item.getAsJsonObject(), "config");
			}
			if (!config.isEmpty() && result.size() < MAX_MIXIN_CHECKS) {
				result.add(config);
			}
		}
		return result;
	}

	private static String stripLeadingSlash(String value) {
		String result = value;
		while (result.startsWith("/")) {
			result = result.substring(1);
		}
		return result;
	}

	private static String cleanText(String value, int max) {
		if (value == null) {
			return "";
		}
		String cleaned = value.replaceAll("[\\p{Cntrl}]", " ").trim();
		return cleaned.length() > max ? cleaned.substring(0, max) : cleaned;
	}

	private static String cleanFileName(String value) {
		String cleaned = cleanText(value, 160);
		int slash = Math.max(cleaned.lastIndexOf('/'), cleaned.lastIndexOf('\\'));
		return slash >= 0 ? cleaned.substring(slash + 1) : cleaned;
	}
}
