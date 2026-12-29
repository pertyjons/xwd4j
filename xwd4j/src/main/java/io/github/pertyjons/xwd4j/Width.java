package io.github.pertyjons.xwd4j;

/// An image width in pixels.
///
/// @param value number of pixels, from 1 to [#MAX]
public record Width(int value) {
  /// The largest width, 16384. Four 4K screens side by side are 15360 pixels wide.
  public static final int MAX = 16_384;

  /// Rejects widths outside the supported range.
  public Width {
    if (value < 1 || value > MAX) {
      throw new IllegalArgumentException("Width must be 1-" + MAX + ", got " + value);
    }
  }
}
