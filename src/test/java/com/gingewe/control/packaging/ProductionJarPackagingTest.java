package com.gingewe.control.packaging;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Packaging regressions: the remapped production JAR must contain every mixin class
 * declared by its metadata, and a loadable sources JAR must never be produced.
 */
class ProductionJarPackagingTest {
	private static Path productionJar() {
		String path = System.getProperty("control.productionJar");
		assertNotNull(path, "control.productionJar must be set by build.gradle");
		Path jar = Path.of(path);
		assertTrue(Files.isRegularFile(jar), "production JAR is missing: " + jar);
		return jar;
	}

	private static String readEntry(ZipFile zip, String name) throws IOException {
		ZipEntry entry = zip.getEntry(name);
		assertNotNull(entry, "missing JAR entry: " + name);
		try (InputStream in = zip.getInputStream(entry)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	@Test
	void productionJarHasExpandedVersionAndClientEntrypoint() throws IOException {
		Path jar = productionJar();
		try (ZipFile zip = new ZipFile(jar.toFile())) {
			JsonObject metadata = JsonParser.parseString(readEntry(zip, "fabric.mod.json")).getAsJsonObject();
			String expectedVersion = System.getProperty("control.expectedVersion");
			assertNotNull(expectedVersion, "control.expectedVersion must be set by build.gradle");
			assertEquals(expectedVersion, metadata.get("version").getAsString());
			assertFalse(metadata.get("version").getAsString().contains("${"), "version placeholder was not expanded");
			assertEquals("client", metadata.get("environment").getAsString());
			assertEquals("assets/control/icon.png", metadata.get("icon").getAsString());
			assertTrue(entryNames(zip).contains("assets/control/icon.png"), "mod icon missing from production JAR");

			JsonArray clientEntrypoints = metadata.getAsJsonObject("entrypoints").getAsJsonArray("client");
			assertFalse(clientEntrypoints.isEmpty(), "client entrypoint list is empty");
			Set<String> entries = entryNames(zip);
			for (JsonElement entrypoint : clientEntrypoints) {
				String name = entrypoint.isJsonObject()
						? entrypoint.getAsJsonObject().get("value").getAsString()
						: entrypoint.getAsString();
				String className = name.split("::", 2)[0];
				assertTrue(entries.contains(className.replace('.', '/') + ".class"),
						"client entrypoint class missing from production JAR: " + className);
			}
		}
	}

	@Test
	void productionJarContainsAllDeclaredMixinClasses() throws IOException {
		Path jar = productionJar();
		try (ZipFile zip = new ZipFile(jar.toFile())) {
			JsonObject metadata = JsonParser.parseString(readEntry(zip, "fabric.mod.json")).getAsJsonObject();
			JsonArray mixinConfigs = metadata.getAsJsonArray("mixins");
			assertNotNull(mixinConfigs, "fabric.mod.json has no mixins");
			assertFalse(mixinConfigs.isEmpty(), "fabric.mod.json mixin list is empty");

			Set<String> entries = entryNames(zip);
			int mixinClassCount = 0;
			for (JsonElement element : mixinConfigs) {
				String configName = element.isJsonObject()
						? element.getAsJsonObject().get("config").getAsString()
						: element.getAsString();
				JsonObject config = JsonParser.parseString(readEntry(zip, configName)).getAsJsonObject();
				String packagePath = config.has("package")
						? config.get("package").getAsString().replace('.', '/')
						: "";
				for (String key : List.of("mixins", "client", "server")) {
					if (!config.has(key)) {
						continue;
					}
					for (JsonElement mixin : config.getAsJsonArray(key)) {
						String mixinName = mixin.getAsString();
						String className = packagePath.isEmpty() ? mixinName : packagePath + "/" + mixinName;
						String classEntry = className.replace('.', '/') + ".class";
						assertTrue(entries.contains(classEntry),
								"declared mixin class missing from production JAR: " + classEntry + " (" + configName + ")");
						mixinClassCount++;
					}
				}
			}
			assertTrue(mixinClassCount >= 4,
					"expected at least the 4 Control mixin classes, found " + mixinClassCount);
			assertTrue(entries.contains("control.client.mixins.json"), "client mixin config missing from production JAR");
		}
	}

	@Test
	void buildProducesOnlyInstallableProductionJarNotSourcesJar() throws IOException {
		Path jar = productionJar();
		try (ZipFile zip = new ZipFile(jar.toFile())) {
			Set<String> entries = entryNames(zip);
			List<String> sources = entries.stream().filter(name -> name.endsWith(".java")).toList();
			assertTrue(sources.isEmpty(), "production JAR must not contain source files: " + sources);
			assertTrue(entries.contains("com/gingewe/control/client/mixin/GameRendererMixin.class"));
			assertTrue(entries.contains("com/gingewe/control/client/mixin/KeyboardHandlerMixin.class"));
			assertTrue(entries.contains("com/gingewe/control/client/mixin/KeyboardInputMixin.class"));
			assertTrue(entries.contains("com/gingewe/control/client/mixin/KeyMappingMixin.class"));
		}

		Path libs = jar.getParent();
		List<String> sourcesJars = new ArrayList<>();
		List<String> allJars = new ArrayList<>();
		try (var stream = Files.list(libs)) {
			stream.map(p -> p.getFileName().toString())
				.filter(name -> name.endsWith(".jar"))
				.forEach(name -> {
					allJars.add(name);
					if (name.endsWith("-sources.jar") || name.endsWith("-dev.jar")) {
						sourcesJars.add(name);
					}
				});
		}
		assertTrue(sourcesJars.isEmpty(),
				"build/libs must not contain installable-looking sources/dev JARs: " + sourcesJars);
		assertEquals(List.of(jar.getFileName().toString()), allJars,
				"build/libs must contain only the current production JAR");
	}

	private static Set<String> entryNames(ZipFile zip) {
		Set<String> names = new HashSet<>();
		var entries = zip.entries();
		while (entries.hasMoreElements()) {
			names.add(entries.nextElement().getName());
		}
		return names;
	}
}
