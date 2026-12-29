package io.github.pertyjons.xwd4j.internal;

/// The PNG row filters. The ordinal is the value stored in the file.
enum PngFilter {
  NONE("Stores each byte as it is"),
  SUB("Stores the difference from the pixel to the left"),
  UP("Stores the difference from the pixel above"),
  AVERAGE("Stores the difference from the mean of the pixels to the left and above"),
  PAETH("Stores the difference from whichever neighbour best fits a linear prediction");

  private static final PngFilter[] VALUES = values();

  private final String description;

  PngFilter(String description) {
    this.description = description;
  }

  String description() {
    return description;
  }

  static int count() {
    return VALUES.length;
  }

  static PngFilter of(int index) {
    return VALUES[index];
  }

  /// Filters `row` into `out`, which starts with the filter type. Both rows hold plain bytes.
  void apply(byte[] row, byte[] previous, int distance, byte[] out) {
    out[0] = (byte) ordinal();
    for (int i = 0; i < row.length; i++) {
      int left = i < distance ? 0 : Byte.toUnsignedInt(row[i - distance]);
      int up = Byte.toUnsignedInt(previous[i]);
      int upLeft = i < distance ? 0 : Byte.toUnsignedInt(previous[i - distance]);
      out[i + 1] = (byte) (row[i] - predict(left, up, upLeft));
    }
  }

  /// Reverses the filter in place.
  void undo(byte[] row, byte[] previous, int distance) {
    if (this == NONE) {
      return;
    }
    for (int i = 0; i < row.length; i++) {
      int left = i < distance ? 0 : Byte.toUnsignedInt(row[i - distance]);
      int up = Byte.toUnsignedInt(previous[i]);
      int upLeft = i < distance ? 0 : Byte.toUnsignedInt(previous[i - distance]);
      row[i] += (byte) predict(left, up, upLeft);
    }
  }

  private int predict(int left, int up, int upLeft) {
    return switch (this) {
      case NONE -> 0;
      case SUB -> left;
      case UP -> up;
      case AVERAGE -> left + up >> 1;
      case PAETH -> {
        int toLeft = Math.abs(up - upLeft);
        int toUp = Math.abs(left - upLeft);
        int toUpLeft = Math.abs(left + up - 2 * upLeft);
        if (toLeft <= toUp && toLeft <= toUpLeft) {
          yield left;
        }
        yield toUp <= toUpLeft ? up : upLeft;
      }
    };
  }
}
