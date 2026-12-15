package com.gingewe.control.input;

public record TraceEvent(InputStage stage, String detail, long atMillis) {
}
