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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Pure-Java, read-only structural scan of a local mods folder. It reads only
 * top-level JAR metadata (fabric.mod.json) and entry names. It never loads mod
 * classes, executes code, changes files or uses the network.
 *
 * Checks are deliberately conservative: version ranges are not evaluated, and
 * findings are structural hints rather than crash diagnoses.
 */
public final class ModHealthScanner {
	public static final int MAX_JARS = 512;
	public static final int MAX_METADATA_BYTES = 256 * 1024;
	public static final int MAX_ENTRIES_PER_JAR = 20_000;
	public static final int MAX_RESOURCE_PATHS = 50_000;
	public static final int MAX_ISSUES = 200;
	public static final int MAX_RESOURCE_ISSUES = 40;

	private static final Set<String> BUILTIN_DEPENDENCIES = Set.of("minecraft", "java", "fabricloader");
	private static final String FABRIC_MOD_JSON = "fabric.mod.json";

	private record ModMeta(String id, String name, String version, String fileName, String environment,
			Map<String, String> depends, Map<String, String> conflicts, Map<String, String> breaks,
			List<String> provides) {
	}

	private ModHealthScanner() {
	}

	public static ModHealthReport scan(Path modsDir) {
		if (modsDir == null || !Files.isDirectory(modsDir)) {
			return new ModHealthReport("mods", 0, 0, 0, 0, 0, List.of(),
					List.of("Mods folder was not found."), false);
		}
		List<Path> jars = new ArrayList<>();
		try (Stream<Path> stream = Files.list(modsDir)) {
			stream.filter(Files::isRegularFile)
					.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
					.sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
					.forEach(jars::add);
		} catch (IOException | RuntimeException e) {
			return new ModHealthReport("mods", 0, 0, 0, 0, 0, List.of(),
					List.of("Mods folder could not be listed."), false);
		}

		boolean truncated = false;
		if (jars.size() > MAX_JARS) {
			jars = new ArrayList<>(jars.subList(0, MAX_JARS));
			truncated = true;
		}

		List<ModHealthIssue> issues = new ArrayList<>();
		List<String> notes = new ArrayList<>();
		List<ModMeta> metas = new ArrayList<>();
		Map<String, ModMeta> byId = new LinkedHashMap<>();
		Map<String, String> firstFileById = new HashMap<>();
		Map<String, String> resourceOwner = new HashMap<>();
		int resourceIssues = 0;
		int skippedResourceIssues = 0;
		boolean resourceLimitHit = false;
		boolean nestedJarsSeen = false;
		int jarsScanned = 0;

		for (Path jarPath : jars) {
			jarsScanned++;
			String fileName = jarPath.getFileName().toString();
			try (ZipFile zip = new ZipFile(jarPath.toFile())) {
				ZipEntry modEntry = zip.getEntry(FABRIC_MOD_JSON);
				if (modEntry == null || modEntry.isDirectory()) {
					issues.add(new ModHealthIssue(ModHealthIssue.Severity.INFO, "", fileName,
							"No fabric.mod.json found; not a Fabric mod."));
					continue;
				}
				if (modEntry.getSize() > MAX_METADATA_BYTES) {
					issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
							"fabric.mod.json is too large to inspect (> 256 KB)."));
					continue;
				}
				byte[] metadataBytes;
				try (InputStream in = zip.getInputStream(modEntry)) {
					metadataBytes = in.readNBytes(MAX_METADATA_BYTES + 1);
				}
				if (metadataBytes.length > MAX_METADATA_BYTES) {
					issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
							"fabric.mod.json is too large to inspect (> 256 KB)."));
					continue;
				}
				JsonObject root;
				try {
					JsonElement parsed = JsonParser.parseString(new String(metadataBytes, StandardCharsets.UTF_8));
					if (parsed == null || !parsed.isJsonObject()) {
						issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
								"fabric.mod.json is not a JSON object."));
						continue;
					}
					root = parsed.getAsJsonObject();
				} catch (RuntimeException e) {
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
				if (previousFile != null) {
					issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, id, name,
							"Duplicate mod id in " + previousFile + " and " + fileName + "."));
				}
				String environment = string(root, "environment");
				if ("server".equals(environment)) {
					issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, id, name,
							"Server-only mod in the client mods folder."));
				}

				Map<String, String> depends = stringMap(root, "depends");
				Map<String, String> conflicts = stringMap(root, "conflicts");
				Map<String, String> breaks = stringMap(root, "breaks");
				List<String> provides = stringList(root, "provides");
				List<String> mixinConfigs = mixinConfigs(root);
				for (String config : mixinConfigs) {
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
					if (entryName.startsWith("META-INF/jars/") && entryName.toLowerCase(Locale.ROOT).endsWith(".jar")) {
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
					if (owner != null && !owner.equals(fileName)) {
						if (resourceIssues < MAX_RESOURCE_ISSUES) {
							issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, id, name,
									"Resource path '" + entryName + "' is also provided by " + owner + "."));
							resourceIssues++;
						} else {
							skippedResourceIssues++;
						}
					}
				}

				ModMeta meta = new ModMeta(id, name, version, fileName, environment, depends, conflicts, breaks, provides);
				metas.add(meta);
				byId.putIfAbsent(id, meta);
			} catch (IOException | RuntimeException e) {
				issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, "", fileName,
						"JAR could not be opened as a ZIP archive."));
			}
		}

		if (nestedJarsSeen) {
			notes.add("Nested jars (jar-in-jar) are not scanned.");
		}
		if (resourceLimitHit) {
			truncated = true;
			notes.add("Resource path tracking stopped at " + MAX_RESOURCE_PATHS + " paths.");
		}
		if (skippedResourceIssues > 0) {
			truncated = true;
			notes.add(skippedResourceIssues + " additional resource overlap(s) were omitted.");
		}

		Map<String, ModMeta> provided = new LinkedHashMap<>(byId);
		for (ModMeta meta : metas) {
			for (String providedId : meta.provides()) {
				if (!providedId.isEmpty() && !provided.containsKey(providedId)) {
					provided.put(providedId, meta);
				}
			}
		}
		for (ModMeta meta : metas) {
			for (String dependency : meta.depends().keySet()) {
				if (BUILTIN_DEPENDENCIES.contains(dependency)) {
					continue;
				}
				if (!provided.containsKey(dependency)) {
					issues.add(new ModHealthIssue(ModHealthIssue.Severity.WARNING, meta.id(), meta.name(),
							"Required dependency '" + dependency + "' was not found in the mods folder."));
				}
			}
			Set<String> incompatible = new LinkedHashSet<>();
			incompatible.addAll(meta.conflicts().keySet());
			incompatible.addAll(meta.breaks().keySet());
			for (String target : incompatible) {
				if (target.isEmpty() || target.equals(meta.id())) {
					continue;
				}
				if (provided.containsKey(target)) {
					issues.add(new ModHealthIssue(ModHealthIssue.Severity.ERROR, meta.id(), meta.name(),
							"Declares a conflict with '" + target + "' which is present in the mods folder."));
				}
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
		return new ModHealthReport("mods", jarsScanned, byId.size(), errors, warnings, infos, limited, notes, truncated);
	}

	private static String string(JsonObject object, String key) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
			return "";
		}
		return element.getAsString().trim();
	}

	private static Map<String, String> stringMap(JsonObject object, String key) {
		Map<String, String> result = new LinkedHashMap<>();
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonObject()) {
			return result;
		}
		for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
			String name = entry.getKey() == null ? "" : entry.getKey().trim();
			if (name.isEmpty()) {
				continue;
			}
			JsonElement value = entry.getValue();
			String range = value != null && value.isJsonPrimitive() ? value.getAsString() : "*";
			result.put(name, range);
		}
		return result;
	}

	private static List<String> stringList(JsonObject object, String key) {
		List<String> result = new ArrayList<>();
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonArray()) {
			return result;
		}
		for (JsonElement item : element.getAsJsonArray()) {
			if (item != null && item.isJsonPrimitive() && item.getAsJsonPrimitive().isString()) {
				String value = item.getAsString().trim();
				if (!value.isEmpty()) {
					result.add(value);
				}
			}
		}
		return result;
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
				config = item.getAsString().trim();
			} else if (item != null && item.isJsonObject()) {
				config = string(item.getAsJsonObject(), "config");
			}
			if (!config.isEmpty()) {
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
}
