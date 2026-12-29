package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ColorCount;
import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.ImageFormatException;
import io.github.pertyjons.xwd4j.PixelLimit;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipException;

/// Decodes every colour type, bit depth and interlace method in the PNG specification.
public final class PngDecoder {
  /// Part of an image: every `stepX`-th pixel of every `stepY`-th row from a starting point.
  private record Pass(int startX, int startY, int stepX, int stepY) {
    int width(int imageWidth) {
      return Math.ceilDiv(Math.max(0, imageWidth - startX), stepX);
    }

    int height(int imageHeight) {
      return Math.ceilDiv(Math.max(0, imageHeight - startY), stepY);
    }
  }

  /// Pixels to make room for before any image data has been read.
  private static final int INITIAL_PIXELS = 1 << 20;

  private static final List<Pass> WHOLE_IMAGE = List.of(new Pass(0, 0, 1, 1));

  private static final List<Pass> ADAM7 =
      List.of(
          new Pass(0, 0, 8, 8),
          new Pass(4, 0, 8, 8),
          new Pass(0, 4, 4, 8),
          new Pass(2, 0, 4, 4),
          new Pass(0, 2, 2, 4),
          new Pass(1, 0, 2, 2),
          new Pass(0, 1, 1, 2));

  private final ChunkReader reader;
  private final PngHeader header;
  private int[] palette = {};
  private byte[] transparency = {};

  private PngDecoder(ChunkReader reader, PngHeader header) {
    this.reader = reader;
    this.header = header;
  }

  /// Reads one image and leaves the stream just after it.
  ///
  /// @param in the stream, which stays open
  /// @param limit largest accepted image
  /// @return the decoded pixels
  /// @throws IOException if reading fails or the file is invalid
  public static Raster decode(InputStream in, PixelLimit limit) throws IOException {
    var reader = new ChunkReader(in);
    reader.signature();
    var first = reader.next();
    if (first.type() != ChunkType.IHDR) {
      throw invalidChunk("File starts with " + first.name() + " instead of IHDR");
    }
    var header = PngHeader.parse(reader.data(first, PngHeader.LENGTH), limit);
    return new PngDecoder(reader, header).decode();
  }

  private Raster decode() throws IOException {
    var chunk = reader.next();
    while (chunk.type() != ChunkType.IDAT) {
      switch (chunk.type()) {
        case PLTE -> readPalette(chunk);
        case TRNS -> readTransparency(chunk);
        case OTHER_ANCILLARY -> reader.skip(chunk);
        case OTHER_CRITICAL -> throw unsupported(chunk);
        case IHDR, IEND, IDAT -> throw unexpected(chunk, "before the image data");
      }
      chunk = reader.next();
    }
    if (header.colorType() == PngColorType.INDEXED && palette.length == 0) {
      throw new ImageFormatException(FormatError.INVALID_COLORMAP, "Indexed image without PLTE");
    }

    var data = reader.imageData(chunk);
    int[] pixels = readPixels(data);
    chunk = data.finish();
    while (chunk.type() != ChunkType.IEND) {
      switch (chunk.type()) {
        case OTHER_ANCILLARY -> reader.skip(chunk);
        case OTHER_CRITICAL -> throw unsupported(chunk);
        case IHDR, PLTE, TRNS, IDAT, IEND -> throw unexpected(chunk, "after the image data");
      }
      chunk = reader.next();
    }
    reader.data(chunk, 0);
    return new Raster(header.size(), pixels);
  }

  private void readPalette(ChunkHeader chunk) throws IOException {
    switch (header.colorType()) {
      case GRAY, GRAY_ALPHA ->
          throw invalidChunk("PLTE is not allowed for colour type " + header.colorType());
      case RGB, INDEXED, RGBA -> {}
    }
    byte[] data = reader.data(chunk, ColorCount.MAX * PngHeader.PALETTE_ENTRY_LENGTH);
    if (palette.length > 0 || transparency.length > 0) {
      throw invalidChunk("PLTE is duplicated or comes after tRNS");
    }
    if (data.length == 0 || data.length % PngHeader.PALETTE_ENTRY_LENGTH != 0) {
      throw invalidChunk("PLTE has invalid length " + data.length);
    }
    int colors = data.length / PngHeader.PALETTE_ENTRY_LENGTH;
    if (header.colorType() == PngColorType.INDEXED && colors > 1 << header.bitDepth()) {
      throw invalidChunk("PLTE has more colours than the bit depth allows");
    }
    palette =
        IntStream.range(0, colors)
            .map(i -> i * PngHeader.PALETTE_ENTRY_LENGTH)
            .map(
                at ->
                    Pixels.opaque(
                        Byte.toUnsignedInt(data[at]),
                        Byte.toUnsignedInt(data[at + 1]),
                        Byte.toUnsignedInt(data[at + 2])))
            .toArray();
  }

