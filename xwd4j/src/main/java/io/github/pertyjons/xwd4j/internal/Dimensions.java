package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.Height;
import io.github.pertyjons.xwd4j.ImageFormatException;
import io.github.pertyjons.xwd4j.ImageSize;
import io.github.pertyjons.xwd4j.PixelLimit;
import io.github.pertyjons.xwd4j.Width;

/// Checks dimensions declared by a file before anything is allocated for them.
final class Dimensions {
  private Dimensions() {}

  static ImageSize check(long width, long height, PixelLimit limit) throws ImageFormatException {
    if (width < 1 || height < 1) {
      throw new ImageFormatException(
          FormatError.INVALID_HEADER, "Dimensions must be positive, got " + width + "x" + height);
    }
    if (width > Width.MAX || height > Height.MAX || width * height > limit.value()) {
      throw new ImageFormatException(
          FormatError.TOO_LARGE,
          "%dx%d exceeds %d pixels or %d per side"
              .formatted(width, height, limit.value(), Width.MAX));
    }
    return ImageSize.of((int) width, (int) height);
  }
}
