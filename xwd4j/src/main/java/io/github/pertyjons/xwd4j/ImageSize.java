package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

/// The dimensions of an image.
///
/// @param width number of columns
/// @param height number of rows
public record ImageSize(Width width, Height height) {
  /// Requires both dimensions.
  public ImageSize {
    requireNonNull(width, "width");
    requireNonNull(height, "height");
  }

  /// Creates a size from plain pixel counts.
  ///
  /// @param width number of columns, at least 1
  /// @param height number of rows, at least 1
  /// @return the size
  public static ImageSize of(int width, int height) {
    return new ImageSize(new Width(width), new Height(height));
  }

  /// The total number of pixels.
  ///
  /// @return width times height, which always fits in a `long`
  public long pixelCount() {
    return (long) width.value() * height.value();
  }

  /// Scales both dimensions, rounding to the nearest pixel and never going below 1.
  ///
  /// @param percent scale, where 100 keeps the size
  /// @return the scaled size
  /// @throws IllegalArgumentException if a dimension exceeds [Width#MAX] or [Height#MAX]
  public ImageSize scale(Percent percent) {
    return of(scaled(width.value(), percent), scaled(height.value(), percent));
  }

  /// The size with the given width and the same proportions.
  ///
  /// @param target the new width
  /// @return the proportional size
  /// @throws IllegalArgumentException if the height exceeds [Height#MAX]
  public ImageSize withWidth(Width target) {
    int other = proportional(height.value(), target.value(), width.value());
    return new ImageSize(target, new Height(other));
  }

  /// The size with the given height and the same proportions.
  ///
  /// @param target the new height
  /// @return the proportional size
  /// @throws IllegalArgumentException if the width exceeds [Width#MAX]
  public ImageSize withHeight(Height target) {
    int other = proportional(width.value(), target.value(), height.value());
    return new ImageSize(new Width(other), target);
  }

  /// The largest size with the same proportions that fits in `bounds`. It never enlarges, so a size
  /// that already fits is returned unchanged.
  ///
  /// @param bounds the maximum dimensions
  /// @return the fitted size
  public ImageSize fitWithin(ImageSize bounds) {
    if (width.value() <= bounds.width.value() && height.value() <= bounds.height.value()) {
      return this;
    }
    // Compare the proportions exactly with cross-multiplication, then derive the other side.
    long byWidth = (long) bounds.width.value() * height.value();
    long byHeight = (long) bounds.height.value() * width.value();
    return byWidth <= byHeight ? withWidth(bounds.width) : withHeight(bounds.height);
  }

  /// Saturates instead of overflowing, so that the newtypes reject what is too large.
  private static int scaled(int pixels, Percent percent) {
    return Math.clamp(Math.round(pixels * percent.value() / 100), 1, Integer.MAX_VALUE);
  }

  /// Computes `pixels * target / original` exactly, rounding halves up.
  private static int proportional(int pixels, int target, int original) {
    return Math.clamp(((long) pixels * target + original / 2) / original, 1, Integer.MAX_VALUE);
  }

  /// Formats the size as `widthxheight`.
  @Override
  public String toString() {
    return width.value() + "x" + height.value();
  }
}
