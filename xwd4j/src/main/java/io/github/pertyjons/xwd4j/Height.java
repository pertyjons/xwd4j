package io.github.pertyjons.xwd4j;

/// An image height in pixels.
///
/// @param value number of pixels, from 1 to [#MAX]
public record Height(int value) {
  /// The largest height, 16384. It is the same as the largest width.
  public static final int MAX = 16_384;

  /// Rejects heights outside the supported range.
  public Height {
    if (value < 1 || value > MAX) {
      throw new IllegalArgumentException("Height must be 1-" + MAX + ", got " + value);
    }
  }
}
