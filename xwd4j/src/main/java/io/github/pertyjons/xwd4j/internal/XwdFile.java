package io.github.pertyjons.xwd4j.internal;

import io.github.pertyjons.xwd4j.ChannelMask;
import io.github.pertyjons.xwd4j.FormatError;
import io.github.pertyjons.xwd4j.ImageFormatException;
import io.github.pertyjons.xwd4j.PixelLimit;
import io.github.pertyjons.xwd4j.PixmapFormat;
import io.github.pertyjons.xwd4j.RgbChannel;
import io.github.pertyjons.xwd4j.VisualClass;
import io.github.pertyjons.xwd4j.WindowGeometry;
import io.github.pertyjons.xwd4j.XwdColor;
import io.github.pertyjons.xwd4j.XwdHeader;
import io.github.pertyjons.xwd4j.XwdOptions;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/// The four parts of an XWD file. The byte arrays are kept as they were read, so that writing them
/// again gives an identical file. Treat them as read-only.
///
/// @param header parsed header
/// @param name window name with its terminating NUL
/// @param colormap colour map entries of 12 bytes each
/// @param data image data
public record XwdFile(XwdHeader header, byte[] name, byte[] colormap, byte[] data) {
  private static final int HEADER_LENGTH = 100;
  private static final int COLOR_LENGTH = 12;
  private static final int VERSION = 7;
  private static final int X10_VERSION = 6;

  /// The header length and the version, which are read before the other fields.
  private static final int START_LENGTH = 2 * Integer.BYTES;

  private static final int COLOR_COUNT_OFFSET = 76;

  // Positions within a colour map entry.
  private static final int RED_OFFSET = 4;
  private static final int GREEN_OFFSET = 6;
  private static final int BLUE_OFFSET = 8;
  private static final int FLAGS_OFFSET = 10;

  private static final int MAX_NAME = XwdOptions.MAX_NAME_BYTES + 1; // With the terminating NUL.

  /// Room in each row for padding, enough for 128 bytes in each of 32 bit planes.
  private static final long ROW_PADDING = 4096;

  private static final int MAX_COLORS = 1 << 16;

  /// Generous, since a pixel is at most four bytes. Bit planes and padding can need more.
  private static final long MAX_PIXEL_BYTES = 8;

  /// The largest array that all Java virtual machines can create.
  private static final int MAX_ARRAY = Integer.MAX_VALUE - 8;

  /// Reads one file and leaves the stream just after it.
  ///
  /// @param in the stream, which stays open
  /// @param limit largest accepted image
  /// @return the parts of the file
  /// @throws IOException if reading fails or the file is invalid
  public static XwdFile read(InputStream in, PixelLimit limit) throws IOException {
    var input = new BinaryInput(in);
    var start = ByteBuffer.wrap(input.bytes(START_LENGTH, "XWD header")); // Always big-endian.
    int headerLength = start.getInt();
    int version = start.getInt();
    if (version == X10_VERSION) {
      throw new ImageFormatException(
          FormatError.UNSUPPORTED_VERSION,
          "X10 window dump, version " + X10_VERSION + ". Only version " + VERSION + " works");
    }
    if (version != VERSION) {
      throw new ImageFormatException(
          FormatError.NOT_RECOGNIZED, "Not an X11 window dump, version field is " + version);
    }
    if (headerLength < HEADER_LENGTH || headerLength > HEADER_LENGTH + MAX_NAME) {
      throw invalidHeader("Invalid header length " + Integer.toUnsignedString(headerLength));
    }

    var fields = ByteBuffer.wrap(input.bytes(HEADER_LENGTH - START_LENGTH, "XWD header"));
    // The number of colours is the only field that is not kept in XwdHeader.
    int colors = fields.getInt(COLOR_COUNT_OFFSET - START_LENGTH);
    var header = parseHeader(fields, limit);
    long padding = ROW_PADDING * header.size().height().value();
    long maxData = Math.min(MAX_ARRAY, MAX_PIXEL_BYTES * limit.value() + padding);
    if (header.imageDataLength() > maxData) {
      throw new ImageFormatException(
          FormatError.TOO_LARGE,
          "Image data is " + header.imageDataLength() + " bytes, expected at most " + maxData);
    }
    if (colors < 0 || colors > MAX_COLORS) {
      throw new ImageFormatException(
          FormatError.INVALID_COLORMAP,
          "Unreasonable number of colours: " + Integer.toUnsignedString(colors));
    }
    byte[] name = input.bytes(headerLength - HEADER_LENGTH, "Window name");
    byte[] colormap = input.bytes(colors * COLOR_LENGTH, "Colour map");
    byte[] data = input.bytes((int) header.imageDataLength(), "Image data");
    return new XwdFile(header, name, colormap, data);
  }

