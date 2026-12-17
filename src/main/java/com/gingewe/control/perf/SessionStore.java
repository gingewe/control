package com.gingewe.control.perf;

import com.gingewe.control.config.ConfigStore;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/** Loads and saves the local benchmark session list. All writes are atomic where supported. */
public final class SessionStore {
	public static final int MAX_SESSIONS = 12;
	private static final long MAX_FILE_BYTES = 512 * 1024L;
	private static final Type LIST_TYPE = new TypeToken<List<BenchmarkSession>>() {
	}.getType();

	private SessionStore() {
	}

	public static List<BenchmarkSession> load(Path file) {
		if (file == null || !Files.exists(file)) {
			return List.of();
		}
		try {
			if (Files.size(file) > MAX_FILE_BYTES) {
				return List.of();
			}
			String text = Files.readString(file, StandardCharsets.UTF_8);
			if (text.isBlank()) {
				return List.of();
			}
			List<BenchmarkSession> parsed = ConfigStore.GSON.fromJson(text, LIST_TYPE);
			if (parsed == null) {
				return List.of();
			}
			List<BenchmarkSession> clean = new ArrayList<>();
			for (BenchmarkSession session : parsed) {
				if (session == null) {
					continue;
				}
				session.sanitize();
				clean.add(session);
			}
			if (clean.size() > MAX_SESSIONS) {
				clean = new ArrayList<>(clean.subList(clean.size() - MAX_SESSIONS, clean.size()));
			}
			return List.copyOf(clean);
		} catch (IOException | RuntimeException e) {
			return List.of();
		}
	}

	public static boolean save(Path file, List<BenchmarkSession> sessions) {
		if (file == null || sessions == null) {
			return false;
		}
		try {
			List<BenchmarkSession> copy = new ArrayList<>();
			int start = Math.max(0, sessions.size() - MAX_SESSIONS);
			for (int i = start; i < sessions.size(); i++) {
				BenchmarkSession session = sessions.get(i);
				if (session != null) {
					session.sanitize();
					copy.add(session);
				}
			}
			Path absolute = file.toAbsolutePath();
			Path parent = absolute.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Path temp = absolute.resolveSibling(absolute.getFileName() + ".tmp");
			String json = ConfigStore.GSON.toJson(copy);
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
