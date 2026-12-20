# Third-party notices

MosaicGenerator uses FasterXML Jackson for native JSON serialization and parsing (Apache License 2.0):

- `com.fasterxml.jackson.core:jackson-annotations:2.21`
- `com.fasterxml.jackson.core:jackson-core:2.21.9`
- `com.fasterxml.jackson.core:jackson-databind:2.21.9`

Upstream: https://github.com/FasterXML/jackson ; release: https://github.com/FasterXML/jackson/wiki/Jackson-Release-2.21.9 . The three unmodified JARs and extracted license/notice files were recovered from GlitchLab-Final-Distribution.zip. The SHA-256 manifest is copied from that distribution; binary identity with that reference is verified, not a fresh upstream signature verification. Keep `dist/lib/` beside the library JAR and retain `licenses/` with redistribution. Jackson classes are not shaded into MosaicGenerator. The POM declares Databind 2.21.9 and resolves the corresponding transitive libraries. See the root README.md (Mathematical and source provenance) for algorithm/data attribution and outstanding historical data rights.

## Optional native video tools

FFmpeg/FFprobe are caller-installed external executables, not distributed in this archive or linked as Java dependencies. Consult the licenses of the installed build and codecs (https://ffmpeg.org/legal.html). The native command contracts use the official FFmpeg manuals identified in the root README.md. Process management adapts owner-supplied Glitch Lab code as identified in the provenance register; no recipe-specific scheduling is reused. Jackson runtime and original licenses are unchanged.

The sequential decoder uses the official FFmpeg `scdet`, `metadata` and `settb` filter contracts; FFprobe provides per-frame metadata. Original native binaries are not bundled. CLI output-management and guided input principles were reviewed in the owner-supplied Glitch Lab distribution; no recipe scheduling was reused.
