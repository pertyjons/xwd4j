package io.github.pertyjons.xwd4j;

/// Why a file could not be read. See [ImageFormatException#error()].
public enum FormatError {
  /// The data is not in the expected file format.
  NOT_RECOGNIZED("The data is not in the expected file format"),
  /// The text is not valid Base64. Only [PngBase64] gives this error.
  INVALID_BASE64("The text is not valid Base64"),
  /// The format is right but the version is not supported, such as an X10 window dump.
  UNSUPPORTED_VERSION("The format is right but this version of it is not supported"),
  /// The file is valid but uses a feature this library does not support.
  UNSUPPORTED_FEATURE("The file uses a feature that is not supported"),
  /// The header has impossible or contradictory values.
  INVALID_HEADER("The header has impossible or contradictory values"),
  /// The colour map or palette is missing, invalid or lacks a colour that a pixel uses.
  INVALID_COLORMAP("The colour map or palette is missing, invalid or lacks a colour that is used"),
  /// A PNG chunk is malformed, duplicated, missing or in the wrong place.
  INVALID_CHUNK("A PNG chunk is malformed, duplicated, missing or in the wrong place"),
  /// A PNG chunk does not match its checksum.
  CRC_MISMATCH("A PNG chunk does not match its checksum"),
  /// The compressed image data is damaged.
  CORRUPT_DATA("The compressed image data is damaged"),
  /// The file ends too early.
  TRUNCATED("The file ends too early"),
  /// The image is larger than the [PixelLimit] or the largest supported width or height.
  TOO_LARGE("The image is larger than allowed");

  private final String description;

  FormatError(String description) {
    this.description = description;
  }

  /// Explains the error in one sentence.
  ///
  /// @return an English description
  public String description() {
    return description;
  }
}
