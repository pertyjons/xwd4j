package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import io.github.pertyjons.xwd4j.internal.XwdEncoder;
import io.github.pertyjons.xwd4j.internal.XwdFile;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/// Reads and writes XWD version 7 files, the X11 window dumps created by `xwd`.
///
/// The reader handles all pixel layouts, byte orders and visual classes, and reduces channels with
/// more than 8 bits to 8 bits. The writer uses 24-bit true colour.
public final class Xwd {
  private Xwd() {}

  /// Reads the image in a file of at most [PixelLimit#DEFAULT].
  ///
  /// @param file the file to read
  /// @return an opaque image
  /// @throws ImageFormatException if the file is not a valid XWD file
  /// @throws IOException if reading fails
  public static Image read(Path file) throws IOException {
    return readDump(file, PixelLimit.DEFAULT).toImage();
  }

  /// Reads the image in a file.
  ///
  /// @param file the file to read
  /// @param limit largest accepted image
  /// @return an opaque image
  /// @throws ImageFormatException if the file is not a valid XWD file
  /// @throws IOException if reading fails
  public static Image read(Path file, PixelLimit limit) throws IOException {
    return readDump(file, limit).toImage();
  }

  /// Reads an image of at most [PixelLimit#DEFAULT] from a stream, such as the output of `xwd`.
  ///
  /// @param in the stream. It stays open, positioned just after the image.
  /// @return an opaque image
  /// @throws ImageFormatException if the data is not a valid XWD file
  /// @throws IOException if reading fails
  public static Image read(InputStream in) throws IOException {
    return readDump(in, PixelLimit.DEFAULT).toImage();
  }

  /// Reads an image from a stream, such as the output of `xwd`.
  ///
  /// @param in the stream. It stays open, positioned just after the image.
  /// @param limit largest accepted image
  /// @return an opaque image
  /// @throws ImageFormatException if the data is not a valid XWD file
  /// @throws IOException if reading fails
  public static Image read(InputStream in, PixelLimit limit) throws IOException {
    return readDump(in, limit).toImage();
  }

  /// Reads a file of at most [PixelLimit#DEFAULT] together with its metadata.
  ///
  /// @param file the file to read
  /// @return the complete dump
  /// @throws ImageFormatException if the file is not a valid XWD file
  /// @throws IOException if reading fails
  public static XwdDump readDump(Path file) throws IOException {
    return readDump(file, PixelLimit.DEFAULT);
  }

  /// Reads a file together with its metadata.
  ///
  /// @param file the file to read
  /// @param limit largest accepted image
  /// @return the complete dump
  /// @throws ImageFormatException if the file is not a valid XWD file
  /// @throws IOException if reading fails
  public static XwdDump readDump(Path file, PixelLimit limit) throws IOException {
    requireNonNull(limit, "limit");
    try (var in = new BufferedInputStream(Files.newInputStream(file))) {
      return readDump(in, limit);
    }
  }

  /// Reads an image of at most [PixelLimit#DEFAULT] together with its metadata from a stream.
  ///
  /// @param in the stream. It stays open, positioned just after the image.
  /// @return the complete dump
  /// @throws ImageFormatException if the data is not a valid XWD file
  /// @throws IOException if reading fails
  public static XwdDump readDump(InputStream in) throws IOException {
    return readDump(in, PixelLimit.DEFAULT);
  }

  /// Reads an image together with its metadata from a stream.
  ///
  /// @param in the stream. It stays open, positioned just after the image.
  /// @param limit largest accepted image
  /// @return the complete dump
  /// @throws ImageFormatException if the data is not a valid XWD file
  /// @throws IOException if reading fails
  public static XwdDump readDump(InputStream in, PixelLimit limit) throws IOException {
    requireNonNull(in, "in");
    requireNonNull(limit, "limit");
    return new XwdDump(XwdFile.read(in, limit));
  }

  /// Writes a file with default options, replacing any existing file.
  ///
  /// @param image the image to write
  /// @param file the file to write
  /// @throws IOException if writing fails
  public static void write(Image image, Path file) throws IOException {
    write(image, file, XwdOptions.DEFAULT);
  }

  /// Writes a file, replacing any existing file.
  ///
  /// @param image the image to write
  /// @param file the file to write
  /// @param options settings
  /// @throws IOException if writing fails
  public static void write(Image image, Path file, XwdOptions options) throws IOException {
    requireNonNull(image, "image");
    requireNonNull(options, "options");
    try (var out = new BufferedOutputStream(Files.newOutputStream(file))) {
      write(image, out, options);
    }
  }

  /// Writes to a stream with default options.
  ///
  /// @param image the image to write
  /// @param out the stream, which stays open
  /// @throws IOException if writing fails
  public static void write(Image image, OutputStream out) throws IOException {
    write(image, out, XwdOptions.DEFAULT);
  }

  /// Writes to a stream.
  ///
  /// @param image the image to write
  /// @param out the stream, which stays open
  /// @param options settings
  /// @throws IOException if writing fails
  public static void write(Image image, OutputStream out, XwdOptions options) throws IOException {
    requireNonNull(out, "out");
    XwdEncoder.encode(image.flatten(options.background()).raster(), options.windowName(), out);
  }

  /// Writes a dump exactly as it was read, replacing any existing file.
  ///
  /// @param dump the dump to write
  /// @param file the file to write
  /// @throws IOException if writing fails
  public static void write(XwdDump dump, Path file) throws IOException {
    requireNonNull(dump, "dump");
    try (var out = Files.newOutputStream(file)) {
      write(dump, out);
    }
  }

  /// Writes a dump exactly as it was read.
  ///
  /// @param dump the dump to write
  /// @param out the stream, which stays open
  /// @throws IOException if writing fails
  public static void write(XwdDump dump, OutputStream out) throws IOException {
    dump.file().write(requireNonNull(out, "out"));
  }
}
