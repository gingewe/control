package com.gingewe.control.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Loads and saves ControlConfig as JSON. Writes are atomic where the file system supports it.
 * Malformed, oversized or unsupported files are backed up as "&lt;name&gt;.corrupt" and replaced with defaults.
 */
public final class ConfigStore {
	public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static final long MAX_FILE_BYTES = 256 * 1024L;
	private static final long MAX_BACKUP_BYTES = 1024 * 1024L;

	private ConfigStore() {
	}

	public record LoadResult(ControlConfig config, boolean recovered, String message, boolean migrated) {
	}

	public static LoadResult load(Path file) {
		return load(file, GSON);
	}

	public static LoadResult load(Path file, Gson gson) {
		if (file == null) {
			return new LoadResult(new ControlConfig(), false, null, false);
		}
		if (!Files.exists(file)) {
			return new LoadResult(new ControlConfig(), false, null, false);
		}

		String text;
		try {
			if (Files.size(file) > MAX_FILE_BYTES) {
				return recoverLarge(file);
			}
			text = Files.readString(file, StandardCharsets.UTF_8);
		} catch (IOException e) {
			return new LoadResult(new ControlConfig(), true, "Config file could not be read; defaults loaded.", false);
		}

		if (text.isBlank()) {
			return recover(file, "Config file was empty; defaults loaded.", text);
		}

		ControlConfig parsed;
		try {
			parsed = gson.fromJson(text, ControlConfig.class);
		} catch (RuntimeException e) {
			return recover(file, "Config file is malformed; defaults loaded.", text);
		}

		if (parsed == null) {
			return recover(file, "Config file had no data; defaults loaded.", text);
		}
		if (parsed.configVersion > ControlConfig.CURRENT_VERSION) {
			return recover(file, "Config version " + parsed.configVersion + " is newer than supported; defaults loaded.", text);
		}

		boolean migrated = parsed.configVersion > 0 && parsed.configVersion < ControlConfig.CURRENT_VERSION;
		boolean repaired = parsed.sanitize();
		String message = repaired ? "Invalid config values were replaced with defaults." : null;
		return new LoadResult(parsed, false, message, migrated);
	}

	public static boolean save(Path file, ControlConfig config) {
		return save(file, config, GSON);
	}

	public static boolean save(Path file, ControlConfig config, Gson gson) {
		if (file == null || config == null) {
			return false;
		}
		try {
			Path absolute = file.toAbsolutePath();
			Path parent = absolute.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Path temp = absolute.resolveSibling(absolute.getFileName() + ".tmp");
			String json = gson.toJson(config);
			Files.writeString(temp, json + System.lineSeparator(), StandardCharsets.UTF_8,
					StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
			try {
				Files.move(temp, absolute, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
			}
			return true;
		} catch (IOException | RuntimeException e) {
			return false;
		}
	}

	private static LoadResult recoverLarge(Path file) {
		String message = "Config file is too large; defaults loaded.";
		String backupName = null;
		boolean tooLargeToBackUp = false;
		try {
			if (Files.size(file) > MAX_BACKUP_BYTES) {
				tooLargeToBackUp = true;
			} else {
				Path backup = file.resolveSibling(file.getFileName() + ".corrupt");
				Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
				backupName = backup.getFileName().toString();
			}
		} catch (IOException | RuntimeException ignored) {
			// Backup is best effort; defaults are still returned.
		}
		String fullMessage = backupName != null
				? message + " Backup saved as " + backupName + "."
				: (tooLargeToBackUp ? message + " Backup skipped because the file exceeds 1 MB." : message);
		return new LoadResult(new ControlConfig(), true, fullMessage, false);
	}

	private static LoadResult recover(Path file, String message, String originalText) {
		String backupName = null;
		if (originalText != null) {
			try {
				Path backup = file.resolveSibling(file.getFileName() + ".corrupt");
				Files.writeString(backup, originalText, StandardCharsets.UTF_8,
						StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
				backupName = backup.getFileName().toString();
			} catch (IOException | RuntimeException ignored) {
				// Backup is best effort; defaults are still returned.
			}
		}
		String fullMessage = backupName != null
				? message + " Backup saved as " + backupName + "."
				: message;
		return new LoadResult(new ControlConfig(), true, fullMessage, false);
	}
}
