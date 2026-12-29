package io.github.pertyjons.xwd4j;

import io.github.pertyjons.xwd4j.internal.Unsigned;

/// The window's place on the screen. This is information only and does not affect the image.
///
/// @param width window width as an unsigned 32-bit value
/// @param height window height as an unsigned 32-bit value
/// @param x left edge, negative if outside the screen
/// @param y top edge, negative if outside the screen
/// @param borderWidth border width as an unsigned 32-bit value
public record WindowGeometry(long width, long height, int x, int y, long borderWidth) {
  /// Rejects values that do not fit the file format.
  public WindowGeometry {
    if (!Unsigned.isCard32(width)
        || !Unsigned.isCard32(height)
        || !Unsigned.isCard32(borderWidth)) {
      throw new IllegalArgumentException("Window dimensions must be unsigned 32-bit values");
    }
  }
}
