package io.github.pertyjons.xwd4j;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class XwdTest {
  private static final ByteOrder LSB = ByteOrder.LITTLE_ENDIAN;
  private static final ByteOrder MSB = ByteOrder.BIG_ENDIAN;

  /// The header fields in file order. Each is a 32-bit value.
  private enum Field {
    HEADER_SIZE("Length of the header and the window name in bytes"),
    VERSION("File version"),
    FORMAT("Pixmap format"),
    DEPTH("Bits used for the colour of a pixel"),
    WIDTH("Image width"),
    HEIGHT("Image height"),
    X_OFFSET("Unused bits at the start of each bitmap row"),
    BYTE_ORDER("Byte order of the image data"),
    BITMAP_UNIT("Bits in each unit of a bitmap row"),
    BIT_ORDER("Bit order within a bitmap unit"),
    BITMAP_PAD("Bits that each row is padded to a multiple of"),
    BITS_PER_PIXEL("Bits stored for each pixel"),
    BYTES_PER_LINE("Bytes in each row, with padding"),
    VISUAL("Visual class"),
    RED_MASK("Bits that hold red"),
    GREEN_MASK("Bits that hold green"),
    BLUE_MASK("Bits that hold blue"),
    BITS_PER_RGB("Significant bits in each colour channel"),
    COLORMAP_ENTRIES("Colour map size of the visual"),
    COLORS("Colour map entries in the file"),
    WINDOW_WIDTH("Window width"),
    WINDOW_HEIGHT("Window height"),
    WINDOW_X("Window position from the left"),
    WINDOW_Y("Window position from the top"),
    WINDOW_BORDER("Width of the window border");

    private final String description;

    Field(String description) {
      this.description = description;
    }

    String description() {
      return description;
    }
  }

  private static final int HEADER_LENGTH = Field.values().length * Integer.BYTES;
  private static final int COLOR_LENGTH = 12;

  private static Image decode(byte[] xwd) throws IOException {
    return Xwd.read(new ByteArrayInputStream(xwd));
  }

  /// Builds files field by field. The defaults describe a typical modern screen.
  private static final class Builder {
    private final int[] header = new int[Field.values().length];
    private byte[] name = {'x', 0};
    private final List<XwdColor> colors = new ArrayList<>();
    private byte[] data = {};

    Builder(int width, int height) {
      field(Field.VERSION, 7);
      format(PixmapFormat.Z_PIXMAP, 24, 32)
          .order(LSB, 32, LSB)
          .visual(VisualClass.TRUE_COLOR)
          .masks(0xFF0000, 0xFF00, 0xFF);
      field(Field.WIDTH, width);
      field(Field.HEIGHT, height);
      field(Field.BITMAP_PAD, 32);
      field(Field.BYTES_PER_LINE, width * 4);
      field(Field.BITS_PER_RGB, 8);
      field(Field.COLORMAP_ENTRIES, 256);
      field(Field.WINDOW_WIDTH, width);
      field(Field.WINDOW_HEIGHT, height);
    }

    Builder format(PixmapFormat format, int depth, int bitsPerPixel) {
      field(Field.FORMAT, format.code());
      field(Field.DEPTH, depth);
      field(Field.BITS_PER_PIXEL, bitsPerPixel);
      return this;
    }

    Builder order(ByteOrder byteOrder, int unit, ByteOrder bitOrder) {
      field(Field.BYTE_ORDER, byteOrder.equals(MSB) ? 1 : 0);
      field(Field.BITMAP_UNIT, unit);
      field(Field.BIT_ORDER, bitOrder.equals(MSB) ? 1 : 0);
      return this;
    }

    Builder visual(VisualClass visual) {
      field(Field.VISUAL, visual.code());
      return this;
    }

    Builder masks(int red, int green, int blue) {
      field(Field.RED_MASK, red);
      field(Field.GREEN_MASK, green);
      field(Field.BLUE_MASK, blue);
      return this;
    }

    Builder field(Field field, int value) {
      header[field.ordinal()] = value;
      return this;
    }

    Builder name(byte... name) {
      this.name = name;
      return this;
    }

    Builder color(int pixel, int red, int green, int blue) {
      return color(pixel, red, green, blue, EnumSet.allOf(RgbChannel.class));
    }

    Builder color(int pixel, int red, int green, int blue, Set<RgbChannel> channels) {
      colors.add(new XwdColor(pixel, red, green, blue, channels));
      return this;
    }

    Builder data(int bytesPerLine, int... data) {
      field(Field.BYTES_PER_LINE, bytesPerLine);
      this.data = PngTest.bytes(data);
      return this;
    }

    byte[] build() {
      field(Field.HEADER_SIZE, HEADER_LENGTH + name.length);
      field(Field.COLORS, colors.size());
      int colorLength = colors.size() * COLOR_LENGTH;
      var out = ByteBuffer.allocate(HEADER_LENGTH + name.length + colorLength + data.length);
      for (int value : header) {
        out.putInt(value);
      }
      out.put(name);
      for (var color : colors) {
        out.putInt(color.pixel())
            .putShort((short) color.red())
            .putShort((short) color.green())
            .putShort((short) color.blue())
            .put((byte) color.channels().stream().mapToInt(RgbChannel::flag).sum())
            .put((byte) 99); // Padding, which is often garbage.
      }
      return out.put(data).array();
    }

    int[] pixels() throws IOException {
      return decode(build()).toArgbArray();
    }

    void fails(FormatError error) {
      byte[] file = build();
      var e =
          assertThrows(ImageFormatException.class, () -> decode(file));
      assertEquals(error, e.error(), e.getMessage());
    }
  }

  @Test
  void decodesTrueColorAndIgnoresPaddingAndColorMap() throws IOException {
    var file =
        new Builder(2, 2)
            .color(0, 1, 2, 3)
            .data(
                12, // One pixel of row padding.
                3, 2, 1, 0, 6, 5, 4, 0x80, 9, 9, 9, 9, //
                255, 0, 0, 77, 0, 0, 255, 0, 9, 9, 9, 9);
    assertArrayEquals(new int[] {0xFF010203, 0xFF040506, 0xFF0000FF, 0xFFFF0000}, file.pixels());
  }

  @Test
  void decodesBothByteOrders() throws IOException {
    var file = new Builder(1, 1).order(MSB, 32, MSB).data(4, 0, 1, 2, 3);
    assertArrayEquals(new int[] {0xFF010203}, file.pixels());
    file.format(PixmapFormat.Z_PIXMAP, 24, 24).data(4, 1, 2, 3, 0);
    assertArrayEquals(new int[] {0xFF010203}, file.pixels());
    file.order(LSB, 32, LSB).data(4, 1, 2, 3, 0);
    assertArrayEquals(new int[] {0xFF030201}, file.pixels());
  }

  @Test
  void scalesNarrowAndWideChannels() throws IOException {
    var file =
        new Builder(2, 1)
            .format(PixmapFormat.Z_PIXMAP, 16, 16)
            .masks(0xF800, 0x07E0, 0x001F);
    assertArrayEquals(
        new int[] {0xFFFF0000, 0xFF0082FF}, file.data(4, 0x00, 0xF8, 0x1F, 0x04).pixels());
    // 10 bits per channel: red 1023, green 512, blue 0.
    int pixel = 0x3FF << 20 | 512 << 10;
    file =
        new Builder(1, 1)
            .format(PixmapFormat.Z_PIXMAP, 30, 32)
            .masks(0x3FF00000, 0xFFC00, 0x3FF);
    file.data(4, pixel, pixel >> 8, pixel >> 16, pixel >> 24);
    assertArrayEquals(new int[] {0xFFFF8000}, file.pixels());
  }

  @Test
  void looksUpPixelsByValue() throws IOException {
    // The entries are deliberately not in pixel order.
    var file =
        new Builder(4, 1)
            .format(PixmapFormat.Z_PIXMAP, 8, 8)
            .visual(VisualClass.PSEUDO_COLOR)
            .masks(0, 0, 0)
            .data(4, 5, 0, 5, 0);
    file.color(5, 0xFFFF, 0, 0x8080).color(0, 0, 0xFFFF, 0);
    assertArrayEquals(new int[] {0xFFFF0080, 0xFF00FF00, 0xFFFF0080, 0xFF00FF00}, file.pixels());
    file.data(4, 5, 1, 5, 0).fails(FormatError.INVALID_COLORMAP);
  }

  @Test
  void looksUpDirectColorChannelsSeparately() throws IOException {
    var file = new Builder(1, 1).visual(VisualClass.DIRECT_COLOR).data(4, 2, 1, 0, 0);
    file.color(0x000000, 0x0A0A, 0, 0).color(0x010101, 0, 0x1414, 0).color(0x020202, 0, 0, 0x1E1E);
    assertArrayEquals(new int[] {0xFF0A141E}, file.pixels());
    // An entry changes only the channels in its flags.
    file.color(0x010000, 0x2020, 0x3030, 0x4040, EnumSet.of(RgbChannel.RED)).data(4, 2, 1, 1, 0);
    assertArrayEquals(new int[] {0xFF20141E}, file.pixels());
    file.data(4, 2, 1, 0, 0);
    // Without a green mask there is no green, even though the colour map has some.
    assertArrayEquals(new int[] {0xFF0A001E}, file.masks(0xFF0000, 0, 0xFF).pixels());
  }

  @Test
  void decodesPackedNibbles() throws IOException {
    var file =
        new Builder(3, 1)
            .format(PixmapFormat.Z_PIXMAP, 4, 4)
            .visual(VisualClass.STATIC_GRAY)
            .order(MSB, 8, MSB)
            .data(2, 0x0F, 0x80);
    assertArrayEquals(new int[] {0xFF000000, 0xFFFFFFFF, 0xFF888888}, file.pixels());
    file.order(LSB, 8, LSB).data(2, 0xF0, 0x08);
    assertArrayEquals(new int[] {0xFF000000, 0xFFFFFFFF, 0xFF888888}, file.pixels());
  }

  /// The same ten pixels, with bits 0 and 9 set, in all four combinations of byte and bit order.
  @Test
  void decodesBitmapsInAllBitOrders() throws IOException {
    int[] expected = new int[10];
    Arrays.fill(expected, 0xFF000000);
    expected[0] = 0xFFFFFFFF;
    expected[9] = 0xFFFFFFFF;
    for (var format : PixmapFormat.values()) {
      var file = new Builder(10, 1).format(format, 1, 1).visual(VisualClass.STATIC_GRAY);
      assertArrayEquals(expected, file.order(MSB, 16, MSB).data(2, 0x80, 0x40).pixels());
      assertArrayEquals(expected, file.order(LSB, 16, LSB).data(2, 0x01, 0x02).pixels());
      assertArrayEquals(expected, file.order(LSB, 16, MSB).data(2, 0x40, 0x80).pixels());
      assertArrayEquals(expected, file.order(MSB, 16, LSB).data(2, 0x02, 0x01).pixels());
    }
  }

  @Test
  void appliesOffsetAndColorsToBitmaps() throws IOException {
    var file =
        new Builder(2, 1)
            .format(PixmapFormat.XY_BITMAP, 1, 1)
            .visual(VisualClass.PSEUDO_COLOR)
            .order(MSB, 8, MSB);
    file.field(Field.X_OFFSET, 3);
    file.color(0, 0xFFFF, 0xFFFF, 0xFFFF).color(1, 0, 0, 0xFFFF).data(1, 0b000_10_000);
    assertArrayEquals(new int[] {0xFF0000FF, 0xFFFFFFFF}, file.pixels());
  }

  @Test
  void decodesPlanesFromMostSignificant() throws IOException {
    var file =
        new Builder(2, 2)
            .format(PixmapFormat.XY_PIXMAP, 3, 1)
            .masks(4, 2, 1)
            .order(MSB, 8, MSB)
            .data(1, 0b10_000000, 0, 0b01_000000, 0, 0, 0b11_000000);
    assertArrayEquals(new int[] {0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFF0000FF}, file.pixels());
  }

  @Test
  void exposesMetadataAndWritesIdenticalBytes(@TempDir Path directory) throws IOException {
    byte[] file =
        new Builder(1, 1)
            .name("Café\0junk".getBytes(StandardCharsets.UTF_8))
            .color(3, 1, 65535, 2)
            .field(Field.WINDOW_X, -5)
            .field(Field.COLORMAP_ENTRIES, -1)
            .data(8, 1, 2, 3, 4, 5, 6, 7, 8)
            .build();
    var dump = Xwd.readDump(new ByteArrayInputStream(file), PixelLimit.DEFAULT);
    assertEquals(new WindowName("Café"), dump.windowName());
    var color = new XwdColor(3, 1, 65535, 2, EnumSet.allOf(RgbChannel.class));
    assertEquals(List.of(color), dump.colors());
    assertEquals(-5, dump.header().window().x());
    assertEquals(0xFFFFFFFFL, dump.header().colormapEntries());
    assertEquals(VisualClass.TRUE_COLOR, dump.header().visualClass());

    var copy = directory.resolve("copy.xwd");
    Xwd.write(dump, copy);
    assertArrayEquals(file, Files.readAllBytes(copy));
  }

  @Test
  void fallsBackToLatin1Names() throws IOException {
    byte[] file = new Builder(1, 1).name((byte) 0xE9, (byte) 0).data(4, 0, 0, 0, 0).build();
    var dump = Xwd.readDump(new ByteArrayInputStream(file), PixelLimit.DEFAULT);
    assertEquals(new WindowName("é"), dump.windowName());
  }

  @Test
  void writesOpaqueImagesExactly(@TempDir Path directory) throws IOException {
    var image = PngTest.image(31, 7, i -> 0xFF000000 | i * 77_777);
    var file = directory.resolve("a.xwd");
    Xwd.write(image, file, XwdOptions.DEFAULT.withWindowName(new WindowName("Café")));
    assertEquals(image, Xwd.read(file));
    assertEquals(new WindowName("Café"), Xwd.readDump(file, PixelLimit.DEFAULT).windowName());
  }

  @Test
  void placesTransparentPixelsOnBackground() throws IOException {
    var image = Image.of(ImageSize.of(2, 1), new int[] {0x00FFFFFF, 0x80FF0000});
    var out = new ByteArrayOutputStream();
    Xwd.write(image, out);
    Xwd.write(image, out, XwdOptions.DEFAULT.withBackground(Argb.WHITE));
    var in = new ByteArrayInputStream(out.toByteArray());
    assertArrayEquals(new int[] {0xFF000000, 0xFF800000}, Xwd.read(in).toArgbArray());
    assertArrayEquals(new int[] {0xFFFFFFFF, 0xFFFF7F7F}, Xwd.read(in).toArgbArray());
  }

  @Test
  void reportsInvalidFiles() {
    new Builder(1, 1).field(Field.VERSION, 6).fails(FormatError.UNSUPPORTED_VERSION);
    new Builder(1, 1).field(Field.VERSION, 0x0D0A1A0A).fails(FormatError.NOT_RECOGNIZED);
    new Builder(1, 1).fails(FormatError.TRUNCATED);
    new Builder(0, 1).fails(FormatError.INVALID_HEADER);
    new Builder(1, -1).fails(FormatError.TOO_LARGE); // The field is unsigned.
    new Builder(Width.MAX + 1, 1).fails(FormatError.TOO_LARGE);
    byte[] longName = new byte[XwdOptions.MAX_NAME_BYTES + 2]; // One too many, and the NUL.
    new Builder(1, 1).name(longName).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).field(Field.FORMAT, 3).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).field(Field.DEPTH, 33).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).field(Field.X_OFFSET, -1).fails(FormatError.INVALID_HEADER);
    new Builder(10, 1)
        .format(PixmapFormat.XY_BITMAP, 1, 1)
        .field(Field.X_OFFSET, Integer.MAX_VALUE - 2)
        .field(Field.BYTES_PER_LINE, 1 << 28)
        .fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).field(Field.BYTE_ORDER, 2).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).field(Field.BITS_PER_PIXEL, 12).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).field(Field.BYTES_PER_LINE, 3).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).field(Field.VISUAL, 6).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).masks(0xFF00FF, 0, 0).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1).masks(0, 0, 0).data(4, 0, 0, 0, 0).fails(FormatError.INVALID_HEADER);
    new Builder(1, 1)
        .visual(VisualClass.PSEUDO_COLOR)
        .data(4, 0, 0, 0, 0)
        .fails(FormatError.INVALID_COLORMAP);
    new Builder(1, 1)
        .visual(VisualClass.STATIC_GRAY)
        .data(4, 0, 0, 0, 0)
        .fails(FormatError.UNSUPPORTED_FEATURE);
    new Builder(10_000, 10_000).fails(FormatError.TOO_LARGE);
    new Builder(1, 1).field(Field.BYTES_PER_LINE, Integer.MAX_VALUE).fails(FormatError.TOO_LARGE);
    new Builder(1, Height.MAX)
        .format(PixmapFormat.XY_PIXMAP, 32, 1)
        .field(Field.BYTES_PER_LINE, Integer.MAX_VALUE)
        .fails(FormatError.TOO_LARGE);
  }

  /// Narrow images with many planes need far more bytes than pixels.
  @Test
  void acceptsPaddedPlanesAtThePixelLimit() throws IOException {
    byte[] file =
        new Builder(1, Height.MAX)
            .format(PixmapFormat.XY_PIXMAP, 24, 1)
            .data(4, new int[Height.MAX * 24 * 4])
            .build();
    var image = Xwd.read(new ByteArrayInputStream(file), new PixelLimit(Height.MAX));
    assertEquals(ImageSize.of(1, Height.MAX), image.size());
  }

  @Test
  void roundTripsTheLongestName() throws IOException {
    var image = PngTest.image(1, 1, _ -> -1);
    var name = new WindowName("a".repeat(XwdOptions.MAX_NAME_BYTES));
    var out = new ByteArrayOutputStream();
    Xwd.write(image, out, XwdOptions.DEFAULT.withWindowName(name));
    assertEquals(name, Xwd.readDump(new ByteArrayInputStream(out.toByteArray())).windowName());
    var tooLong = new WindowName("é".repeat(XwdOptions.MAX_NAME_BYTES / 2 + 1));
    assertThrows(IllegalArgumentException.class, () -> XwdOptions.DEFAULT.withWindowName(tooLong));
  }

  @Test
  void decodesTwoBitPixelsAndMirrored32BitUnits() throws IOException {
    var file =
        new Builder(4, 1)
            .format(PixmapFormat.Z_PIXMAP, 2, 2)
            .visual(VisualClass.STATIC_GRAY)
            .order(MSB, 8, MSB);
    file.data(1, 0b00_01_10_11);
    assertArrayEquals(new int[] {0xFF000000, 0xFF555555, 0xFFAAAAAA, 0xFFFFFFFF}, file.pixels());
    int[] expected = new int[32];
    Arrays.fill(expected, 0xFF000000);
    expected[0] = 0xFFFFFFFF;
    var bitmap =
        new Builder(32, 1)
            .format(PixmapFormat.XY_BITMAP, 1, 1)
            .visual(VisualClass.STATIC_GRAY);
    assertArrayEquals(expected, bitmap.order(LSB, 32, MSB).data(4, 0, 0, 0, 0x80).pixels());
    assertArrayEquals(expected, bitmap.order(MSB, 32, LSB).data(4, 0, 0, 0, 1).pixels());
  }

  @Test
  void leavesStreamsOpen() throws IOException {
    var written = new ByteArrayOutputStream();
    var out =
        new FilterOutputStream(written) {
          @Override
          public void close() {
            throw new AssertionError("closed");
          }
        };
    var image = PngTest.image(3, 2, i -> 0xFF000000 | i);
    Xwd.write(image, out);
    var in =
        new FilterInputStream(new ByteArrayInputStream(written.toByteArray())) {
          @Override
          public void close() {
            throw new AssertionError("closed");
          }
        };
    XwdToPng.convert(in, out);
  }

  /// Damaged files may still decode, but must never cause anything but an ImageFormatException.
  @Test
  void survivesTruncationAndDamage() throws IOException {
    byte[] file = new Builder(2, 2).color(0, 1, 2, 3).data(8, new int[16]).build();
    for (int length = 0; length < file.length; length++) {
      byte[] part = Arrays.copyOf(file, length);
      assertThrows(ImageFormatException.class, () -> decode(part));
    }
    for (int i = 0; i < HEADER_LENGTH; i++) {
      for (int value : new int[] {0, 1, 2, 7, 0x20, 0x7F, 0x80, 0xFF}) {
        byte[] damaged = file.clone();
        damaged[i] = (byte) value;
        try {
          decode(damaged);
        } catch (ImageFormatException _) {
          // Expected for most values.
        }
      }
    }
  }

  @Test
  void convertsToPng(@TempDir Path directory) throws IOException {
    var image = PngTest.image(8, 4, i -> 0xFF000000 | i * 5_000);
    var xwd = directory.resolve("a.xwd");
    var png = directory.resolve("a.png");
    Xwd.write(image, xwd);
    XwdToPng.convert(xwd, png);
    assertEquals(image, Png.read(png));

    XwdToPng.convert(xwd, png, it -> it.scale(Percent.of(50)).grayscale());
    assertEquals(image.scale(Percent.of(50)).grayscale(), Png.read(png));

    var out = new ByteArrayOutputStream();
    XwdToPng.convert(new ByteArrayInputStream(Files.readAllBytes(xwd)), out);
    assertEquals(image, Png.read(new ByteArrayInputStream(out.toByteArray())));

    // Invalid input must not touch the output.
    byte[] before = Files.readAllBytes(png);
    assertThrows(ImageFormatException.class, () -> XwdToPng.convert(png, png));
    assertArrayEquals(before, Files.readAllBytes(png));
  }
}
