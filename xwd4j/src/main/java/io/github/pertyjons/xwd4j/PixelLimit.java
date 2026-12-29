package io.github.pertyjons.xwd4j;

/// The largest image that a reader accepts. It protects against files that declare huge dimensions.
/// Each side is also limited to [Width#MAX] and [Height#MAX]. For XWD files, the limit also covers
/// the image data, with room for ordinary padding and bit planes.
///
/// @param value maximum number of pixels, from 1 to [#MAX]
public record PixelLimit(int value) {
  /// The highest limit, 100 megapixels. Such an image takes about 400 MB of memory.
  public static final int MAX = 100_000_000;

  /// 50 megapixels, enough for an 8K screen or six 4K screens.
  public static final PixelLimit DEFAULT = new PixelLimit(50_000_000);

  /// Rejects limits outside the supported range.
  public PixelLimit {
    if (value < 1 || value > MAX) {
      throw new IllegalArgumentException("Pixel limit must be 1-" + MAX + ", got " + value);
    }
  }

  /// Whether an image of this size is accepted.
  ///
  /// @param size the size to check
  /// @return true if the size is within the limit
  public boolean allows(ImageSize size) {
    return size.pixelCount() <= value;
  }
}
