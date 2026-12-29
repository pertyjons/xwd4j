package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.ImageFormatException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Objects;
import java.util.zip.CRC32;

/// Reads PNG chunks in order and verifies every checksum. Each header must be followed by exactly
/// one of [#data], [#skip] or [#imageData].
final class ChunkReader {
  /// The first eight bytes of every PNG file.
  static final long SIGNATURE = 0x89504E470D0A1A0AL;

  // A chunk starts with the length of its data and a name, and ends with a checksum.
  private static final int NAME_OFFSET = Integer.BYTES;
  private static final int NAME_LENGTH = 4;
  static final int HEADER_LENGTH = NAME_OFFSET + NAME_LENGTH;
  static final int CHECKSUM_LENGTH = Integer.BYTES;

  static final int BUFFER_SIZE = 64 * 1024;

  private static final int LOWER_CASE_BIT = 0x20;

  private final BinaryInput input;
  private final CRC32 crc = new CRC32();

  ChunkReader(InputStream in) {
    this.input = new BinaryInput(in);
  }

  void signature() throws IOException {
    byte[] start = input.in().readNBytes(Long.BYTES);
    if (start.length < Long.BYTES || ByteBuffer.wrap(start).getLong() != SIGNATURE) {
      throw new ImageFormatException(FormatError.NOT_RECOGNIZED, "Missing PNG signature");
    }
  }

  ChunkHeader next() throws IOException {
    byte[] bytes = input.bytes(HEADER_LENGTH, "Chunk header");
    int length = ByteBuffer.wrap(bytes).getInt();
    for (int i = NAME_OFFSET; i < HEADER_LENGTH; i++) {
      int letter = bytes[i] | LOWER_CASE_BIT;
      if (letter < 'a' || letter > 'z') {
        throw new ImageFormatException(
            FormatError.INVALID_CHUNK,
            "Chunk name must be letters, got bytes "
                + HexFormat.of().formatHex(bytes, NAME_OFFSET, HEADER_LENGTH));
      }
    }
    var name = new String(bytes, NAME_OFFSET, NAME_LENGTH, StandardCharsets.US_ASCII);
    if (length < 0) {
      throw new ImageFormatException(
          FormatError.INVALID_CHUNK,
          name + " has invalid length " + Integer.toUnsignedString(length));
    }
    crc.reset();
    crc.update(bytes, NAME_OFFSET, NAME_LENGTH);
    return new ChunkHeader(ChunkType.fromName(name), name, length);
  }

  byte[] data(ChunkHeader chunk, int maxLength) throws IOException {
    if (chunk.length() > maxLength) {
      throw new ImageFormatException(
          FormatError.INVALID_CHUNK,
          chunk.name() + " is " + chunk.length() + " bytes, expected at most " + maxLength);
    }
    byte[] data = input.bytes(chunk.length(), chunk.name());
    crc.update(data);
    verify(chunk);
    return data;
  }

  void skip(ChunkHeader chunk) throws IOException {
    for (int left = chunk.length(); left > 0; ) {
      byte[] part = input.bytes(Math.min(left, BUFFER_SIZE), chunk.name());
      crc.update(part);
      left -= part.length;
    }
    verify(chunk);
  }

  /// The joined data of `first` and the IDAT chunks directly after it.
  ImageData imageData(ChunkHeader first) {
    return new ImageData(first);
  }

  private void verify(ChunkHeader chunk) throws IOException {
    int stored = ByteBuffer.wrap(input.bytes(CHECKSUM_LENGTH, chunk.name() + " checksum")).getInt();
    if (stored != (int) crc.getValue()) {
      throw new ImageFormatException(
          FormatError.CRC_MISMATCH,
          "%s has checksum %08X, expected %08X"
              .formatted(chunk.name(), stored, (int) crc.getValue()));
    }
  }

  /// A stream over consecutive IDAT chunks. It ends at the first other chunk.
  final class ImageData extends InputStream {
    private ChunkHeader current;
    private int left;

    private ImageData(ChunkHeader first) {
      current = first;
      left = first.length();
    }

    @Override
    public int read() throws IOException {
      byte[] one = new byte[1];
      return read(one, 0, 1) < 0 ? -1 : Byte.toUnsignedInt(one[0]);
    }

    @Override
    public int read(byte[] target, int offset, int length) throws IOException {
      Objects.checkFromIndexSize(offset, length, target.length);
      if (length == 0) {
        return 0;
      }
      while (left == 0) {
        if (current.type() != ChunkType.IDAT) {
          return -1;
        }
        verify(current);
        current = next();
        left = current.type() == ChunkType.IDAT ? current.length() : 0;
      }
      int count = input.in().read(target, offset, Math.min(length, left));
      if (count < 0) {
        throw new ImageFormatException(
            FormatError.TRUNCATED, "IDAT ends " + left + " bytes too early");
      }
      crc.update(target, offset, count);
      left -= count;
      return count;
    }

    /// Reads past any remaining image data and returns the header of the chunk after it.
    ChunkHeader finish() throws IOException {
      byte[] buffer = new byte[BUFFER_SIZE];
      while (read(buffer, 0, buffer.length) >= 0) {
        // Discard. Reading also verifies the checksums.
      }
      return current;
    }
  }
}
