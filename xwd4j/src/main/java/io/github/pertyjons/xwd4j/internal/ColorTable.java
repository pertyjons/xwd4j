package io.github.pertyjons.xwd4j.internal;

import java.util.stream.IntStream;

/// A map from packed colours to positive numbers, without boxing.
final class ColorTable {
  /// Spreads similar colours over the table. This is 2^32 divided by the golden ratio.
  static final int HASH_MULTIPLIER = 0x9E3779B9;

  /// Mixes the high bits, which vary most after the multiplication, into the low ones.
  private static final int HASH_SHIFT = 15;

  private static final int INITIAL_SLOTS = 1024; // Must be a power of two.

  private int[] keys = new int[INITIAL_SLOTS];
  private int[] values = new int[INITIAL_SLOTS];
  private int size;

  /// Counts the colours in an image, giving up once there are more than `maxColors`. Check
  /// [#size()] to see whether that happened.
  static ColorTable count(int[] argb, int maxColors) {
    var table = new ColorTable();
    int start = 0;
    // Screenshots have long runs of one colour, so add a run at a time.
    for (int i = 1; i <= argb.length && table.size <= maxColors; i++) {
      if (i == argb.length || argb[i] != argb[start]) {
        table.add(argb[start], i - start);
        start = i;
      }
    }
    return table;
  }

  int size() {
    return size;
  }

  /// The value for a colour, or 0 if it is missing.
  int get(int color) {
    return values[slot(color)];
  }

  /// Adds a positive amount to the value for a colour.
  void add(int color, int amount) {
    int slot = slot(color);
    if (values[slot] == 0) {
      keys[slot] = color;
      size++;
    }
    values[slot] += amount;
    if (size > keys.length / 2) {
      grow();
    }
  }

  /// All colours in ascending unsigned order, so that results never depend on hashing.
  int[] colors() {
    return IntStream.range(0, keys.length)
        .filter(slot -> values[slot] != 0)
        .map(slot -> keys[slot] ^ Integer.MIN_VALUE)
        .sorted()
        .map(color -> color ^ Integer.MIN_VALUE)
        .toArray();
  }

  private int slot(int color) {
    int mask = keys.length - 1;
    int hash = color * HASH_MULTIPLIER;
    int slot = (hash ^ hash >>> HASH_SHIFT) & mask;
    while (values[slot] != 0 && keys[slot] != color) {
      slot = slot + 1 & mask;
    }
    return slot;
  }

  private void grow() {
    int[] oldKeys = keys;
    int[] oldValues = values;
    keys = new int[oldKeys.length * 2];
    values = new int[oldKeys.length * 2];
    for (int i = 0; i < oldKeys.length; i++) {
      if (oldValues[i] != 0) {
        int slot = slot(oldKeys[i]);
        keys[slot] = oldKeys[i];
        values[slot] = oldValues[i];
      }
    }
  }
}
