package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ColorCount;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/// Encodes images in the most compact PNG colour type that keeps every pixel exactly.
public final class PngEncoder {
  /// The size of a chunk without its data.
  private static final int CHUNK_OVERHEAD = ChunkReader.HEADER_LENGTH + ChunkReader.CHECKSUM_LENGTH;

  private static final int DEFLATE_BUFFER_SIZE = 16 * 1024;

  /// The bits needed to store each grey level exactly. A table, because every pixel is looked up.
  private static final int[] GRAY_BITS =
      IntStream.range(0, Pixels.LEVELS).map(PngEncoder::grayDepth).toArray();

  /// A lossless way to store the image. The palette is empty unless the type is indexed.
  private record Encoding(PngHeader header, int[] palette) {
    /// Size before compression, including the extra chunks for a palette.
    long cost() {
      long rows = header.rowBytes(header.size().width().value()) + 1L;
      long paletteCost = chunkCost(palette.length * PngHeader.PALETTE_ENTRY_LENGTH);
      return rows * header.size().height().value() + paletteCost + chunkCost(transparentColors());
    }

    /// The size of an optional chunk, which is left out when it would be empty.
    private static int chunkCost(int length) {
      return length == 0 ? 0 : CHUNK_OVERHEAD + length;
    }

    /// Translucent colours sort first, so only they need an entry in tRNS.
    int transparentColors() {
      return (int) IntStream.of(palette).takeWhile(color -> !Pixels.isOpaque(color)).count();
    }
  }

  private final Raster image;
  private final OutputStream out;

  private PngEncoder(Raster image, OutputStream out) {
    this.image = image;
    this.out = out;
  }

  /// Writes one image.
  ///
  /// @param image the pixels
  /// @param compressionLevel zlib level from 0 to 9
  /// @param out the stream, which stays open
  /// @throws IOException if writing fails
  public static void encode(Raster image, int compressionLevel, OutputStream out)
      throws IOException {
    new PngEncoder(image, out).encode(compressionLevel);
  }

  private void encode(int level) throws IOException {
    var encoding = chooseEncoding();
    out.write(ByteBuffer.allocate(Long.BYTES).putLong(ChunkReader.SIGNATURE).array());
    writeChunk("IHDR", encoding.header.toBytes());
    if (encoding.palette.length > 0) {
      writePalette(encoding);
    }
    writeImageData(encoding, level);
    writeChunk("IEND", new byte[0]);
  }

  private void writePalette(Encoding encoding) throws IOException {
    int[] palette = encoding.palette;
    var colors = ByteBuffer.allocate(palette.length * PngHeader.PALETTE_ENTRY_LENGTH);
    for (int color : palette) {
      colors
          .put((byte) Pixels.red(color))
          .put((byte) Pixels.green(color))
          .put((byte) Pixels.blue(color));
    }
    writeChunk("PLTE", colors.array());
    int alphas = encoding.transparentColors();
    if (alphas > 0) {
      byte[] transparency = new byte[alphas];
      for (int i = 0; i < alphas; i++) {
        transparency[i] = (byte) Pixels.alpha(palette[i]);
      }
      writeChunk("tRNS", transparency);
    }
  }

  private void writeImageData(Encoding encoding, int level) throws IOException {
    var deflater = new Deflater(level);
    try {
      var data = new ImageDataOutput();
      var compressed = new DeflaterOutputStream(data, deflater, DEFLATE_BUFFER_SIZE);
      writeRows(encoding, compressed);
      compressed.finish();
      data.writePending();
    } finally {
      deflater.end();
    }
  }

  private Encoding chooseEncoding() {
    boolean opaque = true;
    boolean gray = true;
    int grayDepth = 1;
    for (int color : image.argb()) {
      opaque &= Pixels.isOpaque(color);
      int level = Pixels.blue(color);
      gray &= (color & Pixels.RGB_MASK) == Pixels.gray(level);
      grayDepth = Math.max(grayDepth, GRAY_BITS[level]);
    }
    var candidates = Stream.<Encoding>builder();
    if (gray) {
      candidates.add(
          opaque ? plain(PngColorType.GRAY, grayDepth) : plain(PngColorType.GRAY_ALPHA, Byte.SIZE));
    }
    candidates.add(plain(opaque ? PngColorType.RGB : PngColorType.RGBA, Byte.SIZE));
    var colors = ColorTable.count(image.argb(), ColorCount.MAX);
    if (colors.size() <= ColorCount.MAX) {
      var header = header(PngColorType.INDEXED, paletteDepth(colors.size()));
      candidates.add(new Encoding(header, colors.colors()));
    }
    return candidates.build().min(Comparator.comparingLong(Encoding::cost)).orElseThrow();
  }

  /// The fewest bits that can store a grey level exactly.
  private static int grayDepth(int level) {
    int bits = 1;
    while (level % grayStep(bits) != 0) {
      bits *= 2;
    }
    return bits;
  }

  /// The fewest bits that can number all colours in a palette.
  private static int paletteDepth(int colors) {
    int bits = 1;
    while (colors > 1 << bits) {
      bits *= 2;
    }
    return bits;
  }

  /// The distance between neighbouring grey levels when they are stored in a number of bits.
  private static int grayStep(int bits) {
    return Pixels.MAX_LEVEL / ((1 << bits) - 1);
  }

  private Encoding plain(PngColorType type, int bitDepth) {
    return new Encoding(header(type, bitDepth), new int[0]);
  }

