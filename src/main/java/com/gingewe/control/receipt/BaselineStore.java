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

/** Atomic local storage for the baseline snapshot. Malformed or oversized files are ignored. */
public final class BaselineStore {
	private static final long MAX_FILE_BYTES = 1024 * 1024L;

	private BaselineStore() {
	}

	public static Optional<ClientBaseline> load(Path file) {
		if (file == null || !Files.exists(file)) {
			return Optional.empty();
		}
		try {
			if (Files.size(file) > MAX_FILE_BYTES) {
				return Optional.empty();
			}
			String text = Files.readString(file, StandardCharsets.UTF_8);
			if (text.isBlank()) {
				return Optional.empty();
			}
			ClientBaseline baseline = ConfigStore.GSON.fromJson(text, ClientBaseline.class);
			if (baseline == null) {
				return Optional.empty();
			}
			baseline.sanitize();
			return Optional.of(baseline);
		} catch (IOException | RuntimeException e) {
			return Optional.empty();
		}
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
