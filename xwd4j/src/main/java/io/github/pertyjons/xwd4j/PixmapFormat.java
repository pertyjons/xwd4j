package io.github.pertyjons.xwd4j;

import java.util.Arrays;
import java.util.Optional;

/// How an XWD file lays out its pixels.
public enum PixmapFormat {
  /// One bit per pixel.
  XY_BITMAP(0, "One bit per pixel"),
  /// One bit plane at a time, most significant plane first.
  XY_PIXMAP(1, "One bit plane at a time, most significant plane first"),
  /// Whole pixels one after another. This is what `xwd` writes by default.
  Z_PIXMAP(2, "Whole pixels one after another, which is what xwd writes by default");

  private final int code;
  private final String description;

  PixmapFormat(int code, String description) {
    this.code = code;
    this.description = description;
  }

  /// The value used in the file.
  ///
  /// @return the X11 constant
  public int code() {
    return code;
  }

  /// Explains the format in one sentence.
  ///
  /// @return an English description
  public String description() {
    return description;
  }

  /// Finds a format by its value in the file.
  ///
  /// @param code the X11 constant
  /// @return the format, or empty if the value is unknown
  public static Optional<PixmapFormat> fromCode(int code) {
    return Arrays.stream(values()).filter(format -> format.code == code).findFirst();
  }
}