  private PngHeader header(PngColorType type, int bitDepth) {
    return new PngHeader(image.size(), type, bitDepth, false);
  }

  private void writeRows(Encoding encoding, OutputStream target) throws IOException {
    var header = encoding.header;
    int width = image.width();
    byte[] row = new byte[header.rowBytes(width)];
    byte[] previous = new byte[row.length];
    // Filters help continuous tones, but hurt palettes and packed pixels.
    boolean adaptive = header.colorType() != PngColorType.INDEXED && header.bitDepth() == Byte.SIZE;
    byte[][] filtered = new byte[adaptive ? PngFilter.count() : 1][row.length + 1];
    var indexes = new ColorTable();
    for (int i = 0; i < encoding.palette.length; i++) {
      indexes.add(encoding.palette[i], i + 1); // 0 means missing.
    }
    for (int y = 0; y < image.height(); y++) {
      packRow(header, indexes, y * width, row);
      int best = 0;
      long bestScore = Long.MAX_VALUE;
      for (int i = 0; i < filtered.length; i++) {
        PngFilter.of(i).apply(row, previous, header.filterDistance(), filtered[i]);
        long score = filtered.length == 1 ? 0 : score(filtered[i]);
        if (score < bestScore) {
          best = i;
          bestScore = score;
        }
      }
      target.write(filtered[best]);
      byte[] swap = previous;
      previous = row;
      row = swap;
    }
  }

  /// The usual heuristic: rows with small differences compress well.
  private static long score(byte[] filtered) {
    long sum = 0;
    for (int i = 1; i < filtered.length; i++) {
      sum += Math.abs(filtered[i]);
    }
    return sum;
  }

  private void packRow(PngHeader header, ColorTable indexes, int offset, byte[] row) {
    int[] argb = image.argb();
    int width = image.width();
    switch (header.colorType()) {
      case GRAY -> {
        int step = grayStep(header.bitDepth());
        var packer = new BitPacker(row, header.bitDepth());
        for (int x = 0; x < width; x++) {
          packer.put(Pixels.blue(argb[offset + x]) / step);
        }
        packer.flush();
      }
      case INDEXED -> {
        var packer = new BitPacker(row, header.bitDepth());
        for (int x = 0; x < width; x++) {
          packer.put(indexes.get(argb[offset + x]) - 1);
        }
        packer.flush();
      }
      case RGB -> {
        for (int x = 0, i = 0; x < width; x++) {
          int color = argb[offset + x];
          row[i++] = (byte) Pixels.red(color);
          row[i++] = (byte) Pixels.green(color);
          row[i++] = (byte) Pixels.blue(color);
        }
      }
      case GRAY_ALPHA -> {
        for (int x = 0, i = 0; x < width; x++) {
          int color = argb[offset + x];
          row[i++] = (byte) Pixels.blue(color);
          row[i++] = (byte) Pixels.alpha(color);
        }
      }
      case RGBA -> {
        for (int x = 0, i = 0; x < width; x++) {
          int color = argb[offset + x];
          row[i++] = (byte) Pixels.red(color);
          row[i++] = (byte) Pixels.green(color);
          row[i++] = (byte) Pixels.blue(color);
          row[i++] = (byte) Pixels.alpha(color);
        }
      }
    }
  }

  private void writeChunk(String name, byte[] data) throws IOException {
    writeChunk(name, data, data.length);
  }

  private void writeChunk(String name, byte[] data, int length) throws IOException {
    byte[] type = name.getBytes(StandardCharsets.US_ASCII);
    var crc = new CRC32();
    crc.update(type);
    crc.update(data, 0, length);
    out.write(ByteBuffer.allocate(ChunkReader.HEADER_LENGTH).putInt(length).put(type).array());
    out.write(data, 0, length);
    int checksum = (int) crc.getValue();
    out.write(ByteBuffer.allocate(ChunkReader.CHECKSUM_LENGTH).putInt(checksum).array());
  }

  /// Packs samples of 1, 2, 4 or 8 bits into bytes, leftmost pixel in the highest bits.
  private static final class BitPacker {
    private final byte[] target;
    private final int depth;
    private int position;
    private int pending;
    private int bits;

    BitPacker(byte[] target, int depth) {
      this.target = target;
      this.depth = depth;
    }

    void put(int sample) {
      pending = pending << depth | sample;
      bits += depth;
      if (bits == Byte.SIZE) {
        target[position++] = (byte) pending;
        pending = 0;
        bits = 0;
      }
    }

    void flush() {
      if (bits > 0) {
        target[position] = (byte) (pending << Byte.SIZE - bits);
      }
    }
  }

  /// Splits compressed data into IDAT chunks.
  private final class ImageDataOutput extends OutputStream {
    private final byte[] buffer = new byte[ChunkReader.BUFFER_SIZE];
    private int used;

    @Override
    public void write(int value) throws IOException {
      write(new byte[] {(byte) value}, 0, 1);
    }

    @Override
    public void write(byte[] source, int offset, int length) throws IOException {
      while (length > 0) {
        int count = Math.min(length, buffer.length - used);
        System.arraycopy(source, offset, buffer, used, count);
        used += count;
        offset += count;
        length -= count;
        if (used == buffer.length) {
          writePending();
        }
      }
    }

    void writePending() throws IOException {
      if (used > 0) {
        writeChunk("IDAT", buffer, used);
        used = 0;
      }
    }
  }
}
