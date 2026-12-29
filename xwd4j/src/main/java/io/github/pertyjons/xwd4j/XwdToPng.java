package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.function.UnaryOperator;

/// Converts XWD screenshots to PNG in one step.
///
/// {@snippet file="ConvertExample.java" region="convert"}
///
/// The input is read and transformed completely before the output is created. An invalid screenshot
/// therefore never replaces an existing PNG file.
public final class XwdToPng {
  private XwdToPng() {}

  /// Converts a file.
  ///
  /// @param xwd the XWD file to read
  /// @param png the PNG file to write, replacing any existing file
  /// @throws ImageFormatException if the input is not a valid XWD file
  /// @throws IOException if reading or writing fails
  public static void convert(Path xwd, Path png) throws IOException {
    convert(xwd, png, UnaryOperator.identity());
  }

  /// Transforms and converts a file.
  ///
  /// @param xwd the XWD file to read
  /// @param png the PNG file to write, replacing any existing file
  /// @param transformation applied to the image before it is written
  /// @throws ImageFormatException if the input is not a valid XWD file
  /// @throws IOException if reading or writing fails
  public static void convert(Path xwd, Path png, UnaryOperator<Image> transformation)
      throws IOException {
    requireNonNull(png, "png");
    requireNonNull(transformation, "transformation");
    Png.write(transformation.apply(Xwd.read(xwd)), png);
  }

  /// Converts from one stream to another.
  ///
  /// @param xwd the stream to read, which stays open
  /// @param png the stream to write, which stays open
  /// @throws ImageFormatException if the input is not a valid XWD file
  /// @throws IOException if reading or writing fails
  public static void convert(InputStream xwd, OutputStream png) throws IOException {
    convert(xwd, png, UnaryOperator.identity());
  }

  /// Transforms and converts from one stream to another.
  ///
  /// @param xwd the stream to read, which stays open
  /// @param png the stream to write, which stays open
  /// @param transformation applied to the image before it is written
  /// @throws ImageFormatException if the input is not a valid XWD file
  /// @throws IOException if reading or writing fails
  public static void convert(
      InputStream xwd, OutputStream png, UnaryOperator<Image> transformation) throws IOException {
    requireNonNull(png, "png");
    requireNonNull(transformation, "transformation");
    Png.write(transformation.apply(Xwd.read(xwd)), png);
  }
}
