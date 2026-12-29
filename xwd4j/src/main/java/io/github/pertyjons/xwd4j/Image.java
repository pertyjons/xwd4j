package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import io.github.pertyjons.xwd4j.internal.Colors;
import io.github.pertyjons.xwd4j.internal.Pixels;
import io.github.pertyjons.xwd4j.internal.Quantizer;
import io.github.pertyjons.xwd4j.internal.Raster;
import io.github.pertyjons.xwd4j.internal.Resizer;
import java.util.Arrays;
import java.util.Objects;

/// An immutable image with 8 bits per channel and straight alpha.
///
/// Every transformation returns an image and leaves this one unchanged, so calls can be chained in
/// any order. Each step works on the result of the previous one. Resize before reducing colours,
/// because resizing blends pixels and creates new colours.
///
/// {@snippet file="ConvertExample.java" region="chain"}
///
/// Images are safe to share between threads.
public final class Image {
  private final Raster raster;

  private Image(Raster raster) {
    this.raster = raster;
  }

  /// Wraps pixels that nobody else will change.
  static Image wrap(Raster raster) {
    return new Image(raster);
  }

  Raster raster() {
    return raster;
  }

  /// Creates an image from packed pixels.
  ///
  /// @param size image dimensions
  /// @param argb one `0xAARRGGBB` value per pixel, row by row from the top left. It is copied.
  /// @return the image
  /// @throws IllegalArgumentException if the array does not have exactly one value per pixel
  public static Image of(ImageSize size, int[] argb) {
    return new Image(new Raster(requireNonNull(size, "size"), argb.clone()));
  }

  /// The dimensions.
  ///
  /// @return width and height
  public ImageSize size() {
    return raster.size();
  }

  /// The colour of one pixel.
  ///
  /// @param x column, starting at 0 on the left
  /// @param y row, starting at 0 at the top
  /// @return the colour
  /// @throws IndexOutOfBoundsException if the position is outside the image
  public Argb pixel(int x, int y) {
    int width = size().width().value();
    Objects.checkIndex(x, width);
    Objects.checkIndex(y, size().height().value());
    return new Argb(raster.argb()[y * width + x]);
  }

  /// All pixels.
  ///
  /// @return a new array with one `0xAARRGGBB` value per pixel, row by row from the top left
  public int[] toArgbArray() {
    return raster.argb().clone();
  }

  /// Whether every pixel has full opacity.
  ///
  /// @return true if there is no transparency
  public boolean isOpaque() {
    for (int color : raster.argb()) {
      if (!Pixels.isOpaque(color)) {
        return false;
      }
    }
    return true;
  }

  /// Cuts out a part of the image.
  ///
  /// @param region the part to keep
  /// @return the cropped image
  /// @throws IllegalArgumentException if any part of the region is outside the image
  public Image crop(Region region) {
    if (!region.isWithin(size())) {
      throw new IllegalArgumentException("Region " + region + " is outside the image " + size());
    }
    return region.size().equals(size()) ? this : new Image(raster.crop(region));
  }

  /// Resizes to exact dimensions with [Resampling#AUTO]. The proportions may change.
  ///
  /// @param target new dimensions
  /// @return the resized image
  /// @throws IllegalArgumentException if the target is larger than both this image and
  ///     [PixelLimit#DEFAULT]
  public Image resize(ImageSize target) {
    return resize(target, Resampling.AUTO);
  }

  /// Resizes to exact dimensions. The proportions may change.
  ///
  /// @param target new dimensions
  /// @param resampling how to compute new pixels
  /// @return the resized image
  /// @throws IllegalArgumentException if the target is larger than both this image and
  ///     [PixelLimit#DEFAULT]
  public Image resize(ImageSize target, Resampling resampling) {
    requireNonNull(target, "target");
    requireNonNull(resampling, "resampling");
    if (target.equals(size())) {
      return this;
    }
    if (!PixelLimit.DEFAULT.allows(target) && target.pixelCount() > size().pixelCount()) {
      throw new IllegalArgumentException(
          target + " exceeds " + PixelLimit.DEFAULT.value() + " pixels");
    }
    return new Image(Resizer.resize(raster, target, resampling));
  }

