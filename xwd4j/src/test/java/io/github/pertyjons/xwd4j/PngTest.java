package io.github.pertyjons.xwd4j;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PngTest {
  private static final byte[] SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  static Image image(int width, int height, IntUnaryOperator color) {
    return Image.of(
        ImageSize.of(width, height), IntStream.range(0, width * height).map(color).toArray());
  }

  static byte[] bytes(int... values) {
    byte[] bytes = new byte[values.length];
    for (int i = 0; i < values.length; i++) {
      bytes[i] = (byte) values[i];
    }
    return bytes;
  }

  private static byte[] encode(Image image) throws IOException {
    var out = new ByteArrayOutputStream();
    Png.write(image, out);
    return out.toByteArray();
  }

  private static Image decode(byte[] png) throws IOException {
    return Png.read(new ByteArrayInputStream(png));
  }

  private static byte[] chunk(String type, int... data) {
    return chunk(type, bytes(data));
  }

  private static byte[] chunk(String type, byte[] data) {
    byte[] name = type.getBytes(StandardCharsets.US_ASCII);
    var crc = new CRC32();
    crc.update(name);
    crc.update(data);
    return ByteBuffer.allocate(12 + data.length)
        .putInt(data.length)
        .put(name)
        .put(data)
        .putInt((int) crc.getValue())
        .array();
  }

  private static byte[] header(int width, int height, int depth, int colorType) {
    return chunk(
        "IHDR",
        ByteBuffer.allocate(13)
            .putInt(width)
            .putInt(height)
            .put((byte) depth)
            .put((byte) colorType)
            .array());
  }

  private static byte[] deflate(int... data) {
    var deflater = new Deflater();
    deflater.setInput(bytes(data));
    deflater.finish();
    byte[] buffer = new byte[1000];
    int length = deflater.deflate(buffer);
    deflater.end();
    return Arrays.copyOf(buffer, length);
  }

  private static byte[] png(byte[]... chunks) {
    var out = new ByteArrayOutputStream();
    out.writeBytes(SIGNATURE);
    for (byte[] chunk : chunks) {
      out.writeBytes(chunk);
    }
    return out.toByteArray();
  }

  private static void assertFails(FormatError error, byte[] png) {
    var e = assertThrows(ImageFormatException.class, () -> decode(png));
    assertEquals(error, e.error(), e.getMessage());
  }

  @ParameterizedTest
  @CsvSource({"1,1", "1,9", "9,1", "7,5", "64,33"})
  void keepsEveryPixel(int width, int height) throws IOException {
    var random = new Random(width * 31L + height);
    int[] few = random.ints(200).toArray();
    IntUnaryOperator[] patterns = {
      i -> 0xFF000000 | i * 12345,
      i -> random.nextInt(),
      i -> 0xFF000000 | i % 256 * 0x010101,
      i -> i << 24 | i % 256 * 0x010101,
      i -> (i & 1) == 0 ? 0xFFFFFFFF : 0xFF000000,
      i -> 0xFF000000 | i % 4 * 85 * 0x010101,
      i -> 0xFF000000 | i % 16 * 17 * 0x010101,
      i -> few[i % 2],
      i -> few[i % 3],
      i -> few[i % 16],
      i -> few[i % 17],
      i -> few[i % 200],
      i -> i % 3
    };
    for (var pattern : patterns) {
      var image = image(width, height, pattern);
      assertEquals(image, decode(encode(image)));
    }
  }

  @Test
  void keepsImagesLargerThanTheInternalBuffers() throws IOException {
    var random = new Random(1);
    var image = image(700, 500, _ -> random.nextInt());
    for (int level = 0; level <= 9; level += 3) {
      var out = new ByteArrayOutputStream();
      Png.write(image, out, PngOptions.DEFAULT.withCompression(new CompressionLevel(level)));
      assertEquals(image, decode(out.toByteArray()));
    }
  }

  /// Byte 24 of a PNG file is the bit depth and byte 25 the colour type.
  private static void assertType(int depth, int colorType, Image image) throws IOException {
    byte[] png = encode(image);
    assertEquals(depth + "/" + colorType, png[24] + "/" + png[25]);
  }

  @Test
  void choosesCompactColorTypes() throws IOException {
    assertType(1, 0, image(100, 100, i -> (i & 1) == 0 ? 0xFFFFFFFF : 0xFF000000));
    assertType(8, 0, image(100, 100, i -> 0xFF000000 | i % 256 * 0x010101));
    assertType(1, 3, image(100, 100, i -> (i & 1) == 0 ? 0xFFFF0000 : 0xFF000000));
    assertType(2, 3, image(100, 100, i -> 0xFF000000 | i % 3));
    assertType(4, 3, image(100, 100, i -> 0xFF000000 | i % 16));
    assertType(8, 3, image(100, 100, i -> 0xFF000000 | i % 256));
    assertType(8, 2, image(100, 100, i -> 0xFF000000 | i % 257));
    assertType(8, 6, image(100, 100, i -> 0x80000000 | i % 257));
    assertType(8, 4, image(100, 100, i -> i % 200 << 24 | i / 200 * 0x010101));
    // A palette would cost more than it saves in a tiny image.
    assertType(8, 2, image(2, 1, i -> 0xFF000000 | i + 1));
  }

  @Test
  void decodesHandMadeGrayRow() throws IOException {
    // 3 pixels of 2 bits: 0, 1, 3. The transparent sample is 1.
    var image =
        decode(
            png(
                header(3, 1, 2, 0),
                chunk("tRNS", 0, 1),
                chunk("tEXt", 'a', 0, 'b'),
                chunk("IDAT", deflate(0, 0b00_01_11_00)),
                chunk("IEND")));
    assertArrayEquals(new int[] {0xFF000000, 0x00555555, 0xFFFFFFFF}, image.toArgbArray());
  }

  @Test
  void decodesPaletteWithTransparencySplitOverChunks() throws IOException {
    byte[] data = deflate(0, 0b0_1_0_00000);
    var image =
        decode(
            png(
                header(3, 1, 1, 3),
                chunk("PLTE", 255, 0, 0, 1, 2, 3),
                chunk("tRNS", 128),
                chunk("IDAT", Arrays.copyOf(data, 3)),
                chunk("IDAT"),
                chunk("IDAT", Arrays.copyOfRange(data, 3, data.length)),
                chunk("IEND")));
    assertArrayEquals(new int[] {0x80FF0000, 0xFF010203, 0x80FF0000}, image.toArgbArray());
  }

  @Test
  void matchesTransparentColorBeforeReducingTo8Bits() throws IOException {
    var image =
        decode(
            png(
                header(2, 1, 16, 2),
                chunk("tRNS", 1, 2, 3, 4, 5, 6),
                chunk("IDAT", deflate(0, 1, 2, 3, 4, 5, 6, 1, 3, 3, 4, 5, 6)),
                chunk("IEND")));
    assertEquals(0, image.pixel(0, 0).alpha());
    assertEquals(255, image.pixel(1, 0).alpha());
  }

  @Test
  void ignoresUnusedBitsInTransparentColor() throws IOException {
    var gray =
        png(
            header(1, 1, 8, 0),
            chunk("tRNS", 1, 7),
            chunk("IDAT", deflate(0, 7)),
            chunk("IEND"));
    assertEquals(0, decode(gray).pixel(0, 0).alpha());
    var rgb =
        png(
            header(1, 1, 8, 2),
            chunk("tRNS", 1, 7, 2, 8, 3, 9),
            chunk("IDAT", deflate(0, 7, 8, 9)),
            chunk("IEND"));
    assertEquals(0, decode(rgb).pixel(0, 0).alpha());
  }

  /// In small interlaced images some of the seven passes are empty.
  @Test
  void decodesSmallInterlacedImages() throws IOException {
    for (int width = 1; width <= 9; width++) {
      for (int height = 1; height <= 9; height++) {
        int[][] passes = {
          {0, 0, 8, 8}, {4, 0, 8, 8}, {0, 4, 4, 8}, {2, 0, 4, 4}, {0, 2, 2, 4}, {1, 0, 2, 2},
          {0, 1, 1, 2}
        };
        var rows = IntStream.builder();
        for (int[] pass : passes) {
          for (int y = pass[1]; y < height && pass[0] < width; y += pass[3]) {
            rows.add(0);
            for (int x = pass[0]; x < width; x += pass[2]) {
              rows.add(y * 16 + x);
            }
          }
        }
        byte[] head =
            ByteBuffer.allocate(13)
                .putInt(width)
                .putInt(height)
                .put(new byte[] {8, 0, 0, 0, 1})
                .array();
        byte[] data = deflate(rows.build().toArray());
        int columns = width;
        assertEquals(
            image(width, height, i -> 0xFF000000 | (i / columns * 16 + i % columns) * 0x010101),
            decode(png(chunk("IHDR", head), chunk("IDAT", data), chunk("IEND"))));
      }
    }
  }

  @Test
  void undoesEveryFilter() throws IOException {
    // One grey pixel column pair per row, each row with a different filter.
    var image =
        decode(
            png(
                header(2, 5, 8, 0),
                chunk(
                    "IDAT",
                    deflate(0, 10, 20, 1, 5, 6, 2, 1, 1, 3, 10, 10, 4, 1, 1)),
                chunk("IEND")));
    // Rows: 10 20 | 5 11 | 6 12 | 10+3 10+(13+12)/2 | 1+13 1+paeth(14,22,13)
    int[] levels = {10, 20, 5, 11, 6, 12, 13, 22, 14, 23};
    assertArrayEquals(
        levels, IntStream.of(image.toArgbArray()).map(color -> color & 0xFF).toArray());
  }

  @Test
  void reportsStructuralErrors() {
    byte[] head = header(1, 1, 8, 0);
    byte[] data = chunk("IDAT", deflate(0, 7));
    byte[] end = chunk("IEND");

    assertFails(FormatError.NOT_RECOGNIZED, new byte[0]);
    assertFails(FormatError.NOT_RECOGNIZED, "GIF89a and more".getBytes(StandardCharsets.US_ASCII));
    assertFails(FormatError.INVALID_CHUNK, png(data, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, head, data, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, data, chunk("tEXt"), data, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, chunk("tRNS", 1), data, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, chunk("PLTE", 1, 2), data, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, chunk("PLTE", 1, 2, 3), data, end));
    assertFails(
        FormatError.INVALID_CHUNK, png(header(1, 1, 8, 4), chunk("PLTE", 1, 2, 3), data, end));
    assertFails(FormatError.INVALID_CHUNK, png(header(1, 1, 8, 6), chunk("tRNS", 1, 2), data, end));
    byte[] indexed = header(1, 1, 1, 3);
    byte[] palette = chunk("PLTE", 1, 2, 3);
    assertFails(FormatError.INVALID_CHUNK, png(indexed, palette, palette, data, end));
    assertFails(FormatError.INVALID_CHUNK, png(indexed, chunk("PLTE", new byte[9]), data, end));
    assertFails(FormatError.INVALID_CHUNK, png(indexed, palette, chunk("tRNS", 1, 2), data, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, data, chunk("PLTE", 1, 2, 3), end));
    assertFails(FormatError.INVALID_CHUNK, png(head, data, chunk("IEND", 1)));
    assertFails(FormatError.INVALID_CHUNK, png(chunk("IHDR", 1, 2), data, end));
    assertFails(FormatError.INVALID_CHUNK, png(head, chunk("a1cd"), data, end));
    assertFails(FormatError.UNSUPPORTED_FEATURE, png(head, chunk("ABCD"), data, end));
    assertFails(FormatError.TRUNCATED, png(head, data));
    assertFails(FormatError.INVALID_HEADER, png(header(0, 1, 8, 0), data, end));
    assertFails(FormatError.INVALID_HEADER, png(header(1, -1, 8, 0), data, end));
    assertFails(FormatError.INVALID_HEADER, png(header(1, 1, 3, 0), data, end));
    assertFails(FormatError.INVALID_HEADER, png(header(1, 1, 8, 5), data, end));
    assertFails(FormatError.INVALID_COLORMAP, png(header(1, 1, 8, 3), data, end));
    assertFails(
        FormatError.INVALID_COLORMAP,
        png(header(1, 1, 8, 3), chunk("PLTE", 1, 2, 3), data, end));
  }

  @Test
  void reportsDamagedData() {
    byte[] head = header(1, 2, 8, 0);
    byte[] end = chunk("IEND");
    assertFails(FormatError.CORRUPT_DATA, png(head, chunk("IDAT", 1, 2, 3, 4), end));
    assertFails(FormatError.CORRUPT_DATA, png(head, chunk("IDAT"), end));
    assertFails(FormatError.CORRUPT_DATA, png(head, chunk("IDAT", deflate(0, 7)), end));
    assertFails(FormatError.CORRUPT_DATA, png(head, chunk("IDAT", deflate(0, 7, 9, 7)), end));

    byte[] badChecksum = deflate(0, 7, 0, 7);
    badChecksum[badChecksum.length - 1]++;
    assertFails(FormatError.CORRUPT_DATA, png(head, chunk("IDAT", badChecksum), end));

    // Extra rows are rejected, whether or not the checksum after them is right.
    byte[] surplus = deflate(0, 7, 0, 7, 0);
    assertFails(FormatError.CORRUPT_DATA, png(head, chunk("IDAT", surplus), end));
    surplus[surplus.length - 1]++;
    assertFails(FormatError.CORRUPT_DATA, png(head, chunk("IDAT", surplus), end));

    byte[] badCrc = png(head, chunk("IDAT", deflate(0, 7, 0, 7)), end);
    badCrc[SIGNATURE.length + head.length - 1]++;
    assertFails(FormatError.CRC_MISMATCH, badCrc);
  }

  @Test
  void rejectsHugeImagesWithoutAllocating() {
    byte[] end = chunk("IEND");
    assertFails(
        FormatError.TOO_LARGE,
        png(header(Integer.MAX_VALUE, Integer.MAX_VALUE, 16, 6), chunk("IDAT", deflate(0)), end));
    var small = png(header(4, 4, 8, 0), chunk("IDAT", deflate(0)), end);
    var e =
        assertThrows(
            ImageFormatException.class,
            () -> Png.read(new ByteArrayInputStream(small), new PixelLimit(15)));
    assertEquals(FormatError.TOO_LARGE, e.error());
  }

  @Test
  void limitsEachSide() {
    byte[] rest = chunk("IDAT", deflate(0));
    assertFails(FormatError.TOO_LARGE, png(header(Width.MAX + 1, 1, 8, 0), rest));
    assertFails(FormatError.TOO_LARGE, png(header(1, Height.MAX + 1, 8, 0), rest));
    assertFails(FormatError.CORRUPT_DATA, png(header(Width.MAX, 1, 16, 6), rest));
  }

  /// The declared image needs 400 MB, more than the tests may use. Reading must fail before that.
  @Test
  void shortFilesCannotReserveLargeImages() {
    byte[] png = png(header(10_000, 10_000, 16, 6), chunk("IDAT", deflate(0)), chunk("IEND"));
    var e =
        assertThrows(
            ImageFormatException.class,
            () -> Png.read(new ByteArrayInputStream(png), new PixelLimit(PixelLimit.MAX)));
    assertEquals(FormatError.CORRUPT_DATA, e.error());
  }

  /// Whatever happens to a file, the only acceptable outcomes are an image or an IOException.
  @ParameterizedTest
  @ValueSource(ints = {2, 3, 6})
  void survivesTruncationAndDamage(int colorType) throws IOException {
    var image =
        switch (colorType) {
          case 2 -> image(40, 30, i -> 0xFF000000 | i * 999);
          case 3 -> image(40, 30, i -> 0x80000000 | i % 9);
          default -> image(40, 30, i -> i * 9_999_999);
        };
    byte[] png = encode(image);
    assertEquals(colorType, png[25]);
    for (int length = 0; length < png.length; length++) {
      byte[] part = Arrays.copyOf(png, length);
      assertThrows(ImageFormatException.class, () -> decode(part));
    }
    for (int i = 0; i < png.length; i++) {
      byte[] damaged = png.clone();
      damaged[i] ^= 0x10;
      assertThrows(ImageFormatException.class, () -> decode(damaged));
    }
  }

  @Test
  void leavesStreamsOpenAndPositioned() throws IOException {
    var image = image(3, 3, i -> 0xFF000000 | i);
    var written = new ByteArrayOutputStream();
    var out =
        new OutputStream() {
          @Override
          public void write(int value) {
            written.write(value);
          }

          @Override
          public void close() {
            throw new AssertionError("closed");
          }
        };
    Png.write(image, out);
    Png.write(image, out);
    var bytes = new ByteArrayInputStream(written.toByteArray());
    var in =
        new InputStream() {
          @Override
          public int read() {
            return bytes.read();
          }

          @Override
          public void close() {
            throw new AssertionError("closed");
          }
        };
    assertEquals(image, Png.read(in));
    assertEquals(image, Png.read(in));
    assertEquals(-1, in.read());
  }

  @Test
  void readsAndWritesFiles(@TempDir Path directory) throws IOException {
    var file = directory.resolve("a.png");
    var image = image(3, 3, i -> 0xFF000000 | i);
    Png.write(image, file);
    assertEquals(image, Png.read(file));
    var missing = directory.resolve("missing.png");
    assertThrows(NoSuchFileException.class, () -> Png.read(missing));
    assertThrows(NullPointerException.class, () -> Png.write(null, missing));
    assertThrows(NullPointerException.class, () -> Png.read(missing, null));
    assertThrows(NullPointerException.class, () -> Xwd.readDump(missing, null));
    assertFalse(Files.exists(missing));
    assertTrue(Files.size(file) > 0);
  }
}
