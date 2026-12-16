package com.gingewe.control.receipt;

import com.gingewe.control.config.ConfigStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;

/** Atomic local storage for the baseline snapshot. Malformed, oversized or future files are rejected. */
public final class BaselineStore {
	private static final long MAX_FILE_BYTES = 1024 * 1024L;
	private static final long MAX_BACKUP_BYTES = 1024 * 1024L;

	public record LoadResult(Optional<ClientBaseline> baseline, String notice) {
		public LoadResult {
			baseline = baseline == null ? Optional.empty() : baseline;
		}
	}

	private BaselineStore() {
	}

	public static Optional<ClientBaseline> load(Path file) {
		return loadResult(file).baseline();
	}

	public static LoadResult loadResult(Path file) {
		if (file == null || !Files.exists(file)) {
			return new LoadResult(Optional.empty(), null);
		}
		try {
			if (Files.size(file) > MAX_FILE_BYTES) {
				return reject(file, "Saved baseline is too large and was ignored.", null);
			}
			String text = Files.readString(file, StandardCharsets.UTF_8);
			if (text.isBlank()) {
				return reject(file, "Saved baseline was empty and was ignored.", text);
			}
			ClientBaseline baseline;
			try {
				baseline = ConfigStore.GSON.fromJson(text, ClientBaseline.class);
			} catch (RuntimeException e) {
				return reject(file, "Saved baseline could not be read; defaults loaded. Save a new baseline.", text);
			}
			if (baseline == null) {
				return reject(file, "Saved baseline had no data and was ignored.", text);
			}
			if (baseline.schemaVersion > ClientBaseline.CURRENT_SCHEMA) {
				return reject(file, "Saved baseline version " + baseline.schemaVersion
						+ " is newer than supported; it was not changed. Save a new baseline.", text);
			}
			baseline.sanitize();
			return new LoadResult(Optional.of(baseline), null);
		} catch (IOException | RuntimeException e) {
			return new LoadResult(Optional.empty(), "Saved baseline could not be read; save a new baseline.");
		}
	}

	private static LoadResult reject(Path file, String message, String originalText) {
		String backupName = null;
		boolean tooLargeToBackUp = false;
		try {
			if (originalText == null && Files.size(file) > MAX_BACKUP_BYTES) {
				tooLargeToBackUp = true;
			} else {
				Path backup = file.resolveSibling(file.getFileName() + ".corrupt");
				if (originalText != null) {
					Files.writeString(backup, originalText, StandardCharsets.UTF_8,
							StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
				} else {
					Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
				}
				backupName = backup.getFileName().toString();
			}
		} catch (IOException | RuntimeException ignored) {
			// Backup is best effort; the original file is never modified here.
		}
		String full = backupName != null
				? message + " Backup saved as " + backupName + "."
				: (tooLargeToBackUp ? message + " Backup skipped because the file exceeds 1 MB." : message);
		return new LoadResult(Optional.empty(), full);
	}

	public static boolean save(Path file, ClientBaseline baseline) {
		if (file == null || baseline == null) {
			return false;
		}
		try {
			baseline.sanitize();
			Path absolute = file.toAbsolutePath();
			Path parent = absolute.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Path temp = absolute.resolveSibling(absolute.getFileName() + ".tmp");
			String json = ConfigStore.GSON.toJson(baseline);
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
}
