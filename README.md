# xwd4j

[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

Reads and writes XWD (X11 window dump) and PNG images in pure Java 25. The main use is turning a
screenshot taken with `xwd` into a PNG file, optionally resized or with fewer colours.

The library has no dependencies and uses only the `java.base` module. It needs neither ImageIO nor
`BufferedImage`.

```java
XwdToPng.convert(Path.of("screen.xwd"), Path.of("screen.png"));
```

## Getting started

Requires Java 25 or later.

Gradle:

```kotlin
dependencies {
    implementation("io.github.pertyjons:xwd4j:0.1.0")
}
```

Maven:

```xml
<dependency>
    <groupId>io.github.pertyjons</groupId>
    <artifactId>xwd4j</artifactId>
    <version>0.1.0</version>
</dependency>
```

> Version 0.1.0 is not released yet. Until then, run `./gradlew publishToMavenLocal`, add
> `mavenLocal()` to your repositories and use version `0.1.0-SNAPSHOT`.

Projects with a `module-info.java` also need `requires io.github.pertyjons.xwd4j;`.

Take a screenshot with `xwd -root -silent -out screen.xwd`. On Wayland, `xwd` normally sees only
windows that run through XWayland, not the whole desktop.

## Transformations

Each method on `Image` returns an image and leaves the original unchanged, so calls can be chained:

```java
Image image = Xwd.read(Path.of("screen.xwd"));
Image small = image.scale(Percent.of(50)).grayscale().reduceColors(ColorCount.of(16));
Png.write(small, Path.of("small.png"));
```

They also work directly in a conversion:

```java
XwdToPng.convert(xwd, png, image -> image.fitWithin(ImageSize.of(1280, 720)));
```

| Method | Result |
| --- | --- |
| `crop(Region)` | Cuts out a rectangle, for example `Region.of(100, 50, 800, 600)` |
| `resize(ImageSize)` | Exact size in pixels. The proportions may change. |
| `resizeToWidth(Width)`, `resizeToHeight(Height)` | One side in pixels, same proportions |
| `fitWithin(ImageSize)` | Shrinks to fit, same proportions. Never enlarges. |
| `scale(Percent)` | Scales both sides |
| `grayscale()` | Shades of grey |
| `reduceColors(ColorCount)` | At most 2-256 representative colours, computed from the image |
| `toBitmap()` | Pure black and white. `toBitmap(Threshold, Dithering)` gives more control. |
| `flatten(Argb)` | Replaces transparency with a background colour |

- **Order matters.** Crop first, so that later steps have less to do. Resize before reducing
  colours, because resizing blends pixels into new colours.
- **Resampling.** The default averages pixels when shrinking, which keeps text readable, and
  interpolates when enlarging. Pass a `Resampling` to `resize` or `scale` to
  choose, for example `NEAREST` for hard edges.
- **Dithering.** Pass `Dithering.FLOYD_STEINBERG` to `reduceColors` or `toBitmap` for photos and
  gradients. The default keeps flat areas flat and usually gives smaller files.

## Settings

`PngOptions` and `XwdOptions` are immutable. Start from the default and change what you need:

```java
var options = PngOptions.DEFAULT.withCompression(CompressionLevel.SMALLEST);
Png.write(image, Path.of("small.png"), options);
```

## Base64

`PngBase64` converts an image to PNG as Base64 text and back, for example to send it in JSON:

```java
String text = PngBase64.encode(image);
Image copy = PngBase64.decode(text);
```

Use `toDataUri` for HTML and CSS. It adds the `data:image/png;base64,` prefix:

```java
String html = "<img alt='Screenshot' src='" + PngBase64.toDataUri(image) + "'>";
String css = "background-image: url(" + PngBase64.toDataUri(image) + ");";
```

`decode` ignores line breaks. It expects only the Base64 text, so remove any such prefix first.

## Formats

**XWD.** Reads version 7 files in every pixel layout, byte order and visual class. X10 dumps
(version 6) are not supported. Writes 24-bit true colour. Use `Xwd.readDump` for the header, window
name and colour map.

**PNG.** Reads every colour type and bit depth, with or without interlacing. Metadata such as gamma
and colour profiles is ignored. The writer picks a compact lossless colour type, such as a palette
or grey, so fewer colours normally give a smaller file.

Limits to know about:

- Pixels have 8 bits per channel. 16-bit PNG and 30-bit XWD files are rounded when read.
- XWD does not say where alpha is stored, so images read from XWD are opaque. When writing XWD,
  transparent pixels are placed on black, or on another colour set in `XwdOptions`.
- Images can be at most 16,384 pixels on each side, enough for four 4K screens side by side.
- Readers accept up to 50 megapixels. Pass a `PixelLimit` to change that, up to 100 megapixels.
- Window names in XWD files can be at most 4096 bytes.

## Errors

A malformed or unsupported file gives an `ImageFormatException`, which is an `IOException`. Its
`error()` is an enum. Keep a `default` branch in your `switch`, because later versions may add
errors:

```java
try {
  image = Xwd.read(file);
} catch (ImageFormatException e) {
  switch (e.error()) {
    case NOT_RECOGNIZED -> log("Not an XWD file");
    case TRUNCATED -> log("The file is incomplete");
    default -> log("The file is damaged or not supported");
  }
}
```

`e.error().description()` explains the error in one sentence, and `e.getMessage()` adds the details.

To use [`Result`](https://github.com/pertyjons/result) instead, wrap the call:
`Result.ofCallable(() -> Png.read(path))`.

Streams passed to the library are never closed by it, and are left just after the image.

## Building

```text
./gradlew build   # compile, lint, test, Javadoc and jars
```

`xwd4j/src/test/resources/generate-fixtures.sh` recreates the test images with ImageMagick 7,
except the `real-*` files, which were taken with `xwd` itself. Coding rules are in
[AGENTS.md](AGENTS.md).

### Releasing

1. Set `version` in `gradle.properties` to the release version without `-SNAPSHOT`.
2. Update the version in this README, and remove the note about unreleased versions if it is there.
3. Move the unreleased changes in `CHANGELOG.md` to a dated entry for the version.
4. Commit and push, and wait for the `build` workflow to pass.
5. Create a GitHub release with the tag `v<version>`. The `publish` workflow checks that the tag and
   version match, then builds, signs and publishes to Maven Central.
6. Set `version` to the next `-SNAPSHOT`.

The workflow needs the secrets `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY` and
`SIGNING_KEY_PASSWORD`.

## Versions

Changes are listed in [CHANGELOG.md](CHANGELOG.md). The API is not yet stable and may change in any
0.x release.

## License

[Apache License, Version 2.0](LICENSE)
