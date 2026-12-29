package io.github.pertyjons.xwd4j.internal;

/// The ranges of the unsigned types in the X11 protocol.
public final class Unsigned {
  /// The highest value in 16 bits.
  public static final int MAX_CARD16 = 0xFFFF;

  /// The highest value in 32 bits.
  public static final long MAX_CARD32 = 0xFFFF_FFFFL;

  private Unsigned() {}

  /// Whether a value fits in 32 bits.
  ///
  /// @param value the value to check
  /// @return true if it is from 0 to [#MAX_CARD32]
  public static boolean isCard32(long value) {
    return value >= 0 && value <= MAX_CARD32;
  }
}