  private void readTransparency(ChunkHeader chunk) throws IOException {
    byte[] data = reader.data(chunk, ColorCount.MAX);
    if (transparency.length > 0) {
      throw invalidChunk("tRNS is duplicated");
    }
    boolean valid =
        switch (header.colorType()) {
          case GRAY, RGB -> data.length == header.colorType().channels() * Short.BYTES;
          case INDEXED -> data.length > 0 && data.length <= palette.length;
          case GRAY_ALPHA, RGBA -> false;
        };
    if (!valid) {
      throw invalidChunk(
          "tRNS with %d bytes does not fit colour type %s (%s)"
              .formatted(data.length, header.colorType(), header.colorType().description()));
    }
    transparency = data;
  }

  private PngRowDecoder rowDecoder() {
    if (header.colorType() == PngColorType.INDEXED) {
      int[] colors = palette.clone();
      for (int i = 0; i < transparency.length; i++) {
        colors[i] = Pixels.withAlpha(colors[i], Byte.toUnsignedInt(transparency[i]));
      }
      return new PngRowDecoder(header, colors, new int[0]);
    }
    var samples = ByteBuffer.wrap(transparency);
    int mask = (1 << header.bitDepth()) - 1; // The unused high bits can have any value.
    int[] transparent =
        IntStream.range(0, transparency.length / Short.BYTES)
            .map(i -> samples.getShort(i * Short.BYTES) & mask)
            .toArray();
    return new PngRowDecoder(header, new int[0], transparent);
  }

  private int[] readPixels(InputStream data) throws IOException {
    var inflater = new Inflater();
    // The inflater stream is not closed because that adds nothing: it owns no other resource.
    try {
      return readPasses(new InflaterInputStream(data, inflater, ChunkReader.BUFFER_SIZE));
    } catch (ZipException e) {
      throw new ImageFormatException(
          FormatError.CORRUPT_DATA, "Invalid compressed data: " + e.getMessage(), e);
    } catch (EOFException e) {
      throw new ImageFormatException(FormatError.CORRUPT_DATA, "Compressed data ends early", e);
    } finally {
      inflater.end();
    }
  }

  private int[] readPasses(InputStream in) throws IOException {
    int width = header.size().width().value();
    int height = header.size().height().value();
    var rows = rowDecoder();
    int total = Math.toIntExact(header.size().pixelCount());
    // Grow as rows arrive, so that a short file cannot reserve a large image.
    int[] pixels = new int[Math.min(total, INITIAL_PIXELS)];
    for (var pass : header.interlaced() ? ADAM7 : WHOLE_IMAGE) {
      int passWidth = pass.width(width);
      int passHeight = passWidth == 0 ? 0 : pass.height(height);
      byte[] row = new byte[header.rowBytes(passWidth)];
      byte[] previous = new byte[row.length];
      for (int y = 0; y < passHeight; y++) {
        int filter = in.read();
        if (filter < 0 || in.readNBytes(row, 0, row.length) < row.length) {
          throw corrupt("Image data ends at row " + y + " of " + passHeight + " in " + pass);
        }
        if (filter >= PngFilter.count()) {
          int last = PngFilter.count() - 1;
          throw corrupt("Unknown filter " + filter + " in row " + y + ", expected 0-" + last);
        }
        PngFilter.of(filter).undo(row, previous, header.filterDistance());
        int offset = (pass.startY + y * pass.stepY) * width + pass.startX;
        int end = offset + (passWidth - 1) * pass.stepX + 1;
        if (end > pixels.length) {
          pixels = Arrays.copyOf(pixels, (int) Math.min(total, Math.max(end, 2L * pixels.length)));
        }
        rows.decode(row, passWidth, pixels, offset, pass.stepX);
        byte[] swap = previous;
        previous = row;
        row = swap;
      }
    }
    // zlib verifies its own checksum only when the data has been read to the end.
    if (in.read() >= 0) {
      throw corrupt("Compressed data continues after the last row");
    }
    return pixels;
  }

  private static ImageFormatException corrupt(String detail) {
    return new ImageFormatException(FormatError.CORRUPT_DATA, detail);
  }

  private static ImageFormatException invalidChunk(String detail) {
    return new ImageFormatException(FormatError.INVALID_CHUNK, detail);
  }

  private static ImageFormatException unexpected(ChunkHeader chunk, String where) {
    return invalidChunk(
        "Unexpected " + chunk.name() + " (" + chunk.type().description() + ") " + where);
  }

  private static ImageFormatException unsupported(ChunkHeader chunk) {
    return new ImageFormatException(
        FormatError.UNSUPPORTED_FEATURE, chunk.name() + " is an " + chunk.type().description());
  }
}
