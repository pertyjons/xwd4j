package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

/// A rectangle within an image, measured in pixels from the top left corner.
///
/// @param x leftmost column, at least 0
/// @param y topmost row, at least 0
/// @param size dimensions of the rectangle
public record Region(int x, int y, ImageSize size) {
  /// Requires a size and rejects negative positions.
  public Region {
    requireNonNull(size, "size");
    if (x < 0 || y < 0) {
      throw new IllegalArgumentException("Region starts outside the image at " + x + "," + y);
    }
  }

  /// Creates a region from plain pixel counts.
  ///
  /// @param x leftmost column, at least 0
  /// @param y topmost row, at least 0
  /// @param width number of columns, at least 1
  /// @param height number of rows, at least 1
  /// @return the region
  public static Region of(int x, int y, int width, int height) {
    return new Region(x, y, ImageSize.of(width, height));
  }

  /// Whether the whole region lies within an image of the given size.
  ///
  /// @param image dimensions of the image
  /// @return true if no part of the region is outside
  public boolean isWithin(ImageSize image) {
    return (long) x + size.width().value() <= image.width().value()
        && (long) y + size.height().value() <= image.height().value();
  }

  /// Formats the region as `widthxheight+x+y`, the notation used by X11 programs.
  @Override
  public String toString() {
    return size + "+" + x + "+" + y;
  }
}
