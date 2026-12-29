package io.github.pertyjons.xwd4j.internal;

/// Arithmetic on colours packed as `0xAARRGGBB`, with 8 bits per channel.
public final class Pixels {
  /// The highest level of a channel.
  public static final int MAX_LEVEL = 0xFF;

  /// The number of levels in a channel.
  static final int LEVELS = MAX_LEVEL + 1;

  /// The number of channels, including alpha.
  static final int CHANNELS = 4;

  /// The alpha bits, which are also opaque black.
  static final int ALPHA_MASK = 0xFF000000;

  /// The red, green and blue bits.
  static final int RGB_MASK = 0x00FFFFFF;

  static final int BLACK = ALPHA_MASK;
  static final int WHITE = ALPHA_MASK | RGB_MASK;

  /// Fully transparent black.
  static final int TRANSPARENT = 0;

  private static final int ALPHA_SHIFT = 24;
  private static final int RED_SHIFT = 16;
  private static final int GREEN_SHIFT = 8;

  /// Multiplying a level by this copies it to red, green and blue.
  private static final int GRAY = 0x010101;

  private Pixels() {}

  /// The opacity.
  ///
  /// @param color packed colour
  /// @return from 0 to 255
  public static int alpha(int color) {
    return color >>> ALPHA_SHIFT;
  }

  /// The red channel.
  ///
  /// @param color packed colour
  /// @return from 0 to 255
  public static int red(int color) {
    return color >> RED_SHIFT & MAX_LEVEL;
  }

  /// The green channel.
  ///
  /// @param color packed colour
  /// @return from 0 to 255
  public static int green(int color) {
    return color >> GREEN_SHIFT & MAX_LEVEL;
  }

  /// The blue channel.
  ///
  /// @param color packed colour
  /// @return from 0 to 255
  public static int blue(int color) {
    return color & MAX_LEVEL;
  }

  /// Combines four channels, which must be in range.
  ///
  /// @param alpha from 0 to 255
  /// @param red from 0 to 255
  /// @param green from 0 to 255
  /// @param blue from 0 to 255
  /// @return packed colour
  public static int pack(int alpha, int red, int green, int blue) {
    return alpha << ALPHA_SHIFT | red << RED_SHIFT | green << GREEN_SHIFT | blue;
  }

  /// Whether a colour has full opacity.
  ///
  /// @param color packed colour
  /// @return true if alpha is 255
  public static boolean isOpaque(int color) {
    return alpha(color) == MAX_LEVEL;
  }

  /// Combines three channels to an opaque colour.
  static int opaque(int red, int green, int blue) {
    return pack(MAX_LEVEL, red, green, blue);
  }

  /// Replaces the opacity of a colour.
  static int withAlpha(int color, int alpha) {
    return alpha << ALPHA_SHIFT | color & RGB_MASK;
  }

  /// Red, green and blue at the same level, without alpha.
  static int gray(int level) {
    return level * GRAY;
  }

  /// Scales a value from 0-`max` to 0-255, rounding to nearest.
  static int toLevel(int value, int max) {
    return max == 0 ? 0 : (value * MAX_LEVEL + max / 2) / max;
  }
}
