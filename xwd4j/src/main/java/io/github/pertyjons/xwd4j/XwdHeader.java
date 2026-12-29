package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import io.github.pertyjons.xwd4j.internal.Unsigned;
import java.nio.ByteOrder;

/// The header of an XWD version 7 file. The names follow `XWDFile.h`.
///
/// @param pixmapFormat pixel layout
/// @param depth significant bits per pixel, from 1 to 32
/// @param size image dimensions
/// @param xOffset pixels to skip at the start of each row in bit-based layouts
/// @param byteOrder byte order of the image data
/// @param bitmapUnit bits per unit in bit-based layouts: 8, 16 or 32
/// @param bitmapBitOrder order of the bits in a unit, where big-endian is most significant first
/// @param bitmapPad bits that each row is padded to
/// @param bitsPerPixel stored bits per pixel in [PixmapFormat#Z_PIXMAP]
/// @param bytesPerLine bytes from one row to the next
/// @param visualClass how pixel values become colours
/// @param redMask red bits in each pixel
/// @param greenMask green bits in each pixel
/// @param blueMask blue bits in each pixel
/// @param bitsPerRgb unsigned `bits_per_rgb` value, for information only
/// @param colormapEntries unsigned `colormap_entries` value, for information only
/// @param window the window's place on the screen
public record XwdHeader(
    PixmapFormat pixmapFormat,
    int depth,
    ImageSize size,
    int xOffset,
    ByteOrder byteOrder,
    int bitmapUnit,
    ByteOrder bitmapBitOrder,
    int bitmapPad,
    int bitsPerPixel,
    int bytesPerLine,
    VisualClass visualClass,
    ChannelMask redMask,
    ChannelMask greenMask,
    ChannelMask blueMask,
    long bitsPerRgb,
    long colormapEntries,
    WindowGeometry window) {

  private static final int MAX_DEPTH = 32;

  /// Rejects headers whose values contradict each other.
  public XwdHeader {
    requireNonNull(pixmapFormat, "pixmapFormat");
    requireNonNull(size, "size");
    requireNonNull(byteOrder, "byteOrder");
    requireNonNull(bitmapBitOrder, "bitmapBitOrder");
    requireNonNull(visualClass, "visualClass");
    requireNonNull(redMask, "redMask");
    requireNonNull(greenMask, "greenMask");
    requireNonNull(blueMask, "blueMask");
    requireNonNull(window, "window");
    require(depth >= 1 && depth <= MAX_DEPTH, "Depth must be 1-" + MAX_DEPTH + ", got ", depth);
    if (!Unsigned.isCard32(bitsPerRgb) || !Unsigned.isCard32(colormapEntries)) {
      throw new IllegalArgumentException(
          "bitsPerRgb and colormapEntries must be unsigned 32-bit values");
    }
    require(xOffset >= 0, "Negative x offset: ", xOffset);
    long width = size.width().value();
    long minimum;
    if (pixmapFormat == PixmapFormat.Z_PIXMAP && bitsPerPixel != 1) {
      require(
          switch (bitsPerPixel) {
            case 2, 4, 8, 16, 24, 32 -> true;
            default -> false;
          },
          "Unsupported bits per pixel: ",
          bitsPerPixel);
      require(depth <= bitsPerPixel, "Depth exceeds bits per pixel: ", depth);
      minimum = Math.ceilDiv(width * bitsPerPixel, Byte.SIZE);
    } else {
      require(
          pixmapFormat == PixmapFormat.XY_PIXMAP || depth == 1,
          "Single-bit layout must have depth 1, got ",
          depth);
      require(
          bitmapUnit == 8 || bitmapUnit == 16 || bitmapUnit == 32,
          "Bitmap unit must be 8, 16 or 32, got ",
          bitmapUnit);
      require(width + xOffset <= Integer.MAX_VALUE, "Too large x offset: ", xOffset);
      minimum = Math.ceilDiv(width + xOffset, bitmapUnit) * (bitmapUnit / Byte.SIZE);
    }
    require(bytesPerLine >= minimum, "Too few bytes per line: ", bytesPerLine);
  }

  /// The number of bytes of image data that follow the colour map.
  ///
  /// @return the size of all rows in all planes
  public long imageDataLength() {
    long plane = (long) bytesPerLine * size.height().value();
    return pixmapFormat == PixmapFormat.XY_PIXMAP ? plane * depth : plane;
  }

  private static void require(boolean condition, String message, int value) {
    if (!condition) {
      throw new IllegalArgumentException(message + value);
    }
  }
}
