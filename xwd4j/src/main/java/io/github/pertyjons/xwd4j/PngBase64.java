package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/// Converts images to and from PNG files stored as Base64 text, for use in formats such as JSON,
/// HTML and CSS.
///
/// {@snippet file="ConvertExample.java" region="base64"}
///
/// The text uses the standard Base64 alphabet, not the URL-safe one.
public final class PngBase64 {
  private static final String DATA_URI_PREFIX = "data:image/png;base64,";

  private PngBase64() {}

  /// Encodes an image as a PNG file in Base64 with default options.
  ///
  /// @param image the image to encode
  /// @return padded Base64 text on a single line
  public static String encode(Image image) {
    return encode(image, PngOptions.DEFAULT);
  }

  /// Encodes an image as a PNG file in Base64.
  ///
  /// @param image the image to encode
  /// @param options settings
  /// @return padded Base64 text on a single line
  public static String encode(Image image, PngOptions options) {
    requireNonNull(image, "image");
    requireNonNull(options, "options");
    var text = new ByteArrayOutputStream();
    // Closing the encoder writes the last characters and the padding.
    try (var encoder = Base64.getEncoder().wrap(text)) {
      Png.write(image, encoder, options);
    } catch (IOException e) {
      throw new UncheckedIOException("Writing to memory failed", e);
    }
    return text.toString(StandardCharsets.US_ASCII);
  }

  /// Encodes an image as a `data:image/png;base64,` URI with default options. Use it as an image
  /// address in HTML or inside `url()` in CSS.
  ///
  /// @param image the image to encode
  /// @return the URI on a single line, without characters that need escaping in HTML or CSS
  public static String toDataUri(Image image) {
    return toDataUri(image, PngOptions.DEFAULT);
  }

  /// Encodes an image as a `data:image/png;base64,` URI. Use it as an image address in HTML or
  /// inside `url()` in CSS.
  ///
  /// @param image the image to encode
  /// @param options settings
  /// @return the URI on a single line, without characters that need escaping in HTML or CSS
  public static String toDataUri(Image image, PngOptions options) {
    return DATA_URI_PREFIX + encode(image, options);
  }

  /// Decodes a PNG file of at most [PixelLimit#DEFAULT] from Base64.
  ///
  /// @param base64 the text. White space, such as line breaks, is ignored and padding is optional.
  /// @return the image
  /// @throws ImageFormatException if the text is not valid Base64 or does not contain a valid PNG
  public static Image decode(String base64) throws ImageFormatException {
    return decode(base64, PixelLimit.DEFAULT);
  }

  /// Decodes a PNG file from Base64.
  ///
  /// @param base64 the text. White space, such as line breaks, is ignored and padding is optional.
  /// @param limit largest accepted image
  /// @return the image
  /// @throws ImageFormatException if the text is not valid Base64 or does not contain a valid PNG
  public static Image decode(String base64, PixelLimit limit) throws ImageFormatException {
    requireNonNull(base64, "base64");
    requireNonNull(limit, "limit");
    byte[] png;
    try {
      png = Base64.getDecoder().decode(base64.replaceAll("\\s+", ""));
    } catch (IllegalArgumentException e) {
      throw new ImageFormatException(FormatError.INVALID_BASE64, String.valueOf(e.getMessage()), e);
    }
    try {
      return Png.read(new ByteArrayInputStream(png), limit);
    } catch (ImageFormatException e) {
      throw e;
    } catch (IOException e) {
      throw new UncheckedIOException("Reading from memory failed", e);
    }
  }
}