  private static XwdHeader parseHeader(ByteBuffer in, PixelLimit limit)
      throws ImageFormatException {
    try {
      int format = in.getInt();
      var pixmapFormat =
          PixmapFormat.fromCode(format)
              .orElseThrow(() -> invalidHeader("Unknown pixmap format " + format));
      int depth = in.getInt();
      long width = Integer.toUnsignedLong(in.getInt());
      long height = Integer.toUnsignedLong(in.getInt());
      var size = Dimensions.check(width, height, limit);
      int xOffset = in.getInt();
      var byteOrder = byteOrder(in.getInt());
      int bitmapUnit = in.getInt();
      var bitOrder = byteOrder(in.getInt());
      int bitmapPad = in.getInt();
      int bitsPerPixel = in.getInt();
      int bytesPerLine = in.getInt();
      int visual = in.getInt();
      var visualClass =
          VisualClass.fromCode(visual)
              .orElseThrow(() -> invalidHeader("Unknown visual class " + visual));
      var red = new ChannelMask(in.getInt());
      var green = new ChannelMask(in.getInt());
      var blue = new ChannelMask(in.getInt());
      long bitsPerRgb = Integer.toUnsignedLong(in.getInt());
      long colormapEntries = Integer.toUnsignedLong(in.getInt());
      in.getInt(); // Number of colours, read separately.
      var window =
          new WindowGeometry(
              Integer.toUnsignedLong(in.getInt()),
              Integer.toUnsignedLong(in.getInt()),
              in.getInt(),
              in.getInt(),
              Integer.toUnsignedLong(in.getInt()));
      return new XwdHeader(
          pixmapFormat, depth, size, xOffset, byteOrder, bitmapUnit, bitOrder, bitmapPad,
          bitsPerPixel, bytesPerLine, visualClass, red, green, blue, bitsPerRgb, colormapEntries,
          window);
    } catch (IllegalArgumentException e) {
      // The value types hold the rules, so their messages explain what is wrong with the file.
      throw new ImageFormatException(FormatError.INVALID_HEADER, String.valueOf(e.getMessage()), e);
    }
  }

  private static ByteOrder byteOrder(int code) throws ImageFormatException {
    return switch (code) {
      case 0 -> ByteOrder.LITTLE_ENDIAN;
      case 1 -> ByteOrder.BIG_ENDIAN;
      default -> throw invalidHeader("Unknown byte or bit order " + code);
    };
  }

  /// Writes the complete file.
  ///
  /// @param out the stream, which stays open
  /// @throws IOException if writing fails
  public void write(OutputStream out) throws IOException {
    out.write(preamble(header, name, colormap));
    out.write(data);
  }

  /// Everything before the image data.
  static byte[] preamble(XwdHeader header, byte[] name, byte[] colormap) {
    var window = header.window();
    return ByteBuffer.allocate(HEADER_LENGTH + name.length + colormap.length)
        .putInt(HEADER_LENGTH + name.length)
        .putInt(VERSION)
        .putInt(header.pixmapFormat().code())
        .putInt(header.depth())
        .putInt(header.size().width().value())
        .putInt(header.size().height().value())
        .putInt(header.xOffset())
        .putInt(code(header.byteOrder()))
        .putInt(header.bitmapUnit())
        .putInt(code(header.bitmapBitOrder()))
        .putInt(header.bitmapPad())
        .putInt(header.bitsPerPixel())
        .putInt(header.bytesPerLine())
        .putInt(header.visualClass().code())
        .putInt(header.redMask().bits())
        .putInt(header.greenMask().bits())
        .putInt(header.blueMask().bits())
        .putInt((int) header.bitsPerRgb())
        .putInt((int) header.colormapEntries())
        .putInt(colormap.length / COLOR_LENGTH)
        .putInt((int) window.width())
        .putInt((int) window.height())
        .putInt(window.x())
        .putInt(window.y())
        .putInt((int) window.borderWidth())
        .put(name)
        .put(colormap)
        .array();
  }

  private static int code(ByteOrder order) {
    return order.equals(ByteOrder.BIG_ENDIAN) ? 1 : 0;
  }

  /// The parsed colour map.
  ///
  /// @return entries in file order
  public List<XwdColor> colors() {
    var in = ByteBuffer.wrap(colormap);
    return IntStream.range(0, colormap.length / COLOR_LENGTH)
        .map(i -> i * COLOR_LENGTH)
        .mapToObj(
            at ->
                new XwdColor(
                    in.getInt(at),
                    Short.toUnsignedInt(in.getShort(at + RED_OFFSET)),
                    Short.toUnsignedInt(in.getShort(at + GREEN_OFFSET)),
                    Short.toUnsignedInt(in.getShort(at + BLUE_OFFSET)),
                    channels(in.get(at + FLAGS_OFFSET))))
        .toList();
  }

  private static Set<RgbChannel> channels(byte flags) {
    return Arrays.stream(RgbChannel.values())
        .filter(channel -> (flags & channel.flag()) != 0)
        .collect(Collectors.toUnmodifiableSet());
  }

  private static ImageFormatException invalidHeader(String detail) {
    return new ImageFormatException(FormatError.INVALID_HEADER, detail);
  }
}
