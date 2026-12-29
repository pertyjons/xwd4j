package io.github.pertyjons.xwd4j.internal;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/// The colour types in the PNG specification.
enum PngColorType {
  GRAY(0, "grey", 1, 1, 2, 4, 8, 16),
  RGB(2, "red, green and blue", 3, 8, 16),
  INDEXED(3, "palette index", 1, 1, 2, 4, 8),
  GRAY_ALPHA(4, "grey with alpha", 2, 8, 16),
  RGBA(6, "red, green and blue with alpha", 4, 8, 16);

  private final int code;
  private final String description;
  private final int channels;
  private final List<Integer> bitDepths;

  PngColorType(int code, String description, int channels, Integer... bitDepths) {
    this.code = code;
    this.description = description;
    this.channels = channels;
    this.bitDepths = List.of(bitDepths);
  }

  int code() {
    return code;
  }

  String description() {
    return description;
  }

  int channels() {
    return channels;
  }

  boolean allows(int bitDepth) {
    return bitDepths.contains(bitDepth);
  }

  static Optional<PngColorType> fromCode(int code) {
    return Arrays.stream(values()).filter(type -> type.code == code).findFirst();
  }
}
