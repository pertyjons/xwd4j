# xwd4j

A Java 25 library that reads and writes XWD (X11 window dump) and PNG images and applies simple
transformations. The main use is converting a screenshot taken with `xwd` to PNG.

Run `./gradlew build` before calling a change done. It compiles, lints, tests and builds Javadoc.

**Everything in the repository is in English**: code, comments, Javadoc, error messages, test data,
README, changelog, plans, other documents and commit messages. This applies whatever language the
conversation is in.

## Dependency boundaries

- The published artifact has **no dependencies**. `module-info.java` requires only `java.base`,
  which keeps ImageIO, `BufferedImage` and the rest of `java.desktop` out at compile time.
- JUnit, Error Prone and NullAway are build and test tools. They must never reach the POM or the
  Gradle module metadata. Error Prone only runs NullAway here. Its other checks are off.
- Put integrations, such as an adapter for `io.github.pertyjons:result`, in separate artifacts.
- After changing dependencies or publishing, check the generated POM and Gradle module metadata.

## Java 25 style

- **Records first** for data: newtypes, headers, chunks and other fixed values. Validate every
  component in the compact constructor. Use a `final class` for static entry points, exceptions,
  stateful work and to hide arrays, as `Image` and `XwdDump` do.
- **Public option types** are a `final class` with `DEFAULT` and `with…` methods, not a record. A new
  record component would break existing callers.
- **Newtypes** in the public API for domain values, such as `Width`, `Percent` and `ColorCount`.
  Compare them with `equals`, never `==`, and never synchronize on them, so that they can become
  value classes later. Do not allocate objects per pixel: inner loops work on primitives.
- **Enums** for closed sets of values, including error types (`FormatError`). Explain every constant
  with a `description()` value, so that the text is available at run time. Constants in public enums
  also have a Javadoc comment, so that the text appears in the API documentation. Keep the two in
  agreement.
- **Exhaustive `switch`** without `default` in the library over our own enums and sealed types, so
  that the compiler finds forgotten cases. Prefer switch expressions, record patterns and `_`.
  Examples for users keep a `default`, because public enums such as `FormatError` may grow.
- **Streams and `Gatherers`** where they make the code clearer, such as for colour maps, palettes and
  encoding candidates. Use plain loops for work done per pixel or per byte.
- **Immutable by default.** Copy arrays on the way in and out of the public API. Never expose an
  array as a component of an exported record, because `equals` would compare the reference.
  Records in `internal` may share arrays. Say so in their Javadoc and do not rely on `equals`.
- **No `null`** in the public API. Use `Optional` for return values only. Check arguments before
  opening or creating files.
- **No magic numbers.** Name limits, file offsets, masks and weights where they are used, and use
  `Pixels` for packed colours and `Byte.SIZE`, `Integer.BYTES` and the like for sizes. Leave 0, 1, 2
  and tables such as Adam7 or enum codes as they are when a name would add nothing.
- Markdown Javadoc (`///`) on all public API. Examples are `@snippet` files in `src/snippets`,
  which are compiled with the tests.
- Explicit imports, not `import module`. No preview or incubator features, no `Unsafe` and no Java
  serialization, apart from the `serialVersionUID` that exceptions need.

## Files, memory and arithmetic

- Never trust a value from a file. Check it before using it as a size, index or loop bound.
- Be explicit about byte order. Read CARD32 sizes and counts as unsigned `long`. Keep masks and pixel
  values as bit patterns in an `int`. Window positions are signed.
- Width and height never exceed 16384 (`Width.MAX`, `Height.MAX`), and images read from files respect
  `PixelLimit`. These limits keep row and buffer sizes within an `int`. Recheck the arithmetic before
  raising them.
- Do not allocate from a declared size alone. Grow as data arrives, so that a short file cannot
  reserve a large array.
- The same care applies to transformations and encoders. Temporary memory and time must stay in
  proportion to the source and target images, also for very wide and very tall ones.
- Sum over many pixels in `long` or `double`, never `float`. Resizing must keep a flat colour and its
  opacity exactly.
- Malformed input gives an `ImageFormatException` with a `FormatError`, never an unchecked
  exception. Say in the message what was found, where, and what was expected.

## Tests

- Every fixed bug gets a test that failed before the fix.
- Check the codecs against files from other programs, not only by round trips.
- Give malformed test files valid checksums, so that they reach the check being tested.

## API rules

- Close what we open, using try-with-resources. Never close a stream that the caller passed in, and
  never read past the end of the image in it.
- Keep the API small. Code in `internal` is not exported.
- No logging, hidden threads or global mutable state.
- `-Xlint:all -Werror` stays on. Suppress a warning only at the narrowest scope, with a reason.
- Add user-visible changes to `CHANGELOG.md`.
