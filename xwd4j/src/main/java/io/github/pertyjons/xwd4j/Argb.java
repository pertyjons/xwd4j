package io.github.pertyjons.xwd4j;

import io.github.pertyjons.xwd4j.internal.Pixels;

/// A colour with 8 bits per channel and straight (not premultiplied) alpha.
///
/// @param value the channels packed as `0xAARRGGBB`
public record Argb(int value) {
  /// Opaque black.
  public static final Argb BLACK = new Argb(0xFF000000);

  /// Opaque white.
  public static final Argb WHITE = new Argb(0xFFFFFFFF);

  /// Fully transparent black.
  public static final Argb TRANSPARENT = new Argb(0);

  /// Creates a colour from its channels.
  ///
  /// @param alpha opacity from 0 to 255
  /// @param red red from 0 to 255
  /// @param green green from 0 to 255
  /// @param blue blue from 0 to 255
  /// @return the colour
  public static Argb of(int alpha, int red, int green, int blue) {
    return new Argb(
        Pixels.pack(
            channel("alpha", alpha),
            channel("red", red),
            channel("green", green),
            channel("blue", blue)));
  }

  /// Creates an opaque colour.
  ///
  /// @param red red from 0 to 255
  /// @param green green from 0 to 255
  /// @param blue blue from 0 to 255
  /// @return the colour
  public static Argb rgb(int red, int green, int blue) {
    return of(Pixels.MAX_LEVEL, red, green, blue);
  }

  /// The opacity.
  ///
  /// @return from 0 (transparent) to 255 (opaque)
  public int alpha() {
    return Pixels.alpha(value);
  }

  /// The red channel.
  ///
  /// @return from 0 to 255
  public int red() {
    return Pixels.red(value);
  }

  /// The green channel.
  ///
  /// @return from 0 to 255
  public int green() {
    return Pixels.green(value);
  }

  /// The blue channel.
  ///
  /// @return from 0 to 255
  public int blue() {
    return Pixels.blue(value);
  }

  /// Whether the colour has full opacity.
  ///
  /// @return true if alpha is 255
  public boolean isOpaque() {
    return Pixels.isOpaque(value);
  }

  private static int channel(String name, int value) {
    if (value < 0 || value > Pixels.MAX_LEVEL) {
      throw new IllegalArgumentException(
          name + " must be 0-" + Pixels.MAX_LEVEL + ", got " + value);
    }
    return value;
  }

  /// Formats the colour as `#AARRGGBB`.
  @Override
  public String toString() {
    return "#%08X".formatted(value);
  }
}
