package com.gingewe.control.perf;

/**
 * Fixed-capacity ring buffer of positive nanosecond samples. Allocation-free while sampling.
 */
public final class SampleBuffer {
	private final long[] values;
	private int head;
	private int size;
	private long dropped;

	public SampleBuffer(int capacity) {
		this.values = new long[Math.max(1, capacity)];
	}

	public void add(long value) {
		if (value <= 0L) {
			return;
		}
		values[head] = value;
		head = (head + 1) % values.length;
		if (size < values.length) {
			size++;
		} else {
			dropped++;
		}
	}

	public void clear() {
		head = 0;
		size = 0;
		dropped = 0L;
	}

	public int capacity() {
		return values.length;
	}

	public int size() {
		return size;
	}

	public long dropped() {
		return dropped;
	}

	/** Copies samples oldest-to-newest into dest. Returns the number written. */
	public int copyChronological(long[] dest, int offset, int max) {
		if (dest == null || max <= 0) {
			return 0;
		}
		int count = Math.min(Math.min(size, max), Math.max(0, dest.length - offset));
		int start = size == values.length ? head : 0;
		for (int i = 0; i < count; i++) {
			dest[offset + i] = values[(start + i) % values.length];
		}
		return count;
	}

	public long[] toArray() {
		long[] copy = new long[size];
		copyChronological(copy, 0, size);
		return copy;
	}
}
