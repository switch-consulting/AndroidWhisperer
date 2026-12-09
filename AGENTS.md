# Project Development & Coding Guidelines

## Java Code Style Rules
- **Null Checks**: Do NOT add explicit runtime null checks (e.g. `if (arg == null)`) for parameters or return values that are annotated with `@NonNull`. Rely on the `@NonNull` annotations and static analysis tools.