  /// Resizes to a width and keeps the proportions.
  ///
  /// @param width new width
  /// @return the resized image
  /// @throws IllegalArgumentException if the result would be too large, see [#resize(ImageSize)]
  public Image resizeToWidth(Width width) {
    return resize(size().withWidth(width));
  }

  /// Resizes to a height and keeps the proportions.
  ///
  /// @param height new height
  /// @return the resized image
  /// @throws IllegalArgumentException if the result would be too large, see [#resize(ImageSize)]
  public Image resizeToHeight(Height height) {
    return resize(size().withHeight(height));
  }

  /// Shrinks the image to fit and keeps the proportions. An image that already fits is unchanged.
  ///
  /// @param bounds maximum dimensions
  /// @return the fitted image
  public Image fitWithin(ImageSize bounds) {
    return resize(size().fitWithin(bounds));
  }

  /// Scales both dimensions with [Resampling#AUTO].
  ///
  /// @param percent scale, where 50 gives half the width and half the height
  /// @return the scaled image
  /// @throws IllegalArgumentException if the result would be too large, see [#resize(ImageSize)]
  public Image scale(Percent percent) {
    return scale(percent, Resampling.AUTO);
  }

  /// Scales both dimensions.
  ///
  /// @param percent scale, where 50 gives half the width and half the height
  /// @param resampling how to compute new pixels
  /// @return the scaled image
  /// @throws IllegalArgumentException if the result would be too large, see [#resize(ImageSize)]
  public Image scale(Percent percent, Resampling resampling) {
    return resize(size().scale(percent), resampling);
  }

  /// Converts to grey using Rec. 709 luminance. Alpha is kept.
  ///
  /// @return the grey image
  public Image grayscale() {
    return new Image(Colors.grayscale(raster));
  }

  /// Reduces the number of colours without dithering.
  ///
  /// @param colors maximum number of colours, where different opacities count as different colours
  /// @return the reduced image, or this image if it already has so few colours
  public Image reduceColors(ColorCount colors) {
    return reduceColors(colors, Dithering.NONE);
  }

  /// Reduces the number of colours, choosing them with median cut.
  ///
  /// @param colors maximum number of colours, where different opacities count as different colours
  /// @param dithering how to handle errors
  /// @return the reduced image, or this image if it already has so few colours
  public Image reduceColors(ColorCount colors, Dithering dithering) {
    requireNonNull(dithering, "dithering");
    var reduced = Quantizer.reduce(raster, colors.value(), dithering);
    return reduced.argb() == raster.argb() ? this : new Image(reduced);
  }

  /// Converts to pure black and white at [Threshold#MIDDLE] without dithering.
  ///
  /// @return the black and white image
  public Image toBitmap() {
    return toBitmap(Threshold.MIDDLE, Dithering.NONE);
  }

  /// Converts to pure black and white. Transparent pixels are placed on white first.
  ///
  /// @param threshold luminance at which a pixel becomes white
  /// @param dithering how to handle errors
  /// @return the black and white image
  public Image toBitmap(Threshold threshold, Dithering dithering) {
    requireNonNull(dithering, "dithering");
    var opaque = flatten(Argb.WHITE).raster;
    return new Image(Colors.bitmap(opaque, threshold.value(), dithering));
  }

  /// Removes transparency by placing a colour behind the image.
  ///
  /// @param background opaque colour
  /// @return the opaque image, or this image if it is already opaque
  /// @throws IllegalArgumentException if the background is not opaque
  public Image flatten(Argb background) {
    if (!background.isOpaque()) {
      throw new IllegalArgumentException("Background must be opaque, got " + background);
    }
    return isOpaque() ? this : new Image(Colors.flatten(raster, background.value()));
  }

  /// Compares dimensions and all pixels.
  @Override
  public boolean equals(Object other) {
    return other instanceof Image image
        && size().equals(image.size())
        && Arrays.equals(raster.argb(), image.raster.argb());
  }

  /// A hash of the dimensions and all pixels.
  @Override
  public int hashCode() {
    return 31 * size().hashCode() + Arrays.hashCode(raster.argb());
  }

  /// Describes the image without its pixels.
  @Override
  public String toString() {
    return "Image[" + size() + "]";
  }
}
