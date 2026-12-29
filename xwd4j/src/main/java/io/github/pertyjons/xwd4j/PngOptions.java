package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

/// Immutable settings for writing PNG files. Start from [#DEFAULT] and change what you need:
///
/// {@snippet file="ConvertExample.java" region="options"}
public final class PngOptions {
  /// Default compression.
  public static final PngOptions DEFAULT = new PngOptions(CompressionLevel.DEFAULT);

  private final CompressionLevel compression;

  private PngOptions(CompressionLevel compression) {
    this.compression = requireNonNull(compression, "compression");
  }

  /// Changes the compression level.
  ///
  /// @param compression zlib compression level
  /// @return changed settings
  public PngOptions withCompression(CompressionLevel compression) {
    return new PngOptions(compression);
  }

  /// The compression level.
  ///
  /// @return zlib compression level
  public CompressionLevel compression() {
    return compression;
  }

  /// Compares all settings.
  @Override
  public boolean equals(Object other) {
    return other instanceof PngOptions options && compression.equals(options.compression);
  }

  /// A hash of all settings.
  @Override
  public int hashCode() {
    return compression.hashCode();
  }

  /// Lists all settings.
  @Override
  public String toString() {
    return "PngOptions[" + compression + "]";
  }
}
