package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ImageSize;
import io.github.pertyjons.xwd4j.Region;

/// Pixels shared between the internal codecs without copying. Treat the array as read-only.
///
/// @param size image dimensions
/// @param argb one packed `0xAARRGGBB` value per pixel, row by row
public record Raster(ImageSize size, int[] argb) {
  /// Requires exactly one value per pixel.
  public Raster {
    if (argb.length != size.pixelCount()) {
      throw new IllegalArgumentException(
          "Expected " + size.pixelCount() + " pixels for " + size + ", got " + argb.length);
    }
  }

  /// Copies a rectangle.
  ///
  /// @param region the part to keep, which must lie within the image
  /// @return the copied pixels
  public Raster crop(Region region) {
    int columns = region.size().width().value();
    int rows = region.size().height().value();
    int[] out = new int[Math.toIntExact(region.size().pixelCount())];
    for (int y = 0; y < rows; y++) {
      int from = (region.y() + y) * width() + region.x();
      System.arraycopy(argb, from, out, y * columns, columns);
    }
    return new Raster(region.size(), out);
  }

  /// Swaps rows and columns.
  Raster transpose() {
    int width = width();
    int height = height();
    int[] out = new int[argb.length];
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        out[x * height + y] = argb[y * width + x];
      }
    }
    return new Raster(ImageSize.of(height, width), out);
  }

  int width() {
    return size.width().value();
  }

  int height() {
    return size.height().value();
  }
}
