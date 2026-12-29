package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.ImageFormatException;
import java.io.IOException;
import java.io.InputStream;

/// Reads exact amounts from a stream and never more than asked for.
record BinaryInput(InputStream in) {
  /// Reads `count` bytes. Memory grows with the data actually present, not with `count`.
  byte[] bytes(int count, String what) throws IOException {
    byte[] data = in.readNBytes(count);
    if (data.length < count) {
      throw new ImageFormatException(
          FormatError.TRUNCATED, what + " needs " + count + " bytes, found " + data.length);
    }
    return data;
  }
}
