package io.github.pertyjons.xwd4j;

/// The maximum number of colours in a reduced image.
///
/// @param value number of colours, from 2 to [#MAX]
public record ColorCount(int value) {
  /// The most colours that an indexed image can have, 256.
  public static final int MAX = 256;

  private static final int MIN = 2;

  /// Rejects counts that do not fit an indexed image.
  public ColorCount {
    if (value < MIN || value > MAX) {
      throw new IllegalArgumentException(
          "Colour count must be " + MIN + "-" + MAX + ", got " + value);
    }
  }

  /// Creates a colour count.
  ///
  /// @param value number of colours, from 2 to 256
  /// @return the colour count
  public static ColorCount of(int value) {
    return new ColorCount(value);
  }
}
