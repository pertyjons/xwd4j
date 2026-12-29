package io.github.pertyjons.xwd4j;

import static java.util.Objects.requireNonNull;

import java.io.IOException;
import java.io.Serial;

/// Thrown when a file is malformed, unsupported or too large. Other I/O failures, such as a missing
/// file, are ordinary [IOException]s.
///
/// {@snippet file="ConvertExample.java" region="errors"}
public final class ImageFormatException extends IOException {
  @Serial private static final long serialVersionUID = 1L;

  /// What went wrong.
  private final FormatError error;

  /// Creates an exception.
  ///
  /// @param error the kind of failure
  /// @param detail what was found and expected
  public ImageFormatException(FormatError error, String detail) {
    requireNonNull(error, "error");
    super(error + ": " + error.description() + ". " + requireNonNull(detail, "detail"));
    this.error = error;
  }

  /// Creates an exception with a cause.
  ///
  /// @param error the kind of failure
  /// @param detail what was found and expected
  /// @param cause the underlying failure
  public ImageFormatException(FormatError error, String detail, Throwable cause) {
    this(error, detail);
    initCause(requireNonNull(cause, "cause"));
  }

  /// The kind of failure.
  ///
  /// @return the error type. A `switch` on it should have a `default` branch, because later
  ///     versions may add errors.
  public FormatError error() {
    return error;
  }
}
