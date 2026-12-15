package com.gingewe.control.inspector;

import java.util.List;

public record KeybindConflict(String boundKeyName, String boundKeyDisplay, List<KeybindEntry> entries) {
}
