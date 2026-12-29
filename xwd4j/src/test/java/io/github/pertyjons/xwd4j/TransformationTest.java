package io.github.pertyjons.xwd4j;

import static io.github.pertyjons.xwd4j.PngTest.image;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Arrays;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TransformationTest {
  /// A one-row opaque image from grey levels.
  private static Image grays(int... levels) {
    return image(levels.length, 1, i -> Argb.rgb(levels[i], levels[i], levels[i]).value());
  }

  private static int[] levels(Image image) {
    return IntStream.of(image.toArgbArray()).map(color -> color & 0xFF).toArray();
  }

  private static long colors(Image image) {
    return IntStream.of(image.toArgbArray()).distinct().count();
  }

  private static double average(Image image) {
    return IntStream.of(levels(image)).average().orElseThrow();
  }

  @Test
  void computesSizes() {
    var size = ImageSize.of(1920, 1080);
    assertEquals(ImageSize.of(960, 540), size.scale(Percent.of(50)));
    assertEquals(ImageSize.of(640, 360), size.withWidth(new Width(640)));
    assertEquals(ImageSize.of(640, 360), size.withHeight(new Height(360)));
    assertEquals(ImageSize.of(800, 450), size.fitWithin(ImageSize.of(800, 800)));
    assertEquals(ImageSize.of(178, 100), size.fitWithin(ImageSize.of(800, 100)));
    assertEquals(size, size.fitWithin(ImageSize.of(2000, 1080)));
    assertEquals(ImageSize.of(1, 1), ImageSize.of(3, 1).scale(Percent.of(0.1)));
    assertThrows(IllegalArgumentException.class, () -> size.scale(Percent.of(1e12)));
    // Exactly half a pixel is rounded up.
    assertEquals(ImageSize.of(7, 32), ImageSize.of(10, 45).withWidth(new Width(7)));
    assertEquals(ImageSize.of(32, 7), ImageSize.of(45, 10).withHeight(new Height(7)));
    assertEquals(ImageSize.of(32, 7), ImageSize.of(45, 10).scale(Percent.of(70)));
  }

  @Test
  void validatesNewtypes() {
    assertThrows(IllegalArgumentException.class, () -> new Width(0));
    assertThrows(IllegalArgumentException.class, () -> new Height(-1));
    assertThrows(IllegalArgumentException.class, () -> new Width(Width.MAX + 1));
    assertThrows(IllegalArgumentException.class, () -> new Height(Height.MAX + 1));
    assertThrows(IllegalArgumentException.class, () -> new PixelLimit(PixelLimit.MAX + 1));
    assertThrows(IllegalArgumentException.class, () -> new XwdColor(0, 65_536, 0, 0, Set.of()));
    assertThrows(
        NullPointerException.class,
        () -> new ImageFormatException(FormatError.TRUNCATED, "", null));
    assertThrows(NullPointerException.class, () -> PngOptions.DEFAULT.withCompression(null));
    assertThrows(IllegalArgumentException.class, () -> Percent.of(0));
    assertThrows(IllegalArgumentException.class, () -> Percent.of(Double.NaN));
    assertThrows(IllegalArgumentException.class, () -> ColorCount.of(1));
    assertThrows(IllegalArgumentException.class, () -> ColorCount.of(257));
    assertThrows(IllegalArgumentException.class, () -> Threshold.of(256));
    assertThrows(IllegalArgumentException.class, () -> new CompressionLevel(10));
    assertThrows(IllegalArgumentException.class, () -> new ChannelMask(0b101));
    assertThrows(IllegalArgumentException.class, () -> new WindowName("a\0"));
    assertThrows(IllegalArgumentException.class, () -> Argb.rgb(256, 0, 0));
    assertEquals(32, new ChannelMask(-1).width());
    assertEquals("#80010203", Argb.of(128, 1, 2, 3).toString());
  }

  @Test
  void enumsDescribeThemselves() {
    var descriptions =
        Stream.of(
                Arrays.stream(FormatError.values()).map(FormatError::description),
                Arrays.stream(Resampling.values()).map(Resampling::description),
                Arrays.stream(Dithering.values()).map(Dithering::description),
                Arrays.stream(PixmapFormat.values()).map(PixmapFormat::description),
                Arrays.stream(VisualClass.values()).map(VisualClass::description),
                Arrays.stream(RgbChannel.values()).map(RgbChannel::description))
            .flatMap(texts -> texts)
            .toList();
    assertTrue(descriptions.stream().noneMatch(String::isBlank));
    assertEquals(descriptions.size(), descriptions.stream().distinct().count());
    assertEquals(
        "TRUNCATED: The file ends too early. Header needs 8 bytes",
        new ImageFormatException(FormatError.TRUNCATED, "Header needs 8 bytes").getMessage());
  }

  @Test
  void imagesAreImmutable() {
    int[] pixels = {1, 2};
    var image = Image.of(ImageSize.of(2, 1), pixels);
    pixels[0] = 9;
    image.toArgbArray()[1] = 9;
    assertArrayEquals(new int[] {1, 2}, image.toArgbArray());
    assertThrows(IllegalArgumentException.class, () -> Image.of(ImageSize.of(3, 1), pixels));
    assertThrows(IndexOutOfBoundsException.class, () -> image.pixel(2, 0));
  }

  @Test
  void crops() {
    // Each pixel holds its own position: 5 columns and 4 rows.
    var image = image(5, 4, i -> i);
    assertEquals(
        Image.of(ImageSize.of(2, 3), new int[] {6, 7, 11, 12, 16, 17}),
        image.crop(Region.of(1, 1, 2, 3)));
    assertArrayEquals(new int[] {19}, image.crop(Region.of(4, 3, 1, 1)).toArgbArray());
    assertSame(image, image.crop(Region.of(0, 0, 5, 4)));
    assertEquals("2x3+1+1", Region.of(1, 1, 2, 3).toString());
    assertEquals(
        ImageSize.of(1, 1), image.crop(Region.of(2, 0, 2, 2)).scale(Percent.of(50)).size());
  }

  @Test
  void rejectsRegionsOutsideTheImage() {
    var image = image(5, 4, i -> i);
    assertThrows(IllegalArgumentException.class, () -> Region.of(-1, 0, 1, 1));
    assertThrows(IllegalArgumentException.class, () -> Region.of(0, 0, 0, 1));
    for (var region :
        new Region[] {
          Region.of(4, 0, 2, 1),
          Region.of(0, 3, 1, 2),
          Region.of(5, 0, 1, 1),
          Region.of(Integer.MAX_VALUE, 0, Width.MAX, 1)
        }) {
      assertThrows(IllegalArgumentException.class, () -> image.crop(region));
    }
  }

  @Test
  void resamplesHandCalculatedRows() {
    var row = grays(0, 100, 200, 40);
    var half = ImageSize.of(2, 1);
    assertArrayEquals(new int[] {50, 120}, levels(row.resize(half)));
    assertArrayEquals(new int[] {100, 40}, levels(row.resize(half, Resampling.NEAREST)));
    // 4 to 3: each target pixel covers 4/3 source pixels.
    assertArrayEquals(
        new int[] {25, 150, 80}, levels(row.resize(ImageSize.of(3, 1), Resampling.AREA)));
    assertArrayEquals(new int[] {0, 25, 75, 100}, levels(grays(0, 100).resize(ImageSize.of(4, 1))));
    assertArrayEquals(
        new int[] {0, 0, 100, 100},
        levels(grays(0, 100).resize(ImageSize.of(4, 1), Resampling.NEAREST)));
  }

  @ParameterizedTest
  @EnumSource(Resampling.class)
  void resizingKeepsFlatColors(Resampling resampling) {
    var flat = image(17, 13, _ -> 0x80A03C05);
    for (int width : new int[] {1, 5, 17, 40}) {
      for (int height : new int[] {1, 6, 13, 29}) {
        var size = ImageSize.of(width, height);
        assertEquals(image(width, height, _ -> 0x80A03C05), flat.resize(size, resampling));
      }
    }
  }

  @Test
  void shrinkingBothAxesAveragesBlocks() {
    var blocks = image(40, 20, i -> Argb.rgb(i % 40 / 10 * 20, i / 40 / 10 * 50, 9).value());
    assertEquals(
        image(4, 2, i -> Argb.rgb(i % 4 * 20, i / 4 * 50, 9).value()),
        blocks.resize(ImageSize.of(4, 2)));
  }

  /// Memory must depend on the width, not on how many rows each target row covers.
  @Test
  void squeezesTallImagesWithLittleMemory() {
    var tall = image(1000, Height.MAX, i -> 0xFF000000 | i / 1000 % 2 * 0x640064);
    assertEquals(
        image(1000, 1, _ -> 0xFF320032), tall.resize(ImageSize.of(1000, 1), Resampling.AREA));
  }

  /// Many small contributions must add up exactly, also for translucent colours.
  @Test
  void largeReductionsKeepColorAndOpacity() {
    for (int color : new int[] {0xFFFFFFFF, 0x80A03C05}) {
      var wide = image(Width.MAX, 40, _ -> color);
      assertEquals(new Argb(color), wide.resize(ImageSize.of(1, 1)).pixel(0, 0));
      var tall = image(40, Height.MAX, _ -> color);
      assertEquals(new Argb(color), tall.resize(ImageSize.of(1, 1)).pixel(0, 0));
    }
  }

  /// Blending the rows first would take billions of steps here.
  @Test
  void turnsTallImagesIntoWideOnesQuickly() {
    var tall = image(1, Height.MAX, i -> 0xFF000000 | i % 2 * 0x640064);
    var wide =
        assertTimeoutPreemptively(
            Duration.ofSeconds(5), () -> tall.resize(ImageSize.of(Width.MAX, 1)));
    assertEquals(image(Width.MAX, 1, _ -> 0xFF320032), wide);
  }

  /// Swapping the axes is only an optimization: the result must be that of the mirrored image.
  @Test
  void axisOrderDoesNotChangeTheResult() {
    var random = new Random(8);
    var tall = image(5, 90, _ -> random.nextInt());
    int[] pixels = tall.toArgbArray();
    var mirrored = image(90, 5, i -> pixels[i % 90 * 5 + i / 90]);
    for (var resampling : Resampling.values()) {
      int[] wide = tall.resize(ImageSize.of(70, 3), resampling).toArgbArray();
      assertEquals(
          image(3, 70, i -> wide[i % 3 * 70 + i / 3]),
          mirrored.resize(ImageSize.of(3, 70), resampling));
    }
  }

  @Test
  void enlargesASinglePixel() {
    for (var resampling : Resampling.values()) {
      assertEquals(
          image(6, 4, _ -> 0x40102030),
          image(1, 1, _ -> 0x40102030).resize(ImageSize.of(6, 4), resampling));
    }
  }

  @Test
  void transparentPixelsDoNotBleed() {
    var edge = Image.of(ImageSize.of(2, 1), new int[] {0xFFFF0000, 0x0000FF00});
    assertEquals(Argb.of(128, 255, 0, 0), edge.resize(ImageSize.of(1, 1)).pixel(0, 0));
  }

  @Test
  void limitsEnlargement() {
    var image = grays(1, 2);
    assertThrows(
        IllegalArgumentException.class, () -> image.resize(ImageSize.of(100_000, 100_000)));
    assertSame(image, image.scale(Percent.of(100)));
  }

  @Test
  void convertsToGray() {
    var image =
        Image.of(
            ImageSize.of(4, 1), new int[] {0xFFFF0000, 0xFF00FF00, 0x400000FF, 0xFF070707});
    assertArrayEquals(
        new int[] {0xFF363636, 0xFFB6B6B6, 0x40121212, 0xFF070707},
        image.grayscale().toArgbArray());
  }

  @Test
  void reducesColors() {
    var random = new Random(5);
    var noise = image(60, 50, _ -> 0xFF000000 | random.nextInt());
    for (var dithering : Dithering.values()) {
      for (int count : new int[] {2, 3, 16, 255, 256}) {
        var reduced = noise.reduceColors(ColorCount.of(count), dithering);
        assertEquals(count, colors(reduced));
        assertTrue(reduced.isOpaque());
        assertEquals(reduced, noise.reduceColors(ColorCount.of(count), dithering));
      }
    }
    assertEquals(noise.size(), noise.reduceColors(ColorCount.of(2)).size());
  }

  @Test
  void keepsImagesWithFewColors() {
    var image = image(10, 10, i -> 0xFF000000 | i % 16);
    assertSame(image, image.reduceColors(ColorCount.of(16)));
    assertNotEquals(image, image.reduceColors(ColorCount.of(15)));
  }

  @Test
  void reductionSeparatesClearGroups() {
    // Two tight groups: the averages are the only sensible answer.
    var image = grays(10, 12, 200, 202);
    assertArrayEquals(new int[] {11, 11, 201, 201}, levels(image.reduceColors(ColorCount.of(2))));
  }

  @Test
  void reductionKeepsGrayGrayAndTransparencyClean() {
    var ramp = image(256, 1, i -> 0xFF000000 | i * 0x010101);
    for (var dithering : Dithering.values()) {
      var reduced = ramp.reduceColors(ColorCount.of(5), dithering);
      assertEquals(reduced, reduced.grayscale());
    }
    var mixed = image(100, 1, i -> i < 50 ? i : 0xFF000000 | i * 0x020202);
    var reduced = mixed.reduceColors(ColorCount.of(8), Dithering.FLOYD_STEINBERG);
    assertEquals(Argb.TRANSPARENT, reduced.pixel(20, 0));
    assertEquals(255, reduced.pixel(99, 0).alpha());
  }

  @Test
  void reductionKeepsTransparentPixelsTransparent() {
    // One nearly invisible white pixel must not pull the others towards white.
    int[] pixels = new int[1001];
    pixels[400] = 0x01FFFFFF;
    Arrays.fill(pixels, 401, pixels.length, 0x40000000);
    var image = Image.of(ImageSize.of(pixels.length, 1), pixels);
    var reduced = image.reduceColors(ColorCount.of(2));
    assertEquals(Argb.TRANSPARENT, reduced.pixel(0, 0));
    assertEquals(new Argb(0x40000000), reduced.pixel(1000, 0));
  }

  @Test
  void flattens() {
    var image = Image.of(ImageSize.of(2, 1), new int[] {0x00FFFFFF, 0x80FF0000});
    assertArrayEquals(new int[] {0xFFFFFFFF, 0xFFFF7F7F}, image.flatten(Argb.WHITE).toArgbArray());
    assertThrows(IllegalArgumentException.class, () -> image.flatten(Argb.TRANSPARENT));
  }

  @Test
  void convertsToBitmap() {
    assertArrayEquals(new int[] {0, 0, 255, 255}, levels(grays(0, 127, 128, 255).toBitmap()));
    assertArrayEquals(
        new int[] {0, 255}, levels(grays(9, 10).toBitmap(Threshold.of(10), Dithering.NONE)));
    // Transparent means paper, which is white.
    assertEquals(Argb.WHITE, image(1, 1, _ -> 0).toBitmap().pixel(0, 0));
  }

  @Test
  void ditheringKeepsAverageBrightness() {
    var gray = image(64, 64, _ -> 0xFF404040);
    assertEquals(0, average(gray.toBitmap()));
    var dithered = gray.toBitmap(Threshold.MIDDLE, Dithering.FLOYD_STEINBERG);
    assertEquals(2, colors(dithered));
    assertEquals(0x40, average(dithered), 3);
  }

  @Test
  void chainsLeaveTheOriginalUnchanged() {
    var original = image(20, 10, i -> 0xFF000000 | i * 54_321);
    int[] before = original.toArgbArray();
    var result =
        original
            .resizeToWidth(new Width(10))
            .grayscale()
            .reduceColors(ColorCount.of(4))
            .fitWithin(ImageSize.of(100, 100));
    assertEquals(ImageSize.of(10, 5), result.size());
    assertEquals(4, colors(result));
    assertArrayEquals(before, original.toArgbArray());
  }
}
