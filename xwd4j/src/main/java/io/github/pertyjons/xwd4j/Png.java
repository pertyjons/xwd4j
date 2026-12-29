package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import io.github.pertyjons.xwd4j.internal.PngDecoder;
import io.github.pertyjons.xwd4j.internal.PngEncoder;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/// Reads and writes PNG files.
///
/// The reader handles all colour types, bit depths and interlacing, and reduces 16-bit channels to
/// 8 bits. It ignores metadata such as gamma and colour profiles. The writer stores pixels exactly
/// and chooses a compact colour type by itself, so an image with few colours normally gives a
/// smaller file.
public final class Png {
  private Png() {}

  /// Reads a file of at most [PixelLimit#DEFAULT].
  ///
  /// @param file the file to read
  /// @return the image
  /// @throws ImageFormatException if the file is not a valid PNG
  /// @throws IOException if reading fails
  public static Image read(Path file) throws IOException {
    return read(file, PixelLimit.DEFAULT);
  }

  /// Reads a file.
  ///
  /// @param file the file to read
  /// @param limit largest accepted image
  /// @return the image
  /// @throws ImageFormatException if the file is not a valid PNG
  /// @throws IOException if reading fails
  public static Image read(Path file, PixelLimit limit) throws IOException {
    requireNonNull(limit, "limit");
    try (var in = new BufferedInputStream(Files.newInputStream(file))) {
      return read(in, limit);
    }
  }

  /// Reads an image of at most [PixelLimit#DEFAULT] from a stream.
  ///
  /// @param in the stream. It stays open, positioned just after the image.
  /// @return the image
  /// @throws ImageFormatException if the data is not a valid PNG
  /// @throws IOException if reading fails
  public static Image read(InputStream in) throws IOException {
    return read(in, PixelLimit.DEFAULT);
  }

  /// Reads an image from a stream.
  ///
  /// @param in the stream. It stays open, positioned just after the image.
  /// @param limit largest accepted image
  /// @return the image
  /// @throws ImageFormatException if the data is not a valid PNG
  /// @throws IOException if reading fails
  public static Image read(InputStream in, PixelLimit limit) throws IOException {
    requireNonNull(in, "in");
    requireNonNull(limit, "limit");
    return Image.wrap(PngDecoder.decode(in, limit));
  }

  /// Writes a file with default options, replacing any existing file.
  ///
  /// @param image the image to write
  /// @param file the file to write
  /// @throws IOException if writing fails
  public static void write(Image image, Path file) throws IOException {
    write(image, file, PngOptions.DEFAULT);
  }

  /// Writes a file, replacing any existing file.
  ///
  /// @param image the image to write
  /// @param file the file to write
  /// @param options settings
  /// @throws IOException if writing fails
  public static void write(Image image, Path file, PngOptions options) throws IOException {
    requireNonNull(image, "image");
    requireNonNull(options, "options");
    try (var out = Files.newOutputStream(file)) {
      write(image, out, options);
    }
  }

  /// Writes to a stream with default options.
  ///
  /// @param image the image to write
  /// @param out the stream, which stays open
  /// @throws IOException if writing fails
  public static void write(Image image, OutputStream out) throws IOException {
    write(image, out, PngOptions.DEFAULT);
  }

  /// Writes to a stream.
  ///
  /// @param image the image to write
  /// @param out the stream, which stays open
  /// @param options settings
  /// @throws IOException if writing fails
  public static void write(Image image, OutputStream out, PngOptions options) throws IOException {
    requireNonNull(out, "out");
    PngEncoder.encode(image.raster(), options.compression().value(), out);
  }
}
