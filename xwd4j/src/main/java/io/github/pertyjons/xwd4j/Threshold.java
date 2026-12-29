package io.github.pertyjons.xwd4j;

import io.github.pertyjons.xwd4j.internal.Pixels;

/// The luminance at which a pixel becomes white in a black and white image.
///
/// @param value luminance from 0 to 255. Pixels at or above it become white.
public record Threshold(int value) {
  /// The middle of the range, 128.
  public static final Threshold MIDDLE = new Threshold(128);

  /// Rejects values outside the luminance range.
  public Threshold {
    if (value < 0 || value > Pixels.MAX_LEVEL) {
      throw new IllegalArgumentException(
          "Threshold must be 0-" + Pixels.MAX_LEVEL + ", got " + value);
    }
  }

  /// Creates a threshold.
  ///
  /// @param value luminance from 0 to 255
  /// @return the threshold
  public static Threshold of(int value) {
    return new Threshold(value);
  }
}
