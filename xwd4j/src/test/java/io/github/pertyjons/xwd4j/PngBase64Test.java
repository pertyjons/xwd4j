package io.github.pertyjons.xwd4j;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class PngBase64Test {
  /// A 2x1 PNG with a red and a blue pixel, written by ImageMagick and encoded by `base64`.
  private static final String RED_BLUE =
      "iVBORw0KGgoAAAANSUhEUgAAAAIAAAABCAIAAAB7QOjdAAAAD0lEQVQI12P4z8DAwPAfAAcAAf921adg"
          + "AAAAAElFTkSuQmCC";

  private static void assertFails(FormatError error, String text) {
    var e = assertThrows(ImageFormatException.class, () -> PngBase64.decode(text));
    assertEquals(error, e.error(), e.getMessage());
  }

  @Test
  void decodesTextFromOtherPrograms() throws IOException {
    var image = PngBase64.decode(RED_BLUE);
    assertArrayEquals(new int[] {0xFFFF0000, 0xFF0000FF}, image.toArgbArray());
  }

  @Test
  void encodesTheSameBytesAsPng() throws IOException {
    // Different sizes give all three kinds of padding.
    for (int width = 1; width <= 12; width++) {
      var image = PngTest.image(width, 3, i -> 0x80000000 | i * 99_999);
      var file = new ByteArrayOutputStream();
      Png.write(image, file);
      var text = PngBase64.encode(image);
      assertArrayEquals(file.toByteArray(), Base64.getDecoder().decode(text));
      assertEquals(image, PngBase64.decode(text));
    }
  }

  @Test
  void appliesOptions() throws IOException {
    var image = PngTest.image(50, 50, i -> 0xFF000000 | i * 7);
    var options = PngOptions.DEFAULT.withCompression(new CompressionLevel(0));
    var stored = PngBase64.encode(image, options);
    assertEquals(image, PngBase64.decode(stored));
    assertFalse(stored.length() <= PngBase64.encode(image).length());
    assertFalse(PngBase64.encode(image).contains("\n"));
  }

  @Test
  void createsDataUris() throws IOException {
    var image = PngBase64.decode(RED_BLUE);
    assertEquals("data:image/png;base64," + PngBase64.encode(image), PngBase64.toDataUri(image));
    var options = PngOptions.DEFAULT.withCompression(new CompressionLevel(0));
    assertEquals(
        "data:image/png;base64," + PngBase64.encode(image, options),
        PngBase64.toDataUri(image, options));
  }

  @Test
  void ignoresWhiteSpaceAndMissingPadding() throws IOException {
    var expected = PngBase64.decode(RED_BLUE);
    var wrapped = " " + RED_BLUE.replaceAll("(.{20})", "$1\r\n\t") + "\n";
    assertEquals(expected, PngBase64.decode(wrapped));
    for (int width = 1; width <= 3; width++) {
      var image = PngTest.image(width, 1, i -> i);
      assertEquals(image, PngBase64.decode(PngBase64.encode(image).replace("=", "")));
    }
  }

  @Test
  void reportsInvalidText() {
    assertFails(FormatError.INVALID_BASE64, "not base64!");
    assertFails(FormatError.INVALID_BASE64, "data:image/png;base64," + RED_BLUE);
    assertFails(FormatError.INVALID_BASE64, "A");
    assertFails(FormatError.NOT_RECOGNIZED, "");
    assertFails(FormatError.NOT_RECOGNIZED, "R0lGODlhAQABAA==");
    assertFails(FormatError.TRUNCATED, RED_BLUE.substring(0, 40));
    var e =
        assertThrows(
            ImageFormatException.class, () -> PngBase64.decode(RED_BLUE, new PixelLimit(1)));
    assertEquals(FormatError.TOO_LARGE, e.error());
  }
}
