# NOTICE
This is a personal project. While I was involved in the architectural design of this project, it is true that large parts of the code are AI-generated (GPT) due to time constraints.

I have taken effort into making sure that all sources are cited, all example images are under CC0 license, the developer guide is helpful/accurate, etc., but I cannot vouch that there aren't missing attributions, unknown errors, or even mistakes/misattributions. It is use at your own risk, with no promises/statements/gurantees of anything from me. If anyone sees this and discovers an error/something they think should be fixed or changed, let me know! While this is not a perfect project, or my ideal one, I did put effort into this and I do care. Thanks for reading!

# Example Output
<p align="center">
  <img src="MosaicGeneratorComparison.png" alt= "MosaicGenerator Example Image" />
</p>


# MosaicGenerator

Java 21 · 0.1.2 · Streamlined source edition

Generate mosaics from images, edit native designs, compare generators, prepare fabrication outputs and process video. Open the entire extracted project as a Maven project. **Sample images are included in input/.**

## Contents

- [Run the CLI](#run-the-cli)
- [CLI and file API paths](#cli-versus-file-api-paths)
- [Functionality and developer reference](#functionality-and-developer-reference)
- [Third-party notices](#third-party-notices)
- [Media credits](#media-credits)
- [Developer guide](#developer-guide) · [method index](#method-index)
- [Mathematical and source provenance](#mathematical-and-source-provenance)
- [Distribution rights](#distribution-rights)

## Run the CLI

- **IntelliJ IDEA:** open the folder containing `pom.xml`, select JDK 21, and run `mosaic.app.Main`. The working directory is the project folder (`$PROJECT_DIR$`); no command-line arguments are required.
- **Terminal:** run `mvn package` with JDK 21; then `java -jar target/mosaic-generator-0.1.2.jar` from the project folder. Maven may download its dependencies.

Choose **1** (generate mosaic), select a listed image (for example a.jpg), decline advanced controls, choose **2** (tiles), then accept the suggested rows or enter your own. Decline material assignment and both optional reports for a basic preview. The CLI creates output/ after the job succeeds. Open `output/design/preview.png`. Keep the original image and native design.json for subsequent operations and resampling. Tile-grid SVG is a read-only grid outline; for supported editable shared boundaries retain the original native JSON.

## CLI versus file API paths

The CLI lists eligible immediate regular files only in input/ (no recursive searches or arbitrary path prompts). Add or remove your own images in that folder. The program creates a missing input/ automatically. It refuses linked or redirected input/output directories and linked input files, including paths that resolve outside the intended directory. Prior-output validation also rejects linked directories before descending into them. Paths displayed for project files and recovery locations are relative to the actual working directory. Internally Java NIO still resolves real paths for identity and safe publication. This is a project-relative policy, not an OS security sandbox against concurrent hostile filesystem changes or external native tools.

Reserve output/ for CLI results; confirming replacement may remove its previous contents. The CLI stages a new job privately and only replaces a marked prior output after success. Backups and recovery locations are reported relative to the project. Move results you want to retain elsewhere, and use a different directory for programmatic examples.

The **core API** is memory-only and needs no paths. The **file API** (mosaic.app.DesignFiles and MosaicApplication) accepts relative Java `Path` values, such as `Path.of("input/a.jpg")`, or absolute paths. Relative paths resolve from the caller’s JVM working directory and are not restricted to the CLI directories. Explicit-path exports require an existing destination parent and follow the documented no-overwrite or explicit replacement contracts. No CLI restriction has been imposed on these APIs.

## Functionality and developer reference

- **Video:** install FFmpeg and FFprobe separately; add them to PATH or set JVM properties mosaic.ffmpeg and mosaic.ffprobe. Automatic scene thresholds are greater than zero and at most 100 percent. Long exports require deliberate frame and deadline budgets.
- **Editing and persistence:** native JSON is the authoritative editable design. SVG import supports the exported editable shared-boundary constructs; keep the original JSON. Retain the original image for source-aware refinement or resampling.
- **Fabrication:** positive grout is limited to implicit grids. Check physical scale and fit before relying on any cutting template.
- **Developer guide:** [Developer guide](#developer-guide) and [method index](#method-index) explain the implemented mathematics, image and video workflows, APIs, validation and failure contracts. Mathematical, dependency and media provenance are also consolidated in this README.

**Generate:** Both simple and advanced modes write `design.json`, `editable.svg` and `preview.png`. Advanced mode additionally offers geometry refinement. After generation, either mode can assign materials or generate a virtual palette; assignments are retained in native JSON. Two independent prompts offer **Export used-material palette (CSV)?** and **Export fabrication plans and templates?**; both default to No.

**Compare:** Choose menu 3 to produce `output/comparison/comparison.png` with the original and eight labeled variants: Tile Generator, Rectangle Generator, Triangulation Generator, Triangulation Generator + Curved refinement, Irregular Generator, and Irregular Generator + Straight, Curved or Flowing refinement. Every variant has a separate design/preview bundle. All four refined variants start independently from their corresponding unrefined base and retain its piece count; this may take longer than generating one mosaic. Historical modes that share the same modern operation appear only once.

**Palette:** Choose Yes to write `output/palette/palette.csv`. The report contains actual assigned materials only, with catalog/material identifiers, display name, product code, RGB and ARGB hex, piece count, total nominal and net cutting area (mm²), and piece IDs. Unused colors are excluded and unassigned pieces are listed separately with blank identifiers and hex values. Choose a finished mosaic width (default 300 mm); palette-only reports use zero grout and no omissions. When fabrication is also selected, both reports share its scale, grout and omissions.

**Fabrication:** Choose Yes during generation to write `output/fabrication/` alongside the native design. Physical outputs include layout, inventory and optional individual cutting templates, stock sheets and tile assembly blueprints. Positive grout is available only for an implicit tile grid. If a requested grout gap consumes a narrow edge tile (possible with a clipped grid), fabrication rejects the job rather than silently removing the tile. Choose a smaller gap, adjust grid settings, or explicitly omit the unwanted piece. To prepare fabrication after generation instead, copy the saved native `output/design/design.json` into `input/` and choose menu 4. Selected reports and the native design publish as one job; a failure leaves any prior output intact.

## Third-party notices

MosaicGenerator uses FasterXML Jackson for native JSON serialization and parsing (Apache License 2.0):

- `com.fasterxml.jackson.core:jackson-annotations:2.21`
- `com.fasterxml.jackson.core:jackson-core:2.21.9`
- `com.fasterxml.jackson.core:jackson-databind:2.21.9`

Upstream: https://github.com/FasterXML/jackson ; release: https://github.com/FasterXML/jackson/wiki/Jackson-Release-2.21.9 . The exact versions declared in the POM are kept as separate runtime libraries. Retain the corresponding licenses and notices under `licenses/`; see [mathematical and source provenance](#mathematical-and-source-provenance) for algorithm and data attribution.

### Optional native video tools

FFmpeg/FFprobe are caller-installed external executables, not distributed in this archive or linked as Java dependencies. Consult the licenses of the installed build and codecs (https://ffmpeg.org/legal.html). The native command contracts use the official FFmpeg manuals identified in this README. Process management adapts owner-supplied Glitch Lab code as identified in the provenance register; no recipe-specific scheduling is reused. Jackson runtime and original licenses are unchanged.

The sequential decoder uses the official FFmpeg `scdet`, `metadata` and `settb` filter contracts; FFprobe provides per-frame metadata.

## Media credits

The ten included benchmark images have the following source credits. The [CC0 1.0 legal terms](https://creativecommons.org/publicdomain/zero/1.0/) apply as identified by the recorded asset sources. [Pixabay terms, section 4](https://pixabay.com/service/terms/) identify pre-January 9, 2019 uploads as CC0. Wikimedia Commons identifies the smiling portrait as CC0; Lenbachhaus identifies the museum image of Franz Marc’s *Tiger* as CC0. PublicDomainPictures asset records identify the contributed illustrations as CC0 Public Domain. Attribution is retained even where CC0 does not require it. Contributor names are source credits, not claims of verified human authorship. Copyright permission does not establish model, property, trademark or other third-party rights; do not imply endorsement.

Bundled files use source-provided image bytes and fit the default CLI raster budget. No external material catalogs are bundled.

| Input | Subject / source | Creator or contributor | Size | License record |
|---|---|---|---|---|
| `a.jpg` | [Warm close-up, red-haired woman](https://pixabay.com/photos/model-beautiful-necklace-2772910/) | Engin_Akyurt | 1280 × 853 | CC0 (pre-2019 Pixabay) |
| `b.jpg` | [Smiling Black man](https://commons.wikimedia.org/wiki/File:Black_bearded_man_smiling,_2442565.jpg) | Leroy Skalstad | 1920 × 2400 | CC0 per Commons record |
| `c.jpg` | [Close pit bull portrait](https://pixabay.com/photos/pitbull-dog-puppy-canine-portrait-109885/) | ArtTower | 1365 × 2048 | CC0 (pre-2019 Pixabay) |
| `d.jpg` | [Expressive painted woman, blue eyes](https://www.publicdomainpictures.net/en/view-image.php?image=750273&picture=vibrant-portrait-of-a-woman) | kai Stachowiak | 1920 × 1920 | CC0 per source record |
| `e.jpg` | [Contemporary Black Woman Portrait](https://www.publicdomainpictures.net/es/view-image.php?image=689365&picture=contemporary-black-woman-portrait) | Linnaea Mallette | 1920 × 1920 | CC0 per source record |
| `f.jpg` | [Painted young woman](https://www.publicdomainpictures.net/en/view-image.php?image=765908&picture=young-woman-portrait-with-sunflowers) | Linnaea Mallette | 1920 × 1920 | CC0 per source record |
| `g.jpg` | [Neon-color painted woman](https://www.publicdomainpictures.net/en/view-image.php?image=579849&picture=portrait-woman-art-flashy-colors) | freddy dendoktoor | 1920 × 1097 | CC0 per source record |
| `h.jpg` | [Tiger (1912), oil painting](https://www.lenbachhaus.de/digital/sammlung-online/detail/tiger-30019617) | Franz Marc | 1829 × 2000 | CC0 per museum record |
| `i.jpg` | [Colorful antlered deer portrait](https://www.publicdomainpictures.net/en/view-image.php?image=566783&picture=funny-male-deer-in-clothes-art) | Linnaea Mallette | 1477 × 1920 | CC0 per source record |
| `k.jpg` | [Jaguar close-up](https://pixabay.com/photos/jaguar-eyes-spotted-predator-2873116/) | IanZA | 1280 × 848 | CC0 (pre-2019 Pixabay) |

### Source records and file integrity

- **a.jpg — Pixabay | 2017-09-27.** Source file: [https://cdn.pixabay.com/photo/2017/09/21/18/47/model-2772910_1280.jpg](https://cdn.pixabay.com/photo/2017/09/21/18/47/model-2772910_1280.jpg); SHA-256 `9a3447197dec30a8c711a666c6c5e8edcfd302add6017159c8b48c694ab9d32b`.
- **b.jpg — Wikimedia Commons / Black bearded man smiling, 2442565 (2017-06-25).** Source file: [https://thumb.wikimedia.org/wikipedia/commons/thumb/3/3b/Black_bearded_man_smiling%2C_2442565.jpg/1920px-Black_bearded_man_smiling%2C_2442565.jpg](https://thumb.wikimedia.org/wikipedia/commons/thumb/3/3b/Black_bearded_man_smiling%2C_2442565.jpg/1920px-Black_bearded_man_smiling%2C_2442565.jpg); SHA-256 `bdcc53053788d2f94eb170fa0db2e7549a1f9931b5c746ebc60c8edba0e07e1c`.
- **c.jpg — Pixabay / Pitbull Dog Puppy (2013-05-09).** Source file: `GlitchLab-Streamlined-0.43.1.zip: input/c.jpg`; SHA-256 `35dcb3049f36058593f69906e52a5881673100e9b12c557971c9bae95760532a`.
- **d.jpg — PublicDomainPictures / Vibrant Portrait Of A Woman.** Source file: [https://www.publicdomainpictures.net/pictures/760000/velka/vibrant-portrait-of-a.jpg](https://www.publicdomainpictures.net/pictures/760000/velka/vibrant-portrait-of-a.jpg); SHA-256 `ded9f736274e9519e2a41977c9cf724f6c50984ae82a0e4f45890c32db724cb1`.
- **e.jpg — PublicDomainPictures.** Source file: [https://www.publicdomainpictures.net/pictures/690000/velka/image-1747686027GCL.jpg](https://www.publicdomainpictures.net/pictures/690000/velka/image-1747686027GCL.jpg); SHA-256 `66e53c563038a8007dd36a1647503d5cc7ee2a61df057a9760288dda8fe01005`.
- **f.jpg — PublicDomainPictures / Young Woman Portrait With Sunflowers.** Source file: [https://www.publicdomainpictures.net/pictures/770000/velka/young-woman-portrait-with-sunflowers-painted-artwork-1775244008ePj.jpg](https://www.publicdomainpictures.net/pictures/770000/velka/young-woman-portrait-with-sunflowers-painted-artwork-1775244008ePj.jpg); SHA-256 `e6a2cb4aebcf68f3e96da10ed9368e9605250866781b07f44261695d9fe55d3a`.
- **g.jpg — PublicDomainPictures / Portrait Woman, Art Flashy Colors.** Source file: [https://www.publicdomainpictures.net/pictures/580000/velka/portrait-woman-art-flashy-colors-1708507255K5c.jpg](https://www.publicdomainpictures.net/pictures/580000/velka/portrait-woman-art-flashy-colors-1708507255K5c.jpg); SHA-256 `e1b57bc57617de0c28a3f110bd5e124631bc47b0a70ce2aecc643905c5b8434b`.
- **h.jpg — Lenbachhaus | 1912.** Source file: [https://www.lenbachhaus.de/fileadmin/user_upload/images/G_13320_MarcF_A1_ONLINE.jpg](https://www.lenbachhaus.de/fileadmin/user_upload/images/G_13320_MarcF_A1_ONLINE.jpg); SHA-256 `36faac18d162cb740ad963a81e7215f6da364245a203a24d76420050b9f82ea7`.
- **i.jpg — PublicDomainPictures / Funny Male Deer In Clothes Art.** Source file: [https://www.publicdomainpictures.net/pictures/570000/velka/image-1705695617Qiw.jpg](https://www.publicdomainpictures.net/pictures/570000/velka/image-1705695617Qiw.jpg); SHA-256 `40f5bf0c61c38aa648b3bc529441f6630981b0e305e86f4eaf4b44fd6345adc1`.
- **k.jpg — Pixabay | 2017-10-21.** Source file: [https://cdn.pixabay.com/photo/2017/10/20/22/34/jaguar-2873116_1280.jpg](https://cdn.pixabay.com/photo/2017/10/20/22/34/jaguar-2873116_1280.jpg); SHA-256 `868cf2da9acf2a7a957ecd37ef2c583a9cecca16cd4152480263c338f13ba152`.

## Developer guide

Use the [method index](#method-index) to jump from a Java type to an explanation. The [provenance register](#mathematical-and-source-provenance) records mathematical sources and the origins of numerical choices.

### From an image to an editable design

Start with a source image and an unused export directory whose parent already exists. The following Java 21 program requests ten irregular pieces, round-trips the design through native JSON and exports the restored design. The three inputs that control detail here are the source dimensions, the piece count and the preview width. They have different roles.

```java
import java.io.IOException;
import java.nio.file.Path;
import mosaic.app.DesignFiles;
import mosaic.generation.IrregularGenerator;
import mosaic.generation.IrregularParameters;
import mosaic.render.RenderingOptions;
import mosaic.serialization.MosaicJsonCodec;

/** Exports a small editable design with an independently sized preview. */
public final class FirstMosaic {
    /** Utility entry point. */
    private FirstMosaic() {}

    /** Creates a design bundle in a new directory.
     * @param args source image path and new destination directory
     * @throws IOException if image reading or publication fails
     */
    public static void main(String[] args) throws IOException {
        final long inputPixelLimit = 3840L * 2160;
        var source = DesignFiles.readImage(Path.of(args[0]), inputPixelLimit);
        var design = IrregularGenerator.generate(source, new IrregularParameters(10));
        String json = MosaicJsonCodec.encodeDesign(design);
        var restored = MosaicJsonCodec.decodeDesign(json);
        DesignFiles.exportDesign(Path.of(args[1]), restored, new RenderingOptions(800));
    }
}
```

Save the program as `FirstMosaic.java` in the project root. With a full JDK 21 and Maven, run `mvn package`, then `java --class-path target/mosaic-generator-0.1.2.jar FirstMosaic.java input/a.jpg first-design`. Keep the generated `target/lib` beside the JAR. Use the included sample or substitute your own image path. Choose a new destination on each run.

1. **Read and generate.** [DesignFiles.readImage](#designfilesreadimage) checks the pixel count before decoding. [IrregularGenerator.generate](#irregulargeneratorgenerate) chooses a working grid for region decisions. For illustration, a 400 × 400 input with ten requested pieces uses a 34 × 34 grid; the bundled photograph has a different aspect ratio. [ImageSampling.sampleDesign](#imagesamplingsampledesign) measures the finished pieces against the original pixels.
2. **Keep the design editable.** [Native JSON](#mosaicjsoncodecencodedesign) preserves the geometry, identities, source mapping and assignments. The example restores that state without passing an image to the decoder. Retain the original image separately for [resampling](#imagesamplingresampledesign) after geometric edits. For a supported outline edit, pass the saved design and edited paths to [the SVG importer](#mosaicsvgcodecdecodedesign).
3. **Export and inspect.** [DesignFiles.exportDesign](#designfilesexportdesign) writes `design.json`, `editable.svg` and `preview.png`. The hypothetical square input produces an 800 × 800 preview. Changing the preview width changes the raster, leaving the 400 × 400 design reference and the shared boundaries intact. The file operations belong to the application layer. Generation, JSON conversion and [rendering](#mosaicrendererrenderpieces) can all run in memory.

#### Reading paths

| Goal | Follow these sections |
|---|---|
| Understand shapes | [Coordinates](#coordinates-paths-and-the-partition-contract) → [partition validation](#geometryvalidationvalidatepartition) → [editing seams](#generators-and-editable-seams) |
| Choose a generator | [Tiles and rectangles](#tiles-and-rectangular-regions) · [triangles](#triangulation) · [irregular regions](#irregular-generation) · [growth and merging](#contour-guided-generation) |
| Check accuracy | [Sampling](#analysis-samples-and-cut-decisions) → [split gains](#colormomentaccumulatorcalculatesplitgain) → [refinement](#automatic-refinement) → [output coverage](#output-coverage) |
| Work with materials | [Color and overrides](#from-a-source-sample-to-a-displayed-pixel) → [palette matching](#material-and-palette-workflow) → [physical dimensions](#reading-a-fabrication-sheet) |
| Save and reopen | [Native and editable formats](#saving-designs-and-publishing-results) → [file publication](#file-exports-and-output-ownership) → [guided CLI](#guided-cli) |
| Process video | [Frame clocks](#frame-observations-and-output-clocks) → [temporal processing](#videomosaicprocessorprocessframe) → [native export](#mosaicapplicationprocessvideo) → [failure diagnostics](#native-processes-and-diagnostics) |

### Coordinates, paths and the partition contract

Trace a shared edge from the original image to two adjacent cut pieces. The geometry model owns each boundary once. Each neighbor records its traversal direction. The following operations explain why edits to a seam affect both pieces. The [provenance register](#mathematical-and-source-provenance) covers the underlying Euclidean and Bézier methods.

#### DesignDomain constructor

Require two strictly positive reference dimensions. A zero width would leave the transformation between fractional coordinates and geometric distance undefined.

#### DesignDomain.coordinateScale

Take the larger reference dimension as the number of reference pixels per geometry unit. Both an 800 × 400 reference and its portrait counterpart use 800. Dividing both axes by this same value preserves circles.

#### DesignDomain.geometryWidth

Divide reference width by the common scale in floating point. In the portrait example the result is 0.5. Integer division would collapse this axis.

#### DesignDomain.geometryHeight

Divide reference height by that scale. The landscape domain measures 1 × 0.5, so a partition should cover 0.5 square geometry units whatever the analysis resolution.

#### CoordinateConversion.fromRelativePosition

Multiply each fraction by its axis extent. In the landscape example (0.5, 0.5) becomes (0.5, 0.25). The map itself does not clamp a position to the canvas.

#### CoordinateConversion.toRelativePosition

Divide the geometric coordinates by their respective extents. The previous point returns to (0.5, 0.5). Distances measured in this fractional space can be distorted on a nonsquare design.

#### SourceTransformation constructor

Keep the original raster size, crop and destination domain together. A crop needs positive dimensions and nonnegative origin. Check the far edge with widened addition so integer wraparound cannot turn an excessive crop into an apparent fit. A 50-pixel crop at x = 150 exactly fits a 200-pixel source.

#### `CoordinateConversion.fromReferencePixels`

Divide both reference edge coordinates by the longer reference dimension. With an 800 × 400 reference, (400,200) becomes (0.5,0.25). Equal horizontal and vertical distances keep the same scale. A pixel center requires a half-pixel shift before conversion.

#### `CoordinateConversion.toReferencePixels`

Multiply both coordinates by the same reference scale. In the preceding example (0.5,0.25) maps back to (400,200). Keep fractional edges when possible. Use the crop transformation to locate original image pixels.

#### SourceTransformation.identity

Use the whole reference image with its original dimensions. Identity describes which source pixels correspond to the domain. Scaling into geometry units still applies.

#### SourceTransformation.validateSource

Require original width and height before resampling. A 400 × 200 thumbnail cannot replace an 800 × 400 original even at identical aspect ratio. Dimensions alone cannot distinguish two different photographs of the same size.

#### SourceTransformation.toSourceBounds

Map each reference edge independently: original left = cropX + referenceLeft·cropWidth/referenceWidth, with the corresponding right, top and bottom formulas. Construct the output rectangle from the differences of transformed edges. For a reference width 3 mapped to crop width 2, the central interval [1,2] becomes [2/3,4/3], covering parts of two source pixels. No intermediate resized raster or integer rounding is used. The method does not clamp the caller's reference rectangle; the sampling path validates it. See createSourceTransform for the equivalent geometry-coordinate path.

#### CoordinateConversion.createSourceTransform

Geometry uses one common length scale S=max(reference width, reference height), so its extent is gw=referenceWidth/S and gh=referenceHeight/S. A crop with original-pixel origin (cx,cy) and dimensions (cw,ch) maps geometry coordinates (u,v) to `(cx+u*cw/gw, cy+v*ch/gh)`. The code starts with translation then concatenates the raster scaling: Java AffineTransform applies the right-hand scaling first, then the left-hand translation. For reference 4×2, geometry extends to (1,0.5). Crop origin (10,20), size 8×6 maps (0.5,0.25) to (14,23); the translation itself is not multiplied by scaling. Independent axis scale permits the explicitly recorded fit, rather than silently forcing the original aspect ratio. No raster is resized, and Bézier control points receive the same affine mapping before original-pixel coverage evaluation. This is O(1) transform setup, with downstream path traversal proportional to its segments. Double rounding remains; SourceTransformation validates crop bounds separately. Attribute the standard affine composition to Java2D AffineTransform semantics and the project’s uniform geometry convention; no borrowed implementation.

#### CoordinateConversion.createRasterTransform

Map geometry extent (gw,gh) to the positive output width and height via independent scale factors width/gw and height/gh. A 4×2 reference has extent 1×0.5; a 9×5 raster needs scale (9,10). The separate vertical factor reflects the selected integer raster height, not a change to stored geometry. This is constant work, and the same transform is reused for the source crop's scale before translation. It neither interpolates an image nor rounds points to pixel indices.

#### Point constructor

Require finite coordinates. Java record equality can distinguish positive and negative floating zero. Canonicalize either to positive zero so an endpoint has a single key. Nearby nonzero coordinates remain distinct.

#### PointMath.calculateDistance

Compute the hypotenuse of the coordinate differences with Math.hypot. A displacement of (0.3, 0.4) has length 0.5. Scaling inside hypot reduces intermediate overflow from squaring large values. It cannot repair an already overflowing subtraction.

#### PointMath.calculateCrossProduct

The planar determinant of two directed displacements is x₁y₂ − y₁x₂. Its magnitude is parallelogram area. A unit step right followed by a unit step down in image coordinates gives +1 under the stored axes. Use the robust orientation predicate for near-collinear decisions.

#### PointMath.interpolatePoint

Evaluate A + t(B − A) on each axis. At t = 0.25 on the interval from x = 2 to 6 the result is 3. The helper does not restrict t. A value beyond one extrapolates.

#### PointMath.findClosestPointOnSegment

Minimizing the squared distance to A + tD gives t = (P − A)·D / (D·D), where D = B − A. Clamp t to [0, 1] to stay on the segment. The closest point to (3, 1) on the horizontal interval [0, 2] is its right endpoint. A zero squared length selects the start.

#### PointMath.sign

Compare two scalar values directly and return −1, 0 or 1. This avoids a subtraction for ordering. Point construction excludes NaN, which otherwise satisfies neither comparison.

#### PointMath.withinSegmentBounds

Test inclusive bounds on both axes. A point at the endpoint qualifies. The center of a sloped segment's bounding box may lie on the segment, but other interior points need not. Check collinearity separately.

#### `PointMath.orientation`

For a,b,c, the determinant is (bx-ax)(cy-ay)-(by-ay)(cx-ax). Its sign is the side of directed ab; zero means collinear. For a=(0,0), b=(1,0), c=(0,1), sign is positive (clockwise in image coordinates). Axis-aligned cases use comparisons; the floating filter uses a conservative magnitude-relative allowance. Uncertain determinants use exact decimal operations on actual binary coordinates. The package-private overload accepts already exact coordinates and is now shared with subdivided curve validation. See the Shewchuk robust-predicate reference in provenance; no expansion arithmetic implementation is copied.

#### PointMath.segmentsIntersect

Compute orientations of C and D against AB, then A and B against CD. Opposite nonzero signs in both pairs give a proper crossing. With a zero orientation, check the collinear endpoint against the closed bounds. Thus [0, 2] touches [2, 3], while [3, 4] is separate. This includes contact and overlap in a constant number of predicates.

#### PolygonMath.calculateSignedArea

The signed doubled area of each triangle formed by the first vertex and consecutive ring vertices is their cross product. Sum, then divide by two; oriented contributions cancel the outside portions of a concave fan. A 4×6 right triangle has signed area 12 in positive winding; reverse it and obtain −12. Closing the ring is implicit. Translation reduces large-coordinate cancellation, not degeneracy; the method returns zero for fewer than three points and does not check topology. O(n) time, O(1) extra storage. See calculateCentroid for the corresponding first moment.

#### PolygonMath.calculatePerimeter

Sum Euclidean segment lengths between consecutive vertices, including the final-to-first edge via modulo. A 3×4 rectangle has perimeter 14, irrespective of winding. An empty ring contributes zero, and a two-point degenerate ring counts the same distance twice. This is straight-segment length, not native curve arc length. O(n) time and constant extra storage.

#### PolygonMath.calculateCentroid

For a simple straight-edged ring, translate every vertex by the first vertex O. For each consecutive pair A, B after O, form the oriented triangle OAB. Its signed doubled area is c = cross(A−O,B−O); its local centroid is ((A−O)+(B−O))/3. Integrating a linear coordinate over a triangle gives its area times this centroid (equivalently, the average of its three vertices). Add signed first moments, including negative triangles for concave rings, and divide by the signed area sum: `O + sum(c*(A+B−2O))/(3*sum(c))`. Reversal flips both numerator and denominator, so the location is unchanged. For vertices (10,20), (14,20), (10,26), the doubled area is 24 and the centroid is (11⅓,22). Translation reduces cancellation from large absolute coordinates but cannot eliminate cancellation for extremely thin or near-degenerate rings. This is not the centroid of the vertex list, nor a hole-aware curved-contour integral. Fewer than three vertices or zero computed signed area rejects; Point rejects nonfinite results. Runtime O(n), constant extra storage. The independent translated first-moment derivation shares the cross product with signed area; see the this README (mathematical provenance). Geometry validity remains the caller's responsibility.

#### BezierMath.evaluateQuadratic

Interpolate A to B and B to C at t, then interpolate those results at the same t. Expanding gives (1 − t)²A + 2t(1 − t)B + t²C. Halfway through the parameter range the weights are 1/4, 1/2 and 1/4. The control point influences the curve without having to lie on it.

#### BezierMath.evaluatePoint

Reject parameters outside [0, 1], including NaN, and return stored endpoints exactly at zero and one. For a line use one interpolation. For a quadratic use two levels. For a cubic interpolate between the two overlapping quadratics. This is de Casteljau evaluation at fixed low degree. A half parameter need not correspond to half the arc length.

#### BezierMath.reverseSegment

A caller swaps endpoints and reverses segment order. Lines have no controls and a quadratic's sole control stays put. Swap a cubic's two controls so the reverse evaluation at t traces the original at 1 − t, up to rounding.

#### Boundary constructor

Freeze the segments and joins. Three segments require two internal joins, with the two outer endpoints supplied by positive vertex IDs. An empty chain and inconsistent join counts are rejected before traversal.

#### Boundary.directedStartVertexId

For a seam stored from 4 to 9, the incoming endpoint of the reversed walk is 9. Resolve this before connecting neighboring references.

#### Boundary.directedEndVertexId

The reversed walk finishes at 4. Compare this ID with the next directed start. Mere coincidence between different vertex coordinates does not supply topological identity.

#### Piece constructor

Require a positive identity and nonempty boundary walks. Copy the outer walk and every inner walk, including their containing list. Later edits to the caller's lists cannot change the snapshot. Ring connectivity and containment require the whole geometry.

#### Piece.loops

Iterate the outside loop and the holes together when counting occurrences of boundaries. A piece with two holes has three walks. Leaving out a hole would make its interface appear unowned on one side.

#### PieceGeometry constructor

Create ordered immutable snapshots of vertices, boundaries and pieces. The short constructor derives allocation maxima from current keys. The explicit constructor also preserves higher retired IDs. Validate the domain, identities, references and partition together before returning a usable snapshot. A map copy alone cannot detect overlapping areas.

#### PieceGeometry.highestId

Scan for the largest key, or return zero for an empty collection. Keys 2 and 9 have count two and maximum nine. This linear calculation cannot discover that key 12 once existed. Preserve high-water marks separately.

#### PiecePathBuilder.createPiecePath

Use the geometry overload to obtain the maps or supply them directly while validating. Append each closed loop to an even-odd path. A point inside an outer ring and one hole crosses the boundary twice and is excluded. A separate piece can fill that hole.

#### PiecePathBuilder.createLoopPath

Start at the first directed endpoint. Append each referenced boundary in traversal order and close the path. A valid ring returns to the same vertex. The work follows the number of referenced primitives, including the internal joins of long seams.

#### PiecePathBuilder.appendBoundary

Walk the stored segments and joins in ascending order for one side and descending order for its neighbor. Reverse the controls when walking backward. A chain A–J–B must pass through J in either direction. Substituting the final vertex for J would cut across the seam.

#### PiecePathBuilder.appendSegment

Dispatch to the path's line, quadratic or cubic operation using the given endpoint and the correct number of controls. Keeping these native curves allows later integration and vector export without committing to a raster resolution.

#### `PiecePathBuilder.getVertexPoint`

Read a vertex by ID and return its point. A missing vertex is a dangling reference and raises an exception before any substitute endpoint can enter the path.

#### PiecePathBuilder.createBoundaryPath

The existing private `appendBoundary` interprets forward segment traversal, chooses the correct endpoint (intermediate join or authoritative end vertex), and appends the native line, quadratic or cubic primitive. Reuse it after `moveTo` at the start vertex. A boundary is closed only when its authoritative endpoint IDs coincide. This remains a public seam-path utility; the former fabrication stroke-subtraction caller has been removed. It is not an independently editable loop or flattened approximation.

#### AreaMath.readPoint

A Java2D path iterator writes interleaved coordinates. Offset 2 reads the second pair, a quadratic's endpoint. A cubic's endpoint starts at 4. The segment type determines the offset. A close command has no new coordinates.

#### AreaMath.subtractArea

Copy the subject before subtracting the container. The remainder identifies material outside the container. Java2D area subtraction mutates its receiver and may alter the representation of curves, so a caller's reusable area must stay separate.

#### AreaMath.containsArea

Test whether the subject minus the container is empty. A triangle wholly inside a square leaves no filled remainder. A shared line has zero area, so a stricter rule about touching also needs a boundary test.

#### `AreaMath.calculateArea`

Green's theorem gives signed area = 1/2 integral (x dy-y dx). Each segment's chord contributes a cross product; quadratic and cubic corrections integrate the polynomial curvature terms directly. Translate each ring to its first point to reduce cancellation, then sum signed ring contributions before taking magnitude. An outer 4x4 square with a 2x2 hole has net area 12, not 20. For quadratic (0,0),(1,2),(2,0) closed by its chord, the correction's magnitude is (2/3)*4/2=4/3. This is exact polynomial integration in real arithmetic, not exact native clipping. See the coefficient derivation in provenance.

#### AreaMath.calculatePixelCoverage

A pixel is the unit square [x,x+1] × [y,y+1]. Native Area containment yields 1, disjointness yields 0, and the rectangular case delegates to the exact real-arithmetic overlap formula below. Otherwise intersect a **new** Area representing the unit square with the supplied filled region. This preserves the caller's region and lets Java's Boolean operation account for holes and disconnected intersections. Calculate the intersection area using the polynomial Green-theorem integral described in AreaMath.calculateArea. For a diagonal bisecting a unit square, the expected area is 0.5; for an interior hole covering a quarter of that square the filled contribution is 0.75. The integral avoids flattening the native contours, but native Area clipping and floating arithmetic are not exact geometric oracles. The value is a geometric fraction, not opacity, and roundoff can slightly exceed ideal limits; downstream sampling/rendering apply their documented separate policies. Cost of boundary cases depends on native contour complexity. Attribution: Java2D Area Boolean geometry and the independently derived Green integral, not a new clipping algorithm.

#### AreaMath.calculateRectangleCoverage

For intervals [a,b] and [x,x+1], the intersection length is max(0,min(b,x+1)−max(a,x)). Apply independently to both axes and multiply. For a rectangle [0.5,1.25] × [0.25,0.75], pixel (0,0) contributes 0.5×0.5=0.25, pixel (1,0) contributes 0.25×0.5=0.125; their sum is 0.375, the rectangle's area. Touching at a single edge gives zero area. This O(1) formula avoids constructing an Area for every rectangular pixel and is shared with fractional rendering. Inputs are finite valid rectangles in source/raster pixel-edge units. Floating subtraction still rounds; it is an analytic formula, not an arbitrary exact-real arithmetic implementation. Independent interval-intersection derivation.

#### GeometryAdjacency constructor

Index each seam by its incident pieces and each endpoint by its incident boundaries. Use shared seams to discover neighbors. Two pieces meeting only at a vertex have no common seam to remove. Building these indices replaces repeated full scans during local proposals.

#### GeometryAdjacency.getIncidentPieceIds

Look up a seam and return a snapshot of the pieces using it. A typical interior edge has two owners, an exterior edge one. A missing entry yields an empty list.

#### GeometryAdjacency.getIncidentBoundaryIds

At a vertex, fetch the incident boundary IDs rather than every segment passing near its location. A degree-three junction requires considering three arms even when moving one point. An absent entry gives an empty list.

#### GeometryAdjacency.getNeighborPieceIds

Read the distinct adjacent pieces. Two common seams still yield one neighboring ID. The returned list is detached from the internal index and can be empty.

### Checking a proposed partition

#### GeometryValidation.validatePartition

The snapshot overload delegates to a second overload taking the domain and maps. This allows validation during construction. The method either finishes without mutating the proposed design or rejects it.

1. Check individual segments and their contacts before any filled-area operation can hide a retrace.

2. Walk each outer ring and hole. Reject repeated use of one seam by a piece. Collect incidence and the set of vertices actually used.

3. Form a validated area for each piece. Intersect a copy with the running union. Reject an overlap greater than 10⁻⁹ square geometry units, then grow the union.

4. Reject orphan vertices and boundaries. Check ownership of exterior and interior edges. Compute the symmetric difference of the rectangular domain and the union. A discrepancy greater than 10⁻⁹ square geometry units fails.

Consider two slabs covering [0, 0.6] and [0.5, 0.9] of a unit square. Their total nominal area is one. The overlap is 0.1 and the missing strip is also 0.1. Summing areas would miss both. The overlap and symmetric-difference checks address separate errors. A clean union alone still cannot prove correct seam ownership.

These are numerical checks in normalized units. Ring tests can be quadratic in the number of flattened edges. Boolean operations depend on contour complexity and the curve checks can require recursive subdivision. A successful validation supplies no minimum physical feature size.

#### GeometryValidation.validateBoundarySegments

Resolve endpoints and walk from join to join. Reject a line that never moves and a closed quadratic that must retrace. A closed cubic with noncollinear controls can bound an area. Test collinear runs for reversal before flattening, which can collapse an excursion onto the chord.

#### GeometryValidation.hasCollinearReversal

Choose a varying coordinate and orient successive control differences toward the endpoint. For a quadratic the derivative is proportional to a linear blend, so either negative endpoint coefficient proves reversal. For a cubic the derivative has sign given by a(1−t)² + 2bt(1−t) + ct². After ruling out negative a or c, put u = t/(1−t). The sign inside the interval is that of a + 2bu + cu². It can be negative for positive u exactly when b < 0 and b² > ac. With a = c = 1 and b = −1 the tangent can vanish without reversal. A larger negative magnitude creates retracing. Decimal arithmetic tests the supplied binary coordinates without rounding them to display precision.

#### GeometryValidation.createValidatedPieceArea

Begin with the outer area. Compare each new hole's flattened boundary with the previous rings and check that subtracting the remaining material from that hole leaves nothing outside. Remove accepted holes as you go. A second hole inside an already removed one fails. Reject a negligible remainder and a disconnected hole-free result. Java2D clipping is numerical.

#### GeometryValidation.validateIncidence

A singly referenced edge must lie on the domain boundary. An interior seam must have two references with opposite traversal directions. Two neighboring pieces walking it in the same direction fail even if their painted union appears complete.

#### GeometryValidation.isDomainBoundary

Collect endpoints, joins and all controls. Require every point to lie on the same finite side of the domain. A quadratic with two endpoints on the top edge but an inward control bows into the design. Collinear controls on that edge keep the curve on it by the convex-hull property.

#### GeometryValidation.flattenRing

Request a Java2D path iterator with flatness 10⁻⁵ in geometry units. Keep the successive points, skip the close marker and remove a duplicate final start point. The ring closes by indexing back to its first point. These chords support contact diagnostics without replacing the stored curves.

#### GeometryValidation.validateSimpleRing

Require at least three points and absolute signed area greater than 10⁻¹². Reject zero-length edges and collinear turns that run back along the incoming edge. Test nonadjacent edges for crossing or touching, including the wraparound edge. The pairwise stage costs O(n²) for n flattened edges.

#### GeometryValidation.validateDisjointRings

Compare every closed edge of one flattened ring with every edge of the other. A hole tangent at one corner fails just as a crossing does. This O(mn) check addresses contact. Containment is established separately.

#### CuttingGeometryValidation.ExactPoint constructor

The point overload constructs decimal coordinates from actual double values. For example binary 0.1 is slightly greater than the decimal tenth. The canonical constructor strips trailing zeros so numerically identical values with different scales form the same key. Exact here refers to the stored input.

#### CuttingGeometryValidation.ExactPoint.midpoint

Average corresponding coordinates with exact division by two. The midpoint of 0 and 0.25 is 0.125. Repeated bisection preserves dyadic coordinates at the cost of growing precision.

#### CuttingGeometryValidation.toExact

Convert the whole ordered control polygon once before recursive tests. Preserving endpoint order lets the children of a split retain their permitted contacts. Precision beyond the supplied doubles cannot be recovered.

#### CuttingGeometryValidation.Primitive constructor

Retain one curve's ordered controls and endpoint identities. Junction identity authorizes a possible meeting, while the coordinate list supplies the geometric test. Two coincident coordinates alone cannot establish an allowed join.

#### CuttingGeometryValidation.validatePair

Find permitted points from shared endpoint identities. For two straight segments, a crossing needs exactly one authorized meeting. Collinear arms from that point may go in opposite directions. Arms following the same ray overlap and fail. For a pair containing curves, convert controls and permitted contacts to exact coordinates before invoking recursive separation.

#### CuttingGeometryValidation.monotone

Inspect the signs of successive differences along one axis. Steps [0, 2, 0] pass because at least one is positive and none is negative. All zeros fail. The Bézier derivative is a positive multiple of a Bernstein blend of these steps, so a single direction suffices to prove interior progress. A mixed sequence is inconclusive.

#### CuttingGeometryValidation.diameter

Subtract minimum from maximum on each coordinate and take the larger span. A 3 × 4 control box gives 4. This is a subdivision scale, not the length of the diagonal. A curved segment can be much shorter than its control polygon.

#### CuttingGeometryValidation.side

Use the orientation of a point against a directed line in exact decimal arithmetic. Reversing the line reverses nonzero signs. Zero means the supporting line contains the point.

#### CuttingGeometryValidation.sideRange

Track the minimum and maximum control signs. If all controls are strictly on one side, their convex combinations remain there. Mixed signs alone cannot establish a crossing. Subdivision can tighten this bound.

#### CuttingGeometryValidation.endpointsAuthorized

Check both curve endpoints against the separating line. Any endpoint lying on the line must be in the authorized set. An unrelated curve ending at the same coordinates could otherwise pass a weak half-plane test.

#### `CuttingGeometryValidation.validate`

Extract primitives from authoritative shared boundaries, retaining endpoint identities including internal joins. A monotone collinear curve can be treated as its line locus after the separate reversal check. Sort by minimum x, then skip pairs with disjoint bounds. This broad phase reduces unnecessary comparisons; worst-case pair testing remains quadratic. `validatePair` allows only a common authoritative junction, not mere coincident coordinates. For two straight segments, orientation and bounding tests suffice; collinear rays departing a common endpoint in the same direction overlap and are rejected. Filled Area validation cannot substitute for these cutting checks.

#### `CuttingGeometryValidation.validateSimple`

A coordinate strictly monotone over the open parameter interval proves the curve cannot revisit a point. `monotone` checks the signs of successive controls, because the Bézier derivative is a Bernstein combination of their differences. A nonconstant coordinate with differences all of one sign is strictly monotone in the interior. If neither coordinate certifies simplicity, subdivide and check each half plus separation of the two halves. A closed original curve may meet at its original endpoint, but closed proper subarcs are rejected. A depth bound causes conservative rejection, not acceptance of an unverified curve.

#### `CuttingGeometryValidation.subdivide`

De Casteljau subdivision repeatedly averages adjacent controls. For quadratic controls (0,0),(1,2),(2,0), the first level is (0.5,1),(1.5,1), midpoint (1,1). Left controls are (0,0),(0.5,1),(1,1); right are (1,1),(1.5,1),(2,0). Both halves describe the original locus exactly in exact arithmetic. Use exact dyadic decimal midpoint operations so rounding does not silently move a curve across a nearby boundary. The existing double Bézier evaluation resource serves a different contract and cannot replace this exact subdivision. Degree is at most three.

#### `CuttingGeometryValidation.requireSeparated`

If `separated` establishes a certificate, no further subdivision is required. Otherwise subdivide the larger control extent (`diameter`) and check both children against the other curve. A depth limit rejects unresolved contacts; it does not approximate the curves with chords. This process may conservatively reject legitimate tangent configurations, and the 52-level resource bound does not guarantee a practical runtime for every possible pair.

#### `CuttingGeometryValidation.separated`

Bézier positions lie in the convex hull of controls. A line separating the two hulls proves no crossing. Test strict axis separation first, then supporting lines defined by pairs of controls. `sideRange` obtains the minimum and maximum exact determinant signs using the shared orientation calculation. When a curve's controls lie on one side with at least one strict control, every interior parameter lies strictly on that side (positive Bernstein weights). Only its endpoints can lie on the supporting line; `endpointsAuthorized` allows those only when their coordinates correspond to authorized common endpoint identities. If both curves are wholly collinear with a proposed supporting line, that line provides no certificate. The proof applies to the represented controls; it does not certify downstream native clipping or fabrication clearance.

### From a source sample to a displayed pixel

For a worked byte example use the packed integer `0x80402010`. It stores four unsigned bytes A, R, G and B. Color matching uses unrounded Oklab coordinates. Display compositing mixes linear-light channels. Conversion origins and conventions are in [mathematical provenance](#mathematical-and-source-provenance).

#### ARGB.alpha

Unsigned shift by 24 brings the high byte to the bottom, yielding 128. This Java int is negative, so a signed shift would have copied its sign bit. Opacity is 128/255.

#### ARGB.red

Unsigned shift by 16, then mask with `0xff`. The shifted value `0x8040` includes alpha. Masking gives red 64.

#### ARGB.green

Shift by eight bits and mask away both higher channels. The remaining `0x20` is 32. Positions refer to the numeric value even on little-endian hardware.

#### ARGB.blue

Mask with `0xff` without shifting. Here the low byte gives 16. Even a transparent pixel can have a nonzero blue byte.

#### ARGB.rgb

Subtracting one from `1 << 24` produces 24 low one bits. Masking yields `0x402010`. If interpreted directly as ARGB that value has alpha zero. Supply alpha explicitly for an opaque display pixel.

#### ARGB.pack

Validate all four channels in 0…255 before shifting. A blue value of 256 would otherwise set a green bit. Move A, R and G left by 24, 16 and 8 positions and combine disjoint fields with bitwise OR. The bytes 128, 64, 32 and 16 reproduce the original integer.

#### ARGB.quantize

Reject nonfinite input. Clamp a finite normalized channel to [0, 1], multiply by 255 and round, so 0.5 becomes 128. The interior error is at most half a code step apart from floating-point rounding. Display clipping can lose much more.

#### ColorMath.squaredDistance

Sum x² + y² + z² for three supplied differences. Differences (0.03, −0.04, 0) give 0.0025 and distance 0.05. Monotonicity of the square root preserves the nearest-neighbor ranking. Summing squared distances across many samples gives larger residuals greater weight than summing distances.

#### ColorConversion.createLinearChannelTable

The IEC sRGB transfer uses encoded e=channel/255, linear intensity e/12.92 up to 0.04045 and ((e+0.055)/1.055)^2.4 above it. Precompute all 256 values exactly once in the same represented floating arithmetic; e=0 yields 0 and e=1 yields 1. There is no interpolation table approximation beyond ordinary floating rounding and the eight-bit input quantization. IEC 61966-2-1 is the source of the transfer constants, not an empirical fit by this project.

#### ColorConversion.toLinear

Validate unsigned channel 0…255 and use its precomputed transfer value; for 128 the result is approximately 0.216, not 0.502. This constant-time lookup makes the physical-light and encoded-channel distinction explicit. Alpha does not use the sRGB transfer curve.

#### ColorConversion.toSrgb

Reject a nonfinite linear value, clamp finite intensities to the display gamut, then apply the inverse transfer: 12.92l at or below 0.0031308 and 1.055·l^(1/2.4)−0.055 above it, followed by eight-bit rounding. At the breakpoint both expressions round to channel 10. A linear 0.5 displays around 188, not 128; this is why video compositing must occur before encoding. The clamp affects only display conversion. Formula and thresholds follow IEC sRGB, and no new coefficient was introduced.

#### Oklab constructor

Require all three coordinates finite and compare the largest absolute component with the bound derived under [numerical representability](#oklab-numerical-representability). A finite coordinate can overflow after matrix multiplication and cubing. Negative opponent values and out-of-gamut colors are permitted within the arithmetic bound.

#### Oklab.cube

The inverse transform undoes a real cube root component by component. Multiplying a value by itself twice preserves its sign, so −0.5 maps to −0.125. The coordinate bound protects intermediate magnitudes. Tiny cubes can still underflow toward zero.

#### Oklab numerical representability

`Oklab` validates coordinates once, at value construction (including Jackson record binding). For M = max(|L|, |a|, |b|), the maximum absolute row sum of Ottosson's inverse opponent matrix is below 3; that of the inverse linear RGB matrix is below 8. The inverse opponent values are bounded by 3M and the cubed RGB combination by 8(3M)^3. Choose M no greater than cbrt(Double.MAX_VALUE / 2 / 8) / 3. The factor 2 reserves numerical overflow headroom; it is not an empirical color tolerance. For two accepted triples the squared distance is at most 3(2M)^2 = 12M², also finite by a wide margin. The conservative uniform box need not admit every exceptional triple whose particular inverse happens to cancel; it guarantees a common domain for arbitrary accepted pairs and all sign combinations. Ordinary unquantized/out-of-gamut colors are retained exactly, and existing display-only channel clipping remains unchanged. This contract does not promise exact arithmetic, immunity from underflow, or physical meaning for huge values. Matrix source: Björn Ottosson's 2021-01-25 matrices already used by the codec, https://bottosson.github.io/posts/oklab/. The bounding argument is independently derived, not a published perceptual bound.

#### Oklab.fromArgb

Ignore alpha during color conversion. Decode each sRGB channel to linear light, then apply the published Ottosson RGB-to-LMS matrix, cube-root each LMS coordinate, and apply the opponent matrix to obtain L,a,b. The cube root is nonlinear; applying it after averaging encoded RGB would solve a different problem. Black maps to zero and white approximately to (1,0,0) with published rounded coefficients. Alpha instead controls visible weight in ColorMomentAccumulator. Conversion is constant cost and unquantized. Published matrices and provenance are in this README (mathematical provenance); the coefficients are the published matrix values.

#### Oklab.toLinearRgb

Invert the opponent transform, cube the three resulting LMS values (inverse of cube root), and apply the published inverse RGB matrix. The resulting linear channels need not belong to [0,1]; this preserves out-of-gamut stored means. The conservative constructor bound described under Oklab numerical representability ensures the cubic/matrix arithmetic remains finite for accepted coordinates, not that all accepted colors can be displayed. Black returns (0,0,0); tiny nonzero excursions for ordinary colors are possible with rounded matrices. Constant work; no gamut projection. Published Ottosson matrices are attributed locally and centrally.

#### Oklab.toArgb

Quantize supplied normalized opacity first; zero encoded opacity returns transparent black. Otherwise invert to linear RGB and use ColorConversion.toSrgb separately on each channel, then pack straight alpha. A linear channel of 1.2 displays as 255, but the original Oklab value is not overwritten. This clipping is an encoding policy, not a nearest perceptual gamut mapping. Constant work; the display step is the point where quantization becomes necessary.

#### Oklab.squaredDistance

For two unquantized coordinates use ΔL²+Δa²+Δb² through ColorMath. Example: differences (0.1,−0.2,0) give 0.05. No square root is needed for comparing nearest colors or computing squared reconstruction error. The constructor representability bound leaves finite pairwise distance headroom; the metric is a working perceptual proxy, not a universal JND or human-preference guarantee. Opacity and geometric coverage are separate weights. Constant work.

#### RepresentativeColor constructor

Require opacity in [0, 1] and an absent mean exactly at zero opacity, where division by total visible weight would be undefined. A black sample of opacity 0.2 still has a mean. An absent representative on a piece is a separate state.

#### `RepresentativeColor.displayArgb`

Oklab is decoded to linear sRGB and each encoded channel is clipped/quantized by the shared conversion. Opacity is encoded separately as an eight-bit straight-alpha channel. For example, a sample with opacity 0.5 displays with alpha 128; its stored opacity remains 0.5. An invisible sample returns transparent black. Encoding is intentionally a display operation, not the catalog selection target. No expensive gamut search is performed.

#### PieceAssignment constructor

Reject simultaneous manual and material overrides. A sampled representative can coexist with either. Clearing a manual override can reveal the original color without rereading the image.

#### `PieceAssignment.displayArgb`

A sample, manual ARGB, and material are distinct concepts. At most one override exists. If the original sample has opacity 0.25 and a user selects a material swatch whose alpha is 255, its preview is opaque by explicit swatch policy; the source opacity is still 0.25 in the representative. If the user clears the override, display returns to the sample.  `ImageSampling.sampleDesign` instead creates a fresh unrestricted design for a geometry snapshot. The caller should not assume an old piece ID maps to a new piece after topology changes. The renderer currently encodes each assignment to 8-bit ARGB before the existing fractional linear-light compositing, so sub-code display quantization can occur before blending; unquantized data is retained for optimization/matching. Physical opacity remains outside this model.

#### `PieceAssignment.withManualColor`

Construct a new assignment retaining the same representative, storing the supplied straight-alpha ARGB and clearing any material override. A manual 0x80112233 preview is half opaque regardless of the sample. No resampling or conversion to Oklab is necessary for a manual display override.

#### `PieceAssignment.withMaterial`

Retain the representative, clear the manual color and store the caller-selected nonnull material. This operation does not decide catalog eligibility or physically infer opacity. Matching and reassignment are distinct operations; the same sample can be used for several alternative catalogs.

#### `PieceAssignment.withoutOverride`

Return an unrestricted assignment with exactly the previous representative. For a transparent sampled piece this restores the transparent sample, not an absent sample; for an unsampled piece there is still no representative.

#### `PieceAssignment.withRepresentativeColor`

Replace only the sampled representative, preserving whichever override was selected. For example, resampling an unchanged piece from a different image need not change a deliberately selected material. Null explicitly removes the sample. Fresh `ImageSampling.sampleDesign` instead creates new unrestricted assignments, so callers must choose the correct operation for their intent.

#### MosaicDesign constructor

The short form builds an identity source mapping. The explicit form checks domain agreement before applying the complete assignment map. A 400 × 200 mapping and an 800 × 400 reference share an aspect ratio but describe different pixel coordinates.

#### `MosaicDesign.sourceTransformation`

The retained mapping relates the reference domain to the original crop. For an 800-pixel-wide reference mapped to a 1600-pixel-wide crop starting at x = 50, reference edge 400 maps to source edge 850. Obtaining the transformation performs no resampling and loads no image.

#### MosaicDesign.getAssignments

Copy to a sorted map and expose an unmodifiable snapshot. Changing piece 7 later leaves an earlier snapshot unchanged. This takes storage proportional to piece count and provides stable ID order.

#### MosaicDesign.setAssignment

Resolve the piece ID and reject a null assignment. If a material is supplied, compare its identity and definition against current assignments, including the old assignment of that piece. Two swatches with the same catalog and local ID must agree in full. Commit only after the linear scan. Use the bulk operation for coherent whole-design replacement.

#### `MosaicDesign.setAssignments`

The design's geometry and source mapping remain immutable. Construct a detached complete replacement map, check coverage of every current ID, and validate all selected material definitions before clearing the authoritative map. A conflict with an existing definition under the same catalog namespace and local ID is also rejected; use a different namespace for revised catalog definitions. On any argument failure the original assignments survive. This is an argument-validation transaction, not a concurrency guarantee: callers must synchronize access to a shared mutable design.

#### MosaicDesign.displayArgb

Resolve the piece, then delegate to its assignment. Manual color takes priority, followed by material, then sampled display color or transparent zero if absent. Explicit manual zero can hide a piece while leaving its stored sample available.

### Analysis samples and cut decisions

For a narrow high-contrast feature the lattice constrains where a seam can go. Original pixels determine how much color information lies on each side. A small lattice can miss the shape without forcing color means through a second eight-bit image. See [weighted moments and their provenance](#mathematical-and-source-provenance).

#### AnalysisOptions constructor

A nonnegative dimension limit and positive byte budget are separate requirements. Zero removes the extra dimension cap. A full-size request can still exceed the byte budget.

#### AnalysisOptions.fullResolution

`AnalysisOptions.fullResolution()` sets `maximumDimension` to zero and the statistics payload budget to 1,024 MiB. Zero removes the caller’s extra dimension limit. Rectangle and triangulation generation can then analyze the original dimensions. [Irregular generation](#irregulargeneratorcalculatelatticedomain) still selects its own lattice. If a prepared table would exceed the budget, preparation fails. Heap space must also cover pixels, temporary objects and other work.

#### AnalysisImage.calculateAnalysisDomain

When the longest side exceeds a positive cap, scale both dimensions by cap / longest, round each to an integer and retain at least one cell. Thus 800 × 401 at a cap of 200 becomes 200 × 100. The lattice can have a slightly different aspect ratio, while output geometry keeps the reference aspect.

#### LatticePixelCoverage constructor

Keep integer widths and heights of both the source and lattice. Their ratios locate each cell edge in original pixels without repeatedly adding a rounded step. With five pixels and two cells the shared edge lies exactly at 2.5.

#### LatticePixelCoverage.denominator

Horizontal overlap numerators use units of one lattice width fraction, vertical ones one lattice height fraction. Multiplying the two gives a common area denominator W × H. Widen before multiplying. A 3 × 2 lattice has denominator six.

#### LatticePixelCoverage.forEachPixel

Instead of rounding rational lattice edges to doubles, scale their x numerators by source width and y numerators by source height. A source-pixel edge x has numerator x·latticeWidth; intersect numerator intervals with integer min/max. The overlap-area numerator is dx·dy with common denominator latticeWidth·latticeHeight. Example: source width 5, lattice width 2: first lattice interval numerators [0,5], source pixel intervals [0,2],[2,4],[4,6] yield widths 2,2,1 over denominator 2. The consumer receives each original color and positive overlap numerator. Products of positive int dimensions fit long; validated in-domain rectangles make the integer ceiling bounds safe. The same rational coverage supports exact represented-value fallback gains without floating cancellation in edge positions. O(intersected pixels), constant traversal space; direct integer interval arithmetic.

#### ColorMomentAccumulator constructor

Start with zero covered area, visible weight and scatter. This is the identity for merging summaries. Mean coordinates have no visual interpretation until some weight is visible.

#### ColorMomentAccumulator.clear

Reset accumulated quantities before reusing a worker. A previously opaque sample must contribute no weight to a later transparent region. Conversion caching affects only the cost of repeated color lookups.

#### ColorMomentAccumulator.coverage

Read total geometric coverage in source-pixel areas. Half an opaque pixel plus half a transparent pixel covers one unit even though only 0.5 contributes color.

#### ColorMomentAccumulator.mean

Return the stored three unquantized Oklab coordinates. A visible weight of zero requires separate treatment because a transparent region has no measured mean. The accessor performs no display conversion.

#### ColorMomentAccumulator.add

Merge coverage, visible weight, mean and scatter from another region. Two unit weights with equal color have twice the visible weight and no extra scatter. With different means the between-group term accounts for the separation discarded by combining them.

#### ColorMomentAccumulator.writePixelTo

Store visible area and three mean coordinates in four consecutive doubles. The representation assumes unit coverage and zero internal scatter. Reject a half-covered sample or a mixture with nonzero scatter because storing it would lose information.

#### ColorMomentAccumulator.addPixelFrom

Recover a whole pixel's implicit coverage of one and scatter of zero, then merge its stored visible weight and Oklab coordinates. Four doubles suffice even for a transparent whole pixel because geometric coverage and opacity are distinct.

#### `ColorMomentAccumulator.addPixel`

A pixel covers geometric fraction g in [0,1]. Its visible weight is g times encoded alpha divided by 255. Decode its RGB to unquantized Oklab independently of alpha. A fully transparent pixel adds to geometric coverage but not the color mean or error. A single pixel has zero internal scatter. For example, half a fully opaque pixel plus a full fully transparent pixel yields coverage 1.5, visible weight 0.5 and representative opacity 1/3. The one-entry RGB cache only avoids identical conversions; it never changes values.

#### `ColorMomentAccumulator.merge`

A summary stores geometric area G, visible weight W, mean m and centered squared scatter M2. For disjoint populations A and B, set d=mB-mA and f=WB/(WA+WB). The new mean is `mA + f × d`. Expanding the deviations around that mean gives `M2A + M2B + WA × f × ‖d‖²`: within each population the weighted deviations sum to zero, so the mixed terms vanish. Example: two scalar colors 0 and 1 each with weight 1 give mean 0.5 and scatter 0.5. Identical means give exactly zero cross term in the represented arithmetic. Empty visible populations contribute area only. This avoids subtracting two large raw second moments; it does not make arbitrary floating-point merge orders identical. Merge is constant time and memory. Sampling, strips and rectangular search use this same method. See the independently derived parallel variance identity and Chan, Golub and LeVeque precedent in the provenance register.

#### `ColorMomentAccumulator.visibleArea`

Each input contributes its covered area times its opacity. A half-covered pixel with alpha 204 contributes `0.5 × 204 / 255 = 0.4` square source pixels. A fully transparent pixel increases geometric coverage only.

#### `ColorMomentAccumulator.colorError`

Read the weighted scatter already accumulated around the visible Oklab mean. Two unit weights at lightness 0.2 and 0.6 with identical chromatic coordinates give a mean of 0.4 and a loss of 0.08. A rectangle query must first assemble its summary, which is why `RectangularRegionStatistics.calculateColorError` remains a separate calculation.

#### `ColorMomentAccumulator.toDisplayArgb`

The representative retains an unquantized mean and the ratio of visible to geometric area. Converting it to straight-alpha ARGB quantizes only the returned color. No coverage or no visible contribution produces transparent black. Subsequent scoring still uses the original moments.

#### `ColorMomentAccumulator.calculateRepresentativeColor`

The accumulator has two independent areas: total geometric coverage G and visible weight W. A covered but fully transparent sample has G>0, W=0, hence opacity zero and no visible mean. An empty intersection has G=0 and returns no sample. For visible data, the retained representative is (μ, W/G), not the ARGB code or the full accumulator. Example: equal geometric halves with opacity 1 and 0.5 have W/G=0.75, and μ=(2*c1+c2)/3 in Oklab. The bound at one corrects only a possible rounding excess because every input weight is no greater than geometric coverage. The variance and geometric coverage are needed during analysis, not as permanent assignment fields. Moving the accumulator into the image package prevents public callers from injecting unchecked primitive summaries into this invariant.

#### `ColorMomentAccumulator.writeSummaryTo`

Starting at the given double index, store geometric area, visible area, mean L, mean a, mean b and weighted scatter, in that order. The caller supplies the six slots. Reusing the accumulator after writing leaves these values intact.

#### `ColorMomentAccumulator.addStoredSummary`

Read six consecutive doubles from trusted internal storage and merge the disjoint population using `merge`. The writer may be a different instance. Merging the same slot twice would count its coverage twice. A compact full-pixel record needs the separate four-value reader.

#### `ColorMomentAccumulator.calculateSplitGain`

For two complementary children, the cross-population term in `merge` is exactly the improvement from using two independent means rather than one. Compute it directly rather than parent scatter minus child scatters. With weights 2 and 3 and scalar means 0.2 and 0.5, `gain = (2 × 3 / 5) × 0.3² = 0.108`. If either visible weight vanishes, splitting cannot improve visible color reconstruction. This calculation can still produce a tiny positive result when floating means that should coincide differ; the rectangle search's exceptional check addresses that case.

#### `ColorMomentAccumulator.calculateConstrainedError`

For a fixed candidate color c, expand each deviation around the mean m. The cross term vanishes and `loss = M2 + W × ‖c − m‖²`. Thus unrestricted reconstruction error and realizable catalog/display error are different quantities. In the 0/1 example above, representing the population by color 0 rather than its mean gives loss `0.5 + 2 × 0.25 = 1`. This is why nearest material is selected against the unquantized mean. Catalog selection now belongs to `MaterialColorMatcher.findNearestMaterial`, using the same Oklab distance calculation; the accumulator only computes statistics and constrained loss.

#### ImageSampling.sampleMean

The rectangle overload obtains rectangle statistics. The path overload collects area-weighted color statistics for the path. Both return one display ARGB integer. Use the statistics themselves for further comparisons to avoid quantizing a mean more than once.

#### ImageSampling.collectRectangleStatistics

A source rectangle is measured on pixel **edges**, not centers. Validate positive extent and the source bounds with the existing dimension-scaled edge-roundoff guard, then clamp only that allowed roundoff to the actual image. For every integer pixel square intersecting the rectangle, horizontal overlap is `min(right,x+1)−max(left,x)`, vertical overlap likewise; their product g is the fraction of the unit pixel. For [0.25,1.25] × [0.5,1.5], the four fractions are 0.375, 0.125, 0.375, 0.125, totaling 1. A 50%-opaque sample contributes its geometric g and visible weight g·alpha/255 separately. The shared central-moment accumulator (not a quantized averaged image) receives each original pixel and fraction. The guard permits rounding at a mapped outer edge, not an arbitrary outside rectangle; tiny clamped empty extent returns an empty accumulator. The scan is O(number of intersected pixels), constant auxiliary summary storage. Tile sampling and rectangular general-path sampling share this code; original-source mapping prevents repeated interpolation. Formula is direct interval intersection, no borrowed implementation; the guard's provenance is recorded with the retained constants.

#### ImageSampling.collectColorStatistics

Convert the supplied filled path to native Area (honors the path's winding rule and implicit closure) and intersect its integer bounding box with the source extent. Empty bounds yield an empty summary; a rectangular native area delegates to collectRectangleStatistics on clipped bounds. Otherwise traverse the clipped bounding block via collectRegionBlock. A path outside the image contributes nothing, and a hole contributes no visible or geometric coverage. Exact polynomial integration of native intersections is separate from native clipping accuracy. No new raster, center-only approximation or color interpolation occurs.

#### ImageSampling.collectRegionBlock

Classify a block of integer pixels: full containment adds each pixel at weight one, disjoint adds none. A mixed unit square invokes calculatePixelCoverage, caps the rounding excess at one, and adds positive coverage. A larger mixed block splits along its longer axis into two nonempty integer blocks; their union is exactly the parent block. A 4×2 mixed block splits into two 2×2 blocks rather than sampling just two centers. This saves geometric tests away from edges but still visits every fully covered pixel to accumulate colors. Worst-case visits scale with pixel count and native geometric test complexity; recursion depth is logarithmic in dimensions, and accumulation order is deterministic but not numerically identical to row-major accumulation. Native Area is the clipping dependency already used by the project.

#### ImageSampling.collectPieceStatistics

Check compatible source/domain. For an implicit TileGrid, locate its stable row-major piece ID and transform tile pixel-edge bounds directly to the source crop; explicit PieceGeometry instead builds the filled curved path, then applies createSourceTransform. Both routes collect unquantized area/alpha moments from the original raster. An unknown ID rejects rather than returning an empty assignment. The work scales with covered source pixels and native path complexity; this common contract is the basis for material matching and reconstruction evaluation.

#### ImageSampling.sampleDesign

The two-argument overload supplies an identity source mapping; the three-argument overload validates the supplied mapping and visits the geometry's piece IDs, building a deterministic sorted assignment map from each piece's unrestricted representative color. It creates a new design, does not mutate geometry or retain the original raster. Empty or fully transparent samples are distinguished by the representative-color contract. Existing manual/material overrides are not silently copied; resampleDesign is the separate explicit operation for refreshing a previously assigned design.

#### ImageSampling.resampleDesign

Validate the original image against the saved source transformation, then sample the authoritative geometry again. Replace representative information but retain explicit manual or material overrides. Never substitute a rendered preview for an unavailable original image.

#### PieceReconstructionEvaluator.calculateReconstructionError

The identity overload delegates to the original-source mapping overload. Validate dimensions/domain and unique piece IDs, then sum each selected piece's unrestricted central scatter M2 in sorted ID order. Example: two disjoint pieces with scatters 0.2 and 0.3 produce total 0.5; evaluate affected IDs consistently before and after an edit. Color/geometry coverage is shared with rendering-related sampling, not a second objective; no quantized representative is used. Duplicate IDs reject to prevent double-counting. Runtime depends on the selected geometry and pixels. The metric is weighted squared Oklab residual, not proof of improved human aesthetics.

### Weighted statistics and geometry operations

#### RectangularRegionStatistics constructor

The convenience forms select the default table budget or a full-resolution lattice. The explicit form rejects enlargement and prepares individual cell summaries plus full horizontal and vertical strips of length 16. Whole source pixels need four doubles. Reduced cells can contain multiple colors and need six. Strip summaries make range queries cheaper without subtracting large raw second moments.

#### RectangularRegionStatistics.estimateTableBytes

For W × H cells, count S = floor(W/16)H + floor(H/16)W complete strips. Their tails are read from individual cells. Multiply the sum of kWH + 6S doubles by eight bytes, with k = 4 at full resolution or 6 on a reduced lattice. The short overload assumes full resolution. A 16 × 16 full-resolution table has 32 strips and needs 9,728 payload bytes. This excludes array headers and other heap overhead.

#### RectangularRegionStatistics.validateTableBudget

Both forms validate positive dimensions and budget. The explicit resolution flag determines summary size. Checked arithmetic rejects an overflowing estimate. Independently check that the cell array fits the implementation's integer length limit. A large byte allowance cannot authorize an unindexable array.

#### RectangularRegionStatistics.arrayLength

Multiply the validated number of full summaries by six slots and use checked conversion to int. Three summaries need 18 doubles, or 144 payload bytes. Array length is measured in elements.

#### RectangularRegionStatistics.validateRegion

Require a nonempty rectangle inside lattice bounds. In a width-10 domain a region starting at 8 with width 2 fits because its far edge is exclusive. Width 3 would include a nonexistent cell.

#### `RectangularRegionStatistics.populateCells`

For full resolution a cell is exactly one original pixel; unit geometric coverage and zero scatter are implicit. Reduced resolution instead integrates all original pixels intersecting a lattice cell. For source width 5 and analysis width 2, the cells span [0,2.5] and [2.5,5]; original pixel 2 contributes half to each. Its color is not averaged into a quantized ARGB intermediate. Fractional overlap is generated by `LatticePixelCoverage`; a cell summary preserves both mean and within-cell scatter. Preparation visits the relevant original pixels, not just the reduced lattice.

#### `RectangularRegionStatistics.calculateCellOffset`

The first double of cell (x,y) is at `(y × width + x) × cellSize`. In a width-5 lattice, (2,1) is cell 7, so its six-double record starts at 42. A compact four-double record starts at 28. Allocation preflight bounds these indices.

#### `RectangularRegionStatistics.addStoredCellSummary`

A full-resolution cell is exactly one source pixel. Its coverage is one and its internal scatter is zero, so the compact reader supplies those values. At reduced resolution both quantities can vary and the full six-double summary is required.

#### `RectangularRegionStatistics.populateStrips`

The row/column index stores only complete aligned groups of 16 cells; a reused accumulator is cleared before each group. Horizontal and vertical arrays store the same summary format, not different statistics. Full-pixel cells need 4 doubles; reduced cells and strips need 6. The floor counts mean that a 35-cell line has two strips and three tail cells. Retained payload is `8 × (k × W × H + 6 × (H × floor(W/16) + W × floor(H/16)))` bytes, excluding array headers, source and query scratch. No user-facing strip knob is needed.

#### RectangularRegionStatistics.collectStatistics

For every covered row merge the half-open horizontal span into one accumulator. Each span can combine complete precomputed strips and explicit tail cells. A region spanning several rows retains their unequal visible weights, which averaging row means directly would lose.

#### RectangularRegionStatistics.calculateColorError

Read the merged scatter, the sum of visibility-weighted squared deviations from the region mean. It is an extensive error in original sample units. Two disjoint identical patches with equal means double the scatter when combined. Dividing by area would change split rankings.

#### RectangularRegionStatistics.calculateEligibleSplitGains

Check the region, source dimensions and side constraints. A cut along length n needs n ≥ 2m to leave m cells on each side. Return zero arrays when both axes are impossible or scatter vanishes. Otherwise evaluate allowed axes, zero forbidden offsets and inspect the strongest remaining gain. When the numerical ambiguity test triggers, recompute feasible axes from original first moments. This extra work avoids choosing a tiny apparent improvement solely from cancellation.

#### `RectangularRegionStatistics.collectLine`

To collect columns [3,35), merge individual cells 3..15, whole strip [16,32), then cells 32..34. Each cell is included exactly once. A long scan replaces 16 merges with one when aligned; a short or unaligned scan may not benefit. Rectangle queries merge row summaries. This is not an O(1) prefix query and no subtraction is needed.

#### `RectangularRegionStatistics.calculateSplitGains`

Construct one row/column summary per possible split coordinate. Build suffix summaries from right to left, then walk left to right with a cumulative prefix. For line weights [2,1,3], offset 1 uses line 0 versus lines 1+2; offset 2 uses lines 0+1 versus line 2. Each pair is disjoint and exhaustive. Once line summaries are available, the two scans cost O(n) time and scratch; individual gain calculations are constant time. `calculateEligibleSplitGains` excludes cuts violating the minimum dimensions, skips zero-scatter regions and invokes exact verification only for an ambiguous best gain. It does not discard small gains by thresholding them.

#### `SplitGainVerification.isAmbiguous`

The filter estimates mean error from the number of possible merge stages and binary64 unit roundoff. The gamma expression and local multiplier intentionally trigger extra work rather than deciding that a small gain is zero. This is an engineering envelope, not a certified bound or guarantee about near ties. Foundation 02's equal-histogram fixture produced a false positive around 2.22e-31 without the fallback. A genuine perturbed fixture must continue to split.

#### SplitGainVerification.FirstMoments.ofColor

Convert a source color to Oklab once and multiply each stored double, represented exactly as a decimal, by its supplied weight. The four components are w, wL, wa and wb. Exact products preserve the represented input values, including their original conversion error.

#### SplitGainVerification.FirstMoments.add

Add corresponding weights and weighted coordinates. Two samples (w = 2, L = 0.5) and (w = 1, L = 0.8) give total weight 3 and weighted lightness 1.8. Divide only when a mean is required.

#### SplitGainVerification.FirstMoments.subtract

Subtract the left child's four sums from the parent to get the right child. Removing the first sample above leaves (1, 0.8) for weight and weighted lightness. This is an additive first-moment identity. Scatter cannot be subtracted in the same way.

#### `SplitGainVerification.calculateGains`

Accumulate integer `area × alpha` numerators for equal RGB codes on each line, then exact weighted first moments of the represented Oklab doubles. A shared denominator `D = latticeWidth × latticeHeight × 255` converts numerators to visible area. BigInteger prevents overflow in integer weights; BigDecimal preserves represented binary values when adding and multiplying first moments. The histogram is local to each line, not a second persistent statistical index. Prefix sums and exact subtraction recover complementary sums without cancellation. This exceptional pass reads the original unchanged source and can be costly; it does not compute a second scatter model or a more exact Oklab conversion.

#### `SplitGainVerification.FirstMoments.calculateGain`

Let P,Q be integer visible weights and S,T their weighted vector sums. Means are S/P and T/Q. Substitute their difference into the split identity to get `‖Q × S − P × T‖² / (P × Q × (P + Q) × D)`. Example with D=1, P=2, Q=3, scalar S=0.4,T=1.5: numerator (1.2-3)²=3.24, denominator 30, gain 0.108. Equal represented means have an exactly zero numerator regardless of summation order. Only the final division uses DECIMAL128 then binary64 conversion. Zero visible weight returns zero; near ties between large gains are not certified.

### Tiles and rectangular regions

#### TileGrid constructor

Require a domain and positive side length. Compute row and column counts and widen their product before checking integer ID capacity. This protects piece identities separately from the generator's practical tile-count limit.

#### TileGrid.countCells

For a positive integer length L and size s use 1 + floor((L − 1)/s). This ceiling division avoids overflowing L + s − 1. Both 9 and 10 pixels need three cells at size four.

#### TileGrid.columns

Apply ceiling division to width. A 10-pixel reference at side four has three columns, with a partial final column if the policy retained the original domain.

#### TileGrid.rows

Apply the same rule to height. Side four on height nine produces three rows. Requested rows choose a side length and may differ from the resulting row count.

#### TileGrid.pieceId

Validate zero-based row and column, then compute row × columns + column + 1. With three columns, row one and column zero give ID 4. These one-based identities appear in blueprints and assignments.

#### TileGrid.tileBounds

Multiply the indices by side length. Limit each extent by the reference length still available. On a 10 × 9 reference at side four, the last tile starts at (8, 8) and has extent 2 × 1.

#### TileGenerator.generate

Floor source height divided by requested rows and clamp the side to at least one pixel. PARTIAL keeps edge fragments. CROP trims right and bottom to whole cells and limits side to the available width. FIT_TO_GRID changes the reference dimensions and maps the full source into them. Check the tile count before sampling. In every branch preserve the original image and explicit source mapping.

#### `TileGenerator.calculateNearestGridLength`

Round length divided by tile size to the nearest whole cell count, with a minimum of one. Length 25 and size 10 select 3 cells, producing length 30. The product is checked when narrowing to an integer.

#### RectangleGenerator.generate

The short overload uses full resolution. The explicit one generates geometry on the chosen analysis lattice and then samples the original image for the final design. This second task supplies the appearance of the pieces after boundaries are known.

#### RectangleGenerator.generateGeometry

Use the full lattice by default or apply the requested cap. Convert minimum source side to a cell constraint separately on each axis, rounding upward. A six-pixel minimum at a scale of one cell per four pixels requires two cells. Starting from the whole image, repeatedly split the eligible region with highest gain, retaining finished regions. Stop at the target or when no improving cut remains. Order the rectangles deterministically before building shared edges.

#### RectangleGenerator.enqueueRegion

Ask for the single best cut of this region. Put it in the priority queue if available. Otherwise append the unsplit region to the finished collection. A finished region still occupies area and counts toward the final partition.

#### RectangleGenerator.findBestCut

Consider each legal vertical and horizontal division of the current rectangle. For an axis of length n with minimum m, inspect offsets m through n − m inclusive. Add the offset to the region origin to obtain the absolute cut coordinate. Vertical uses width, horizontal uses height. The gain arrays are indexed by local offset.

The gain for nonempty visible children A and B is wA × wB / (wA + wB) times the squared distance between their means. This is the between-group term in the weighted scatter decomposition. It measures the error removed by giving each child its own mean. If the weights are 2 and 3 and the distance is 0.5, the gain is 0.3. Empty visible weight on either side contributes zero.

Suppose x = 10, width = 7 and minimum width = 2. The possible vertical positions are 12, 13, 14 and 15. Skip nonpositive gains. On a tie the shared comparator orders by region y, x, height and width, then horizontal before vertical because false sorts first, then lower absolute position. Visiting vertical cuts first does not give them priority. If no cut improves the score, return no candidate. Scanning precomputed gains takes O(width + height), separate from their computation and any high-precision verification.

#### RectangleGenerator.splitRegion

On a vertical cut at 13 in the previous example, return [10, 13) and [13, 17) with unchanged y and height. Their widths are three and four. A horizontal cut exchanges the roles of the axes. Exclusive far edges preserve coverage without duplication.

#### RectangularPartitionBuilder.createGeometry

One form uses the reference lattice. The other accepts a separate analysis lattice. First index every rectangle corner by its horizontal and vertical lines. Then construct rings from the indexed coordinates. When two short edges meet one long one, this splits the long side at their T-junction so both neighbors share the same subedges.

#### RectangularPartitionBuilder.addEdge

Insert both endpoint coordinates into the sorted set for the supporting line. Endpoints 0 and 8 from one side and 4 from its neighbors give the ordered set 0, 4, 8. Repeated corners do not duplicate vertices.

#### RectangularPartitionBuilder.createRing

Walk the four sides in cyclic order, reversing the coordinates on the return sides. Half-open selections include each corner once. Additional collinear points mark necessary shared junctions and must remain in the ring.

#### RectangularPartitionBuilder.findOrCreateVertex

Use the integer lattice corner as a cache key. Assign an ID only on the first encounter. Use reference-pixel conversion at matching resolution and the lattice fractions for reduced geometry. Adjacent rectangles consequently receive the same endpoint identity.

#### RectangularPartitionBuilder.EdgeKey.of

Store the smaller endpoint ID before the larger one. Edge (8, 3) and edge (3, 8) thus locate the same boundary. Direction remains in each piece's reference.

### Triangulation

#### TriangulationGenerator.generate

Use full analysis unless options are supplied. Build the adaptive triangulation, then sample its final faces against the source. Geometry determines which pixels contribute. The color of an individual site is insufficient to characterize the surrounding triangle.

#### `TriangulationGenerator.generateGeometry`

Triangulation begins with the four corners of the rectangle and two faces along one diagonal. A new interior vertex splits one triangle into three (or two adjacent triangles into four on a shared edge), increasing the count by two; a boundary vertex increases it by one. Flips never change the count. At each step the highest-scatter pending rectangle supplies an ordered candidate group, and insertion proceeds only if its count cost fits the remaining budget. Example: target five, initial two; insert the center (four faces), then a boundary point (five faces). If the remaining budget is one, skip interior candidates and use a boundary candidate when available. At lattice exhaustion stop; a 1x1 lattice has only the center and four side projections, allowing eight faces. No silent overshoot. The output is full-validated shared-boundary topology in the original domain, even when the analysis lattice is reduced. Complexity depends on analysis payload, candidates, linear face search, legalization and full partition validation; no O(n log n) claim.

#### `TriangulationGenerator.enqueueRegion`

Query existing prepared moments for the rectangle, obtaining total squared perceptual scatter, not a pixel count or maximum gradient. A region with more visible detail has higher scatter and is visited earlier; on equal scatter, area then spatial coordinates resolve ties. A uniform region has zero scatter, not a negative numerical residual. The priority is heuristic: a broad gradient or high-frequency texture may outrank an important small edge. It is not a proven optimal triangulation objective.

#### `TriangulationGenerator.createSites`

The analysis rectangle has integer pixel-edge coordinates. Its center can be half-integral. Divide the center coordinates by lattice width and height; `CoordinateConversion.fromRelativePosition` maps those fractions into the uniformly normalized original domain. If a region touches an exterior edge, project its center to that edge. For a root region, candidate order is center, top, right, bottom, left. The exact domain edge coordinate is generated directly from relative 0 or 1; do not round a near-boundary site onto the hull. The mesh removes exact duplicates. This strategy allows local exterior detail without requiring a separate boundary sampling framework. It can create grid-aligned patterns and uneven density; comparisons quantify actual results.

#### `TriangulationGenerator.splitRegion`

Compare physical side lengths, not simply analysis lattice pixel counts: a rounded reduction can slightly change lattice aspect ratio. Bisect the longer splittable axis at an integer lattice edge; the two children share the cut and exactly cover the parent. A 5×2 region split horizontally in x gives widths 2 and 3. A 1×1 region has no children. Original-source weights in each cell are retained; only candidate positions are restricted by the lattice.

#### DelaunayMesh constructor

Map the four relative corners into the common domain in cyclic order. Triangles (1, 2, 3) and (1, 3, 4) share diagonal 1–3. The rectangle is cocircular, so choosing a fixed initial diagonal avoids an arbitrary start.

#### DelaunayMesh.addPoint

Append a site to the ordered list and record it in the uniqueness set. The returned list size is the new one-based identifier. Callers must handle duplicates before appending.

#### DelaunayMesh.isExterior

A valid domain site lies on the exterior when x or y equals either corresponding boundary coordinate. The test is exact. Interior sites very close to the edge remain interior. This assumes the caller has already constrained sites to the rectangle.

#### DelaunayMesh.Edge constructor

Sort the two indices. Both (7, 2) and (2, 7) address the same adjacency key. Read winding from the triangle because this key discards direction.

#### DelaunayMesh.Triangle.edges

Emit the three pairings AB, BC and CA. Canonical edge keys let each neighboring face find the other across an edge without storing duplicate geometric segments.

#### DelaunayMesh.Triangle.opposite

For a known edge of the triangle, choose the remaining vertex. Across AB in triangle ABC the result is C. Supplying a foreign edge violates the precondition. This operation supplies the opposite sites for edge legalization.

#### `DelaunayMesh.contains`

For a triangle in positive determinant order, a site is inside or on the triangle exactly when all three directed-edge orientation signs are nonnegative. Example: for (0,0),(1,0),(0,1), point (0.2,0.2) is positive for each edge; (0.5,0.5) is zero for the diagonal and positive for the other edges. The shared `PointMath.orientation` performs the robust sign calculation. This distinction is necessary before deciding whether to split one or two faces.

#### `DelaunayMesh.insertSite`

Find a containing triangle and a collinear incident edge, if any. A duplicate is a no-op. For an interior point, remove the old triangle and replace it with three triangles containing the point. For a point on a shared edge, copy the incident-face list before mutation, remove both old faces, then form two child faces for each opposite vertex; the old edge disappears and its two replacements become shared by both sides. An exterior edge has only one incident triangle and uses the same operation. Queue old edges opposite the new site, not the new radial edges. The incidence map is updated by every add/remove operation. No `PieceGeometry` snapshots are constructed during insertion; full validation takes place at publication. This avoids a speculative general geometry editor.

#### `PointMath.inCircle`

Lift each point (x,y) to (x,y,x²+y²). The determinant of rows [x,y,x²+y²,1] determines whether d lies inside the circumcircle of a positively oriented abc. Translation by d leaves the sign unchanged; subtract the fourth row and reduce to three rows [dx,dy,dx²+dy²]. Expand by the third column: `aLift × cross(b,c) + bLift × cross(c,a) + cLift × cross(a,b)`. For abc=(0,0),(1,0),(0,1), d=(1,1) is exactly cocircular, d=(0.5,0.5) is inside, and d=(2,2) outside. Binary-double coordinates are represented exactly in BigDecimal before arithmetic, which avoids ambiguous near-zero signs and eliminates random perturbation. This is not the fast adaptive expansion algorithm; exact decimal operations are potentially expensive. The independent test uses a direct four-row expansion and compares all sites against all test triangles.

#### `DelaunayMesh.legalizeEdges`

After insertion, only old edges opposite the new point may violate local Delaunay legality. For an edge with two incident triangles, identify the face containing the new vertex and the neighbor's opposite vertex. If their alternative diagonal is strictly convex and the neighbor lies inside the face circumcircle, replace the two old triangles with two faces on the new diagonal, and queue the newly exposed opposite edges. A boundary edge is never flipped; stale worklist entries are ignored. Exact zero incircle means both diagonals are legal; retain the current diagonal. The fixed initial diagonal, fixed insertion order and ordered queue give repeatable output. This is the classical incremental edge-legalization algorithm restricted to a rectangular convex hull. No generalized constraints or minimum-angle optimization.

#### `DelaunayMesh.addTriangle`

Canonical orientation is positive in the normalized image coordinate system; swap the second and third vertices when orientation is negative. Reject a zero determinant. Every undirected edge key sorts endpoint IDs. Register each triangle in the three incidence lists and forbid more than two incident faces.

#### `DelaunayMesh.removeTriangle`

Remove the face from the stable face set and from the incidence list of each of its three undirected edges. Delete an edge entry only when its last face disappears. For example, removing one face of a two-triangle rectangle retains the diagonal entry with one incident face; removing the other deletes that entry. These updates keep local legalization independent of any scanning of neighboring faces. The caller must supply an active face; insertion and legalization obey this invariant. The insertion mesh is transient; it is not a second authoritative public topology.

#### `DelaunayMesh.createGeometry`

Publish the unique site list as identified `Vertex` records. Assign an ID to each undirected edge the first time a triangle refers to it, then store `Boundary.line` once. Each triangle's positively ordered loop references the edge in its traversal direction; the adjacent triangle references it in reverse. For the initial diagonal, the two faces refer to the same boundary ID and opposite directions. Stable creation order gives deterministic geometry IDs. `PieceGeometry` takes detached immutable maps and executes normal full partition/cutting validation. Exact Delaunay legality in tests does not replace that validation or prove physical fabrication suitability.

### Irregular generation

#### IrregularGenerator.generate

The short overload calls `AnalysisOptions.fullResolution()`, which imposes no additional cap. The generator chooses a working lattice from the requested piece count and available resolution. A positive caller limit can reduce that lattice. After building the shared boundaries, both overloads [sample the finished pieces](#imagesamplingsampledesign) from the original image.

For a 400 × 400 image and ten requested pieces, the target is 10 × 110 = 1,100 cells. A 33 × 33 grid has only 1,089 cells, so the smallest qualifying square is 34 × 34. A maximum side of 120 leaves that choice unchanged. A limit of 24 restricts the grid to 24 × 24. All three designs keep the original 400 × 400 reference. Fine features may disappear from the boundaries even though their pixels still contribute to color. See [lattice sizing](#irregulargeneratorcalculatelatticedomain).

#### `IrregularGenerator.generateGeometry`

Choose a bounded lattice, prepare original-source cell moments, allocate detail-weighted sites, grow connected regions and merge adjacent regions to the desired count. Only final labels reach the existing vector builder; output is ordinary validated `PieceGeometry`. There is no second public geometry model. A separate `generate` samples the original source rather than the lattice. Fewer pieces are returned only when source/analysis capacity is smaller than the request; inability to reach a feasible target through legal unions is an explicit error. The internal lattice can change between requested counts, so separate outputs are not necessarily nested.

#### `IrregularGenerator.calculateLatticeDomain`

The analysis allowance is 110 cells per requested piece (roughly sqrt(110) cells across its mean width). This is an artistic sampling allowance, not a mathematical accuracy bound. Cap the target product by source and caller analysis dimensions, then binary-search the smallest longest dimension meeting the product. The product of rounded aspect-preserving dimensions is monotone. The source statistics budget is checked before allocation and is not silently bypassed or reduced. Other working allocations remain outside that payload budget. A 7-pixel cap on a 29×17 source permits a 7×4 lattice; a request for 100 pieces can return at most 28.

#### `IrregularGenerator.prepareGeometry`

Prepare the same original-source moments and growth graph regardless of later style. Merge to the target and publish the initial validated partition. When temporary history is requested, build a candidate label array and run the ordinary vectorizer and complete validator again. If invalid, return the original snapshot; otherwise record the accepted exchange only in a private transient result. This keeps lineage and raster labels out of permanent geometry and serialized assignments.

#### `IrregularGenerator.generateRefined`

When count changes are enabled and the refinement target is zero (use the starting count) or equals the generation target, preparation can use lineage. A successful exchange already preserves count and is followed by the existing fixed-count seam fitter; otherwise use ordinary `GeometryRefiner` and its conservative supported-chord fallback. For different count goals the existing standalone geometry operations apply. The original source is sampled in the usual model and after refinement. No history is required for tile, rectangle, triangle or externally supplied geometry. For example, `generateRefined(image,new IrregularParameters(150),AnalysisOptions.fullResolution(),new RefinementOptions(Style.CURVED,true,150))` returns a normal `MosaicDesign`. No retained graph, raster-label API, new dependency, or randomness is introduced.

#### `RegionAgglomeration` constructor

Begin from the connected labels produced by adaptive growth, not a singleton per ordinary fine analysis cell. The first member in row-major scan order starts the list. It can precede the seed cell whose index identifies the region. Build the two primitive membership arrays and combine source moments into a fresh accumulator for each owner. Scan each right/down edge once. If its two owners differ, accumulate integer horizontal/vertical edge counts and length-weighted normalized contrast into both adjacency maps. A horizontal edge has length domainWidth/latticeWidth, and a vertical edge domainHeight/latticeHeight. After the complete graph is assembled, schedule each undirected seam once. Optional lineage stores an original label copy and one leaf per grown region. This is transient construction data.

#### RegionAgglomeration.Region constructor

Initialize the head and tail of the member chain at the same first cell, with size one and its color statistics. The tail later permits joining two chains without searching for the end.

#### RegionAgglomeration.Seam.add

Combine the horizontal and vertical step counts with checked addition and sum the contrast-length products. Two edge runs of unequal length need length-weighted evidence. Averaging their mean contrasts equally would give the shorter run too much influence.

#### RegionAgglomeration.addSeam

Store each adjacency symmetrically. When two regions meet on several stretches, merge the new measurements into the existing entry on both sides. Counting each side as an independent seam would double the removable length.

#### RegionAgglomeration.belongs

For a proposed merger, treat either the retained or retired label as a member. Out-of-range cells are exterior. This permits testing topology without first rewriting every cell in the losing region.

#### RegionAgglomeration.labels

Expose the working lattice labels to the next internal stage. A label identifies membership after mergers. Treat the returned array as shared working state, since the accessor returns the array directly.

#### `RegionAgglomeration.connectRegions`

Canonicalize the two live region IDs, update both adjacency entries, and enqueue the score from `calculateMergeCost` with current versions. Equal represented scores use combined cell count followed by sorted IDs. Separating objective calculation from queue maintenance allows the merge criterion to be explained and tested independently. Stale entries cannot merge retired or changed regions.

#### `RegionAgglomeration.mergeUntil`

Pop the minimum candidate from the priority queue. Each entry remembers two region IDs and their versions; if either record has retired or changed, the score is stale and discarded. A topology guard can reject an otherwise favorable pair; do not force a pinch to reach the count. Such a rejected candidate need not be reconsidered until one of its member regions changes, because the union mask is otherwise identical. Merging always reduces the live count by exactly one. Example: 12 active regions and target 8 require four successful merges, possibly many additional discarded queue entries. Equal-size merges retain the lower ID; otherwise retain the larger membership list. There is no random perturbation. If candidate exhaustion prevents reaching the target, throw with the remaining count. The queue avoids rescanning all possible pairs but may accumulate stale entries; no subquadratic worst-case guarantee is made.

#### `RegionAgglomeration.wouldCreateContact`

Because each initial grown region is four-connected and only edge-adjacent regions merge, every region remains four-connected by induction. Connectivity alone does not ensure a simple cutting ring. At a grid corner, if exactly the two opposite quadrants belong to the proposed union (the 2x2 occupancy patterns 1001 or 0110), the ring has four incident boundary edges at one point. This is a pinch: two lobes touch at a corner, or a hole touches another ring. Reject the union before changing the labels. Other occupancy patterns (0, 1, 2 adjacent, 3, or 4 filled quadrants) have zero or two boundary edges at the corner. Distinct regions may legitimately meet at a common junction; the test applies to each proposed single piece, not the number of pieces incident to a vertex. Only corners of cells in the removed region can acquire a new invalid occupancy, since all other cells have unchanged membership in the surviving region. Check those corners using exact integer grid indices, including exterior-as-false. This proves the local non-touching property for axis-aligned cell unions; the complete geometry validator still checks the resulting loops, holes, incidence, overlaps and coverage. Work is proportional to the smaller membership size for each candidate checked. No curve or fabrication guarantees are implied.

#### `RegionAgglomeration.mergeRegions`

Update the surviving region using the smaller region's linked cell list. Relabel its members, append the list to the survivor, merge central moments in constant time and advance its version. For adjacency, remove the seam between the two original regions; for every other neighbor of the retired region, remove the retired ID and add its seam counts to the survivor's existing counts. For example, if A shares two horizontal edges with C and B shares one vertical edge with C, the new region A∪B shares exactly those three edges with C. Counts are integers, so no repeated subtraction of nearly equal lengths occurs. The integrated contour evidence is additive across disjoint contact edges. If requested, retain the two child roots, lost reconstruction and removed seam evidence as one immutable lineage node before changing either accumulator. Rescore every seam incident to the survivor; unrelated edges remain valid. The retired record is nulled, invalidating its old candidates. Relabeling the smaller region bounds successful membership moves because its new size at least doubles; rejected contact checks and queue updates may cost more. The moment accumulator is never exposed as a second statistical framework.

#### `RegionAgglomeration.calculateMergeCost`

Let `G` be the between-child scatter from the existing moments, `A0` the requested mean source pixel area, `s` the RMS of neighboring jointly visible contrasts over all internal lattice edges (use 1 if the sum of their squares is zero), `L` the geometric shared seam length, and `C` the length-weighted integral of normalized contrast along the seam. Let `W=sqrt(min(geometricAreaA,geometricAreaB))`, and `a,b` the region cell counts divided by requested mean cell count. The production cost is

`G/(A0*s²) + 0.5*C/L + max(0,1-L/W)² + 0.25*2*a*b`.

The first term measures original-source reconstruction loss in characteristic squared-contrast/mean-piece-area units. The second protects meaningful source boundaries even if region means are similar. The third discourages a short contact between large lobes; it does not penalize aspect ratio or perimeter universally. The fourth is the increase in squared normalized area concentration: `(a+b)²-a²-b²=2ab`. It discourages consuming the entire piece budget with tiny pieces while allowing quiet regions to become larger. Example: if the two normalized areas are 0.4 and 0.9, allocation cost is 0.18; a contact at least as long as the smaller region's characteristic width has zero neck cost. The relative coefficients are empirical. See the [provenance register](#mathematical-and-source-provenance) for their history. This is a local greedy ranking, not a globally optimized artistic energy or physical cutting guarantee.

**Sampling-scale interpretation.** For a smooth gradient of fixed slope and cell pitch h, squared RMS adjacent contrast scales with h²; normalized reconstruction loss therefore depends on lattice pitch. For fixed cells and regions, assume a uniform opacity multiplier `t > 0` that preserves visibility and introduces no clipping or rounding. The between-child scatter G scales by t. If the measured RMS is positive, its square scales by t² and the reconstruction term `G/(A0 × s²)` scales by 1/t. If the fallback applies, s stays at 1 and the term scales by t instead. For a 3 × 1 lattice, compare a region comprising the first two cells against the third. With red, red, blue cells and alpha reduced uniformly from 255 to 85, the reconstruction term triples (0.444444 to 1.333333). With red, transparent, blue, both adjacent contrasts vanish although the two region means differ: the fallback makes the term one third as large (0.048078 to 0.016026). These are isolated reconstruction terms, not predictions of which merge wins. This is not an authorization to add alpha to Oklab. Mean seam contrast is a local heuristic, not an additive partition-energy increment. Short-contact risk is not minimum neck width: two bars of width w and length H joined end to end incur (1−sqrt(w/H))² even when their union is a rectangle. Squared area concentration counterbalances adaptive placement by favoring equal areas. Across 12 matched test cases, removing short-contact increased erosion split-core flags from 26 to 70, integrated contour loss increased them to 38, and source-wide normalization increased mean photographic scatter by 11.14% over six photo runs. All 90 test partitions validated. The figures come from the historical focused research review. Raster erosion flags describe sampled shapes and cannot certify that a physical part will survive cutting.

#### `RegionAgglomeration.recoverUsefulCut`

Only when the combined workflow requests count changes, retain original grown labels and a binary node for each accepted merge. A root records its two historical children, the removed seam's mean contrast and the lost reconstruction. Consider a grain smaller than the requested mean size and an admissible neighboring union. A separate active root can reopen its last merged boundary if both restored children exceed the removed grain size, the recovered seam has strictly stronger contrast, and the reconstruction gain is at least the loss of the proposed union. Rank first by contrast improvement and then gain, with stable traversal order for ties. Recover the retired child's original site membership by an iterative tree traversal and relabel the two disjoint regions in a fresh array. The count is unchanged (one merge, one split), and independent tests check actual reconstructed loss and ownership. The original partition remains intact until complete vector validation accepts the proposed exchange. Only one exchange is attempted; deeper historical cuts are not exhaustively searched. This is a limited reuse of historical lineage, not a promise that every grain can be removed.

#### LatticePartitionBuilder.incidentLabel

Given a horizontal or vertical unit edge, choose the cell on the requested side. For a horizontal edge at y = 0 its upper neighbor is exterior. For an interior edge the two labels determine whether to emit a boundary. Index direction depends on which way the positive traversal runs.

#### LatticePartitionBuilder.addReference

For a real region, append the boundary ID and traversal direction to its perimeter. Skip the exterior sentinel. An internal seam therefore gets two references while the canvas perimeter has one.

#### `LatticePartitionBuilder.traceSeams`

Scan horizontal grid lines left-to-right, then vertical grid lines top-to-bottom. A seam has two ordered labels (right-hand and left-hand incident regions in the y-down coordinate system). Horizontal forward seams have the positive side below; vertical forward seams have it to the left. If the labels match, there is no cut. Coalesce consecutive collinear unit edges only while the ordered incident label pair is identical: for example, `(A,B),(A,B),(A,C)` produces a length-two A/B segment and a length-one A/C segment with a shared junction. A T-junction or four-way junction necessarily changes at least one incident label along the line, so its vertex is not accidentally erased. Exterior labels never produce a piece reference. The boundary is stored once, forward for the positive-side piece and reversed for the negative-side piece. Scanning costs O(width*height) before topology validation and loop reconstruction. Turns are retained exactly, including stair steps; this is not smoothing.

#### `LatticePartitionBuilder.findOrCreateVertexId`

Use integer corner coordinates as the authoritative construction identity. Pack y into the upper 32 bits of a long and x into the lower bits (both nonnegative); thus the same lattice corner always maps to the same vertex ID, without fuzzy geometric equality. On the first visit allocate the next ID and insert a vertex. Later visits reuse that ID. Convert x/latticeWidth and y/latticeHeight only once using `CoordinateConversion.fromRelativePosition`. For example, corner (2,1) of a 5x3 lattice maps to relative (0.4,1/3). Exterior fractions 0 and 1 map directly to the exact represented domain bounds. Stable scan order determines identities. Interior coordinates are binary64 approximations, but all incident seams share the same authoritative vertex record.

#### `BoundaryLoops.reconstructLoops`

Both `PieceMerger` and the lattice builder supply a directed perimeter after internal seams have been excluded. Index the outgoing edge by its directed start vertex. A simple ring has exactly one outgoing edge at every vertex; multiple outgoing edges mean an ambiguous point contact. Begin at the lowest remaining start ID, follow its directed end to the next start, remove every traversed edge, and stop at the starting ID. A missing edge means an open ring. Repeat until the perimeter is exhausted. For outer square edges 1→2→3→4→1, the walk returns a single cycle; a separate enclosed ring supplies another. The shared utility operates on candidate maps, not a previously validated snapshot, so generation and editing can reuse it before full validation. Ordered-map construction and walks cost O(e log e) for e perimeter edges.

#### `BoundaryLoops.findOuterLoop`

A connected piece with holes has exactly one outer ring containing every hole ring. With one cycle, return that index directly; normal validation still establishes its validity. With several cycles, create native filled `Area`s from authoritative paths and find the first ring containing all others. Example: an outer 5x5 ring containing a 3x3 hole has 16 units of remaining area; neither hole nor any disjoint second component can contain the exterior. If no candidate contains all others, reject the disconnected union. Full snapshot construction separately rejects touching or overlapping rings and validates coverage. This uses existing native containment and its numerical contract, not an exact area theorem. Pairwise containment can be quadratic in ring count.

#### `LatticePartitionBuilder.createGeometry`

Require exactly one nonnegative label per lattice cell, with each label representing a connected non-touching region. Trace the two grid orientations into shared seams, then reconstruct directed cycles for each label in ascending order. Remove the outer cycle from the list and store the remaining cycles as holes in the ordinary `Piece` record. Assign dense positive piece IDs in this order; label IDs are not preserved as public identities. An enclosed region is an ordinary piece sharing the opposite direction of the enclosing piece's hole seam. The input label array is not retained by the result. Disconnected or pinched labels fail during loop construction/containment or full `PieceGeometry` validation; no filled-area-only shortcut is used. Cost includes full validation and native containment, which can dominate large partitions. Geometry is normalized to the original reference domain independently of lattice resolution.

### Contour-guided generation

#### ContourAnalysis constructor

Validate the supplied image against the source mapping and retain the geometry-to-source transform. A cropped design must probe the original crop, not a previously rendered piece fill. Reuse the transform across seam samples.

#### ContourAnalysis.calculateProbeRadius

Divide a requested pixel radius by the smaller pixels-per-unit scale. At scales 200 and 250, a two-pixel request gives 0.01 geometry units. That covers two source pixels along the coarser axis and 2.5 along the other.

#### `ContourAnalysis.calculateContrast`

Both generation and refinement use `min(alphaA,alphaB) * sqrt(||muA-muB||²)`. The means are unquantized Oklab and the squared distance is the existing authoritative kernel. If either mean is absent, return zero. This is a jointly visible color cue, not an opacity-silhouette metric or another reconstruction objective. Generation supplies source-integrated lattice representatives; refinement probes original-source coordinates. They share contrast mathematics, not a single resolution-dependent cache. A pure opacity edge is still protected only by existing cleanup/assignment rules; no new transparency policy is inferred.

#### `ContourAnalysis.sample`

Map the geometry point to original pixel-edge coordinates and subtract one half to obtain the pixel-center lattice. Clamp to the recorded crop, select the four adjacent pixels, and give them geometric weights `(1-dx)(1-dy)`, `dx(1-dy)`, `(1-dx)dy`, and `dx*dy`. The weights sum to one. The moment accumulator incorporates each pixel's opacity and unquantized Oklab; hidden RGB does not enter the mean. For dx=0.25, dy=0.5 the four weights are 0.375, 0.125, 0.375 and 0.125. This is local interpolation for guidance, not the fractional geometric integration used for final assignments.

#### `AdaptiveRegionGrowth` constructor

Query one existing prepared original-source moment summary per analysis cell. For neighboring representatives compute jointly visible contrast c. Retain the maximum contrast touching each cell and accumulate the sum of squared edge contrasts, divided by the number of internal edges. Its square root s is the image-wide RMS scale, including zero-contrast internal edges in the denominator; if the sum of squares is zero use 1, including when there are no internal edges. See [the merge-cost explanation](#regionagglomerationcalculatemergecost) for the distinct opacity-scaling behavior of the measured RMS and fallback. This makes local and site contrast comparisons dimensionless. Construct the fine and coarse mean contrast neighborhoods with radii approximately one quarter and one half of the target mean lattice piece width (minimum one cell). Use `d=(fine+coarse)/(2*s)` and density `1+d²`. The unit floor reserves sites in quiet areas, while squaring favors persistent detail. This adapts the historical AdaptiveDetailMap multi-scale principle, not its encoded RGB or calibrated weights. The density is an artistic heuristic and cannot guarantee contour relevance. The contrast scale can change with analysis resolution, so outputs are not invariant under resampling.

#### `AdaptiveRegionGrowth.getCellMoments`

Read the existing summary for a row-major analysis cell. The region builder merges it into a separate accumulator. Changing the returned object would corrupt later reads of this cell.

#### `AdaptiveRegionGrowth.calculateCellContrast`

Look up the two representatives and use `ContourAnalysis.calculateContrast`. A distance of 0.4 at opacities 0.75 and 0.25 contributes 0.1. Hidden RGB cannot create a ridge.

#### `AdaptiveRegionGrowth.calculateNormalizedContrast`

Divide local contrast by the positive image-wide RMS scale. A local contrast of 0.2 at scale 0.1 gives 2, so the result has no unit and may exceed one.

#### `AdaptiveRegionGrowth.calculateSquaredContrastScale`

Square the stored RMS scale to normalize squared reconstruction costs. Two equal neighbor contrasts of 0.2 give a squared scale of approximately 0.04 even though their variance is zero. When there are no nonzero contrasts the scale and its square both default to one. This keeps uniform images finite without changing their zero losses.

#### `AdaptiveRegionGrowth.createWeightedTile`

A seed-allocation tile records its half-open lattice rectangle and integrated density. If its four cells have weights 1, 1, 1 and 5, its queue weight is 8. The split search aims to put weight 4 on each side when a legal lattice cut allows it.

#### `AdaptiveRegionGrowth.createIntegralTable`

Build two padded tables with this scalar operation. The first sums maximum neighbor contrast, which can be zero on uniform areas. Local averages from this table help set positive seed weights. The second sums those weights for seed placement. Add the running row sum to the entry above it. The entry at (x, y) covers [0, x) × [0, y). The zero border permits queries at either origin without special cases. Each table takes linear time and space in lattice size.

#### `AdaptiveRegionGrowth.sumRectangle`

For [x, X) × [y, Y) compute T(X,Y) − T(x,Y) − T(X,y) + T(x,y). The final term restores the top-left area removed twice. For rows (1, 2) and (3, 4), the second column sums to 10 − 4 = 6. Divide by cell count for mean contrast, or use allocation weights directly when choosing cuts. Subtracting similar floating totals can affect close decisions for either field. Color variance uses central moments separately.

#### `AdaptiveRegionGrowth.calculateLocalAverage`

Clip a square neighborhood to in-domain lattice cells, then divide its integrated contrast by the actual cell count, not the nominal square area. This avoids artificial darkness or attenuated contrast at domain edges. The fine/coarse mean is a modest multiscale approximation; no Sobel or Canny edge detector is claimed.

#### `AdaptiveRegionGrowth.placeSeeds`

Use median-weighted binary subdivision: repeatedly remove the allocation tile with greatest integrated density, then cut its longer dimension near the weighted median. The two children remain disjoint nonempty rectangles and their density is additive. Select each final tile's center as its site and sort sites by row-major index. Tile borders are not authoritative cuts. The nominal count is three sites per final piece (rounded historical oversampling of 2.65). When there are fewer than sixteen cells per nominal site, use individual lattice cells instead: a sparse set of sites can miss a small enclosed region, as the 9×9 island test demonstrated. Sixteen means a four-by-four neighborhood and is a practical cutoff, not a theorem. Singleton use is the finite-resolution case of the same graph objective, not an alternate public mode. No random jitter. The priority queue is bounded by site count; repeated median scans and the density array are transient.

#### `AdaptiveRegionGrowth.growRegions`

Initialize unique sites as occupied before processing the frontier. Each queue entry denotes a proposed addition along a path from an already-owned four-neighbor. Pop in increasing accumulated cost, then owner and cell ID. Skip an already occupied cell or a candidate that creates a point contact. On acceptance label the cell and offer its unclaimed neighbors. By induction every owner remains connected. If every current frontier becomes blocked by the simple-ring guard, begin a new region at the first remaining unclaimed cell instead of violating topology; the later merge graph attempts to reach the requested count. This is a greedy contour-aware flood, not a globally optimal multi-label shortest-path solution (site-dependent costs and topology constraints matter). Queue entries can duplicate competing paths, but each accepted cell expands once.

#### AdaptiveRegionGrowth.offerNeighbors

For a row-major cell, examine the four side neighbors. Check column bounds before adding or subtracting one and row bounds before adding or subtracting width. The last cell of one row must never become the left neighbor of the first cell in the next row.

#### `AdaptiveRegionGrowth.offerNeighborCell`

The local path increment is `1 + 2*(c(local pair)/s + c(site,next)/s)`. One is the grid step length measured in cell-step units. The two color terms respectively discourage crossing a visible edge and drifting far from the original seed color. Their shared factor 2 is empirical, selected from 0.5/1/2 on the comparison images, rather than a physical constant. Four-connected steps avoid unsupported diagonal-only growth. Aspects are approximately preserved by lattice selection, but the path metric is Manhattan, not exact Euclidean geodesic distance.

#### AdaptiveRegionGrowth.belongs

When testing a proposed addition, count the proposed cell itself or any cell already carrying that seed label. Outside coordinates return false. This lets the connectivity test examine a possible shape before committing a label.

#### `AdaptiveRegionGrowth.wouldCreateDiagonalContact`

Only the four corners of the proposed cell change occupancy. At each corner read the four quadrants with the new cell treated as belonging to the candidate owner; out-of-domain cells are false. Opposite filled corners with the other two empty make a self-touching ring, so reject. This is the same local discrete topology condition as the union guard, with a different proposed occupancy. It does not replace the final vector validator.

### Generators and editable seams

#### GeometryRefiner.explicitGeometry

Keep an existing explicit partition unchanged. For tiles, enumerate their real bounds in row-major order and build shared rectangular geometry. Partial edge tiles retain their smaller footprints. Subsequent refinement can move shared seams, so regular-grid assumptions no longer apply.

#### GeometryRefiner.countCurveControls

Sum zero for a line, one for a quadratic and two for a cubic across unique boundaries. A cubic shared by two pieces contributes two controls. This distinguishes geometric complexity when segment counts tie, without estimating effort in physical units.

#### BoundaryRefiner.reshapeBoundary

Require an existing interior seam with exactly two owners. Replace its shape under the same boundary ID and endpoints in a candidate map. Both owners pick up the replacement through their references. If validation rejects a crossing the prior geometry remains intact.

#### BoundaryRefiner.splitReference

A forward reference to A becomes A followed by B after splitting. The reverse direction must traverse reversed B followed by reversed A. Reversing only the segment directions would leave a discontinuity at the split.

#### PieceSplitter.splitPiece

Construct a proposed split between two outer junctions, then create a validated partition from that proposal. A chord that leaves a concave piece can have valid endpoints and still be unacceptable. Validation applies to the complete candidate.

#### PieceSplitter.findLoopStartVertexIndex

Scan the directed starts of the outer walk. A reversed reference starts at the stored end. Reject a missing endpoint. An interior point on a segment must first become a modeled junction.

#### PieceSplitter.copyLoopArc

Copy from the starting index up to but excluding the ending index, advancing modulo loop length. In a five-edge walk the arc from 4 to 2 includes indices 4, 0 and 1. The complementary arc can then form the other child.

#### `PieceSplitter.planSplit`

Separate proposing a split from publishing it. Walk the original directed outer loop between the selected endpoint vertices in both directions and close each walk with opposite references to the same proposed cut. Assign each existing hole to exactly one candidate child or reject. The temporary candidate maps support local path, shape and source scoring without validating every speculative cut globally. The plan computes provisional child and seam IDs from the original high-water marks. Only a successful replacement snapshot carries the advanced marks; a discarded or rejected plan does not change the original. The public split uses the same plan and publication; there is no second splitter.

#### `PieceSplitter.SplitCandidate.createValidatedPartition`

Copy the piece map, remove the replaced piece, insert both children, and construct a new `PieceGeometry` using the proposed boundaries and provisional child/seam high-water marks. The snapshot constructor validates the partition. Only a successfully constructed replacement carries the advanced marks; a rejected candidate leaves the input snapshot intact.

#### PieceMerger.mergePieces

Collect perimeter references from the first piece and cancel every seam shared in opposite directions by the second. Require a genuine common boundary. Reconstruct closed walks from the survivors, classify the exterior and holes, and validate the resulting partition. Two pieces touching at only a point cannot be merged this way. Opposed references of an enclosing ring and its insert cancel the hole.

#### PieceCleanup.measureGrains

Visit the current piece IDs and build an ordered map of measurements. Proposals then use a consistent snapshot. A committed edit can invalidate a neighbor's area and perimeter, so old measurements must not be treated as permanent.

#### PieceCleanup.measureGrain

Compute filled area from the piece path, use a tracing step proportional to √area and collect source statistics through the original mapping. A long sliver and a square can have the same area but different perimeters. Their color evidence also affects any proposed removal.

#### PieceCleanup.measurePerimeter

Sum chord lengths along sampled boundaries for every walk, including holes. Reversing a seam preserves its length. Approximation by chords can underestimate curved length, so this quantity is suitable for comparing cleanup proposals and does not certify a cutting distance.

### Automatic refinement

These sections explain the production implementation, including heuristic and numerical limits. See [mathematical and source provenance](#mathematical-and-source-provenance) for sources.

#### `GeometryRefiner.refine`

The three-argument overload converts an implicit tile grid to explicit rectangles and works on immutable geometry snapshots, even when no seams move. Row-major piece identities survive conversion. It protects IDs with manual colors or assigned materials from retirement. Their boundaries can still move. Optional cleanup can remove weak pieces and recover useful cuts. At the goal, a proposed removal requires a compensating cut; below it, skip removals and try recovery only. For example, with cleanup enabled, 150 starting pieces and a target of 150 remain at 150 if the exchange fails. Starting at 147 with target 150 may leave 147 if recovery fails. See the [cleanup decision table](#piececleanuprefinecount). Joining seam chains, fitting individual seams and adjusting flowing junctions all preserve the last valid snapshot on rejection. The method resamples the result from the original mapping and preserves surviving overrides.

The [unrestricted acceptance rule](#geometryrefineracceptunrestrictededit) allows limited loss for simpler cuts. The [four-argument overload](#geometryrefinerrefinewithpalette) authorizes rematching against a fixed palette. It retains implicit tile geometry and applies the constrained acceptance rule to explicit pieces. Both forms return a new design; the input is unchanged. Ordinary refinement turns this grid into individually editable pieces. Keep the original grid design for positive grout and tile assembly blueprints. When generating a new design, skip ordinary refinement on the copy intended for tile fabrication.

#### `GeometryRefiner.refineWithPalette`

The existing link label names the palette operation. Call `GeometryRefiner.refine(image, original, options, palette)`. This four-argument overload explicitly authorizes rematching within one nonempty immutable palette. Ordinary three-argument refinement still preserves prior material choices without rematching. The palette overload checks existing definitions for conflict, scores proposed footprint and count changes under the same palette, and refreshes representatives only after accepted geometry is finalized. Exact degree-two chain consolidation is validated separately, without invoking the edit-acceptance predicate. Manual overrides and material overrides belonging to previously absent/invisible samples retain their colors; surviving visible nonmanual pieces can be rematched, and an explicit prior material survives if resampling makes the piece invisible. All existing override IDs remain protected from retirement during automatic cleanup. An implicit tile grid retains its existing stock seams. There is no separate material generation mode and no change to the unrestricted generation objective.

#### `GeometryRefiner.refineDesign`

Separate the source and assignment lifecycle from geometric edits. Snapshot original assignments and classify two sets: IDs protected from retirement during cleanup (any override), and fixed colors for material-constrained scoring (manual and originally absent/invisible material overrides). Pass one acceptance policy into the shared geometry workflow: unrestricted edits compare affected-piece reconstruction and spend at most the starting simplification allowance; fixed-palette edits retain strict constrained nonincrease. Sample the final geometry using its retained source mapping and construct one complete replacement map. For surviving IDs, preserve the designated protected override or explicitly rematch against the fixed palette; new IDs receive new samples and, when authorized, material matching. An unrelated catalog is never silently chosen. The original design and raster remain unchanged.

#### `GeometryRefiner.refineGeometry`

Cleanup operates first, allowing a proposed merge plus replacement cut to be accepted as one transaction. Degree-two chains are then consolidated with exactly the same cutting locus and validated separately, bypassing the edit-acceptance predicate. Source-guided seam proposals, individually validated replacements, conservative straight fallback and flowing junction continuation use the same local acceptance policy. A shared edit-acceptance predicate separates the unrestricted and fixed-palette loss policies from the geometric proposal machinery; it does not introduce another refiner. A rejected candidate leaves the last valid geometry intact. With material constraints the count goal is optional and may remain unmet rather than accepting a higher-cost edit.

#### `GeometryRefiner.pieceChanged`

Piece IDs alone cannot reveal changed geometry: a reshaped shared boundary retains its ID, and a moved junction can leave both seam records unchanged. Compare the piece record (including directed loops), each referenced segment/control/join record, and both endpoint vertex records. A piece existing in the first snapshot but absent from the second is changed by definition. A different representation of the same locus may conservatively be rescored; it is safe to overinclude rather than omit an affected piece. Reshaped surviving pieces are changed in either direction; both owners of a changed shared boundary can be identified. To include introduced as well as retired IDs, compare in both directions.

#### GeometryRefiner.findChangedPieceIds

`findChangedPieceIds(a,b)` examines only IDs present in a: an ID absent from b or with a changed piece, boundary or referenced endpoint record qualifies. Call it in both directions to capture retired and introduced IDs; reshaped surviving IDs can occur in both results. For instance, splitting a single piece 1 into pieces 2 and 3 returns [1] from original to replacement and [2, 3] in the reverse direction. Comparing new against old identifies new and changed active pieces. The video coordinator resets color and material history for these pieces. Full regeneration clears all temporal state but advances the identity epoch. The original same-topology-only changedPieces helper is superseded.

#### `GeometryRefiner.acceptUnrestrictedEdit`

Let E₀ be the source scatter of each piece at the start of one invocation. Allocate a non-replenishing allowance 0.05 E₀ per starting ID. The 5% fraction is an empirical, dimensionless allowance from the geometry coherence study. It has no established perceptual threshold interpretation. Identify affected IDs in both validated snapshots using `pieceChanged`, then compute the sum of their original-source scatter. A reduction is acceptable; an exact tie requires geometric simplification. For an increase Δ>0, require strictly simpler geometry and both Δ≤0.05 E_before and Δ≤the sum of the affected starting IDs' remaining allowances. Spend Δ by reducing each affected remaining allowance proportionally. Improvements do not replenish the budget, retired IDs are not reused, and new IDs inherit no credit. Thus the sum of accepted positive increments is bounded by the starting allowance in real arithmetic, not by a repeatedly increasing denominator. No division by reconstruction loss or absolute tolerance grants a near-exact shape permission to lose a feature. Zero remaining allowance cannot pay a positive cost. Floating sampling noise can conservatively reject neutral edits. Separate calls have separate budgets; no persistent statistical state is introduced. Ordinary seam and fallback edits are scored independently; coupled junctions and explicit removal/recovery exchanges are scored as atomic operations under existing topology/source gates. The fixed-palette path retains its stricter zero-increase rule.

#### `GeometryRefiner.isSimpler`

Compare the number of unique cutting segments first. At equal segment counts, compare the number of Bézier control points (line zero, quadratic one, cubic two). This lexicographic description-complexity test prefers a straight cut when an adequate straight representation exists without introducing another weight or physical cutting-time model. Neither fewer segments nor fewer controls establishes fabrication suitability. As the candidate contains one independently considered seam or an explicitly coupled transaction, unchanged segments cancel from the comparison.

#### `PieceReconstructionEvaluator.calculateMaterialConstrainedError`

Resample each requested affected piece from original-source fractional coverage using the existing accumulator. If W=0, its visible color loss is zero. Otherwise select the nearest Oklab palette swatch to the new mean, or use a caller-specified protected color, and evaluate M2+W||μ-c||² with the existing central-moment method. Sum the complete constrained loss, including both within-piece and between-mean residuals. This permits comparing different geometries and piece counts, unlike only comparing palette excess loss. The supplied palette is fixed; there is no palette reselection inside candidate scoring. Display alpha remains separate from the approved visible-color error model. Independent tests sum direct pixel-to-swatch errors to check the identity.

#### `GeometryRefiner.acceptConstrainedEdit`

Find the affected pieces in each snapshot separately, including retired and introduced IDs. Compute the before and after sums with the same original source, fixed palette and protected colors. The palette stays fixed; each eligible mean is matched to its nearest swatch, without choosing a replacement subset. For example, if an edit improves one incident piece from 4 to 2 but worsens its neighbor from 1 to 4, the total changes from 5 to 6 and the edit is rejected. If a merge retires two pieces and creates one, compare their combined loss against the new piece's total. Use direct nonincrease comparison of computed loss, without an arbitrary gain tolerance. This is deliberately conservative; roundoff can reject an effectively neutral edit, and a visually preferable edit may increase this particular color objective. It is not a general artistic quality criterion. Whole-partition measurement is unnecessary for unchanged pieces, but the full topology validator still runs before evaluation.

#### `BoundarySimplifier.joinChains`

A staircase can consist of many authoritative boundary records. Join only successive internal edges with identical incident piece pairs and degree-two connecting vertices. Move intermediate endpoint coordinates into the join list, retain segment types and controls (reverse them when necessary), and keep the seed ID. Thus two lines A→B and B→C become one two-segment A→C boundary with join B, with identical geometry. Reconstruct both owners' loops and discard vertices no longer serving as endpoints. This is exact representation consolidation, not simplification of the locus. Full snapshot validation is the final authority.

#### `BoundarySimplifier.extendChain`

Walk from the current directed endpoint. A vertex with two incident edges has at most one continuation other than the arriving edge. Require the same ordered owner set and an unused edge; otherwise stop. Reverse the next reference if its stored direction points toward rather than away from the traversal direction. Prepending uses the analogous directed start rule. The used set terminates closed cycles, and degree-three or higher junctions cannot disappear. Each accepted edge is consumed once per chain.

#### `BoundarySimplifier.replaceLoop`

Map every old directed reference to its chain ID and direction. The new reversal flag is the XOR of the old traversal reversal and the old-to-chain reversal. For example a reversed old edge that was itself reversed in the chain becomes a forward chain reference. Deduplicate identical references and invoke the shared directed cycle reconstruction, rather than guessing loop order from an unordered set. Both sides of a shared seam still refer to one authoritative record; holes are reconstructed separately.

#### BoundarySimplifier.rebuildPartition

Replacing one directed loop must produce exactly one cycle, not simply the first returned cycle. The rebuild transaction now catches a rejected reconstruction as well as invalid final snapshot construction and returns the original immutable partition. A test injects inconsistent internal replacement data to exercise this fallback; no natural failure from valid input has been demonstrated.

#### `BoundaryCurveFitter.traceBoundary`

Retain every original segment endpoint. Straight segments need no extra samples; quadratic and cubic curves use `max(2, ceil(control polygon length / requested spacing))` equal steps in the Bézier parameter. The polygon length bounds the curve length but equal parameter intervals do not guarantee equal arc-length spacing. This trace is a working guide, not an exact replacement or a certified clearance bound. For an actual cut, the analytic segment representation remains authoritative.

#### `BoundaryCurveFitter.calculatePolylineLength`

Sum Euclidean distances between successive trace points. A 3-unit horizontal leg and a 4-unit vertical leg give length 7. The endpoint chord measures 5.

#### `BoundaryCurveFitter.calculateUnitDirection`

Divide the displacement by its length. From (0,0) to (3,4) the unit tangent is (0.6,0.8). Coincident points produce a zero vector, avoiding division by zero.

#### `BoundaryCurveFitter.calculateDotProduct`

Multiply corresponding vector components and add. For unit directions the result is the cosine of their angle. The cubic fit rejects a proposed endpoint direction with a nonpositive projection along the chord.

#### `BoundaryCurveFitter.offsetPoint`

Add the direction multiplied by signed distance to the point. At (1,2), direction (0,1) and distance −0.5 give (1,1.5). The displacement has the requested magnitude only for a unit direction.

#### `BoundaryCurveFitter.resampleTrace`

Let total trace length be L and n=ceil(L/h), at least one. Walk cumulative polyline lengths and interpolate at distances iL/n. Example: a trace (0,0)→(3,0)→(3,4), h=2, has L=7 and four intervals of 1.75 along the polyline; the sample at 3.5 is (3,.5). The chord from (1.75,0) to (3,.5) is about 1.35, shorter than the 1.75 traveled around the corner. This removes dependence on the original density of staircase vertices while preserving endpoints. One advancing edge index makes the pass linear in trace plus output length. Repeated zero-length spans are skipped.

#### `BoundaryCurveFitter.findPointAlongTrace`

Starting from an existing trace vertex, walk the polyline in the requested direction, subtracting each traversed segment length from the remaining probe distance. Interpolate on the segment where the remaining distance fits; clamp to the endpoint if the route is shorter. For instance, a probe 3.5 units along (0,0)→(3,0)→(3,4) arrives at (3,.5). Arc length, not vertex index, establishes the geometric neighborhood of an original corner. A raster staircase with many vertices does not automatically get a shorter probe than a long straight span.

#### `SeamGuide.calculateGuideScale`

The guidance convention uses one quarter of the side of a square having the target mean piece area: g = sqrt(A_mean)/4. Its value is in uniform geometry units, not raster analysis-cell pitch. For A_mean=0.04, the guide length is 0.05. Generation lattice resolution does not enter it. GeometryRefiner and PieceCleanup both use this shared calculation for seam guidance and cut recovery. Four is a retained historical engineering convention, not an externally established optimum or a fabrication tolerance. No numerical behavior changed in this consolidation.

#### SeamGuide constructor

Prepare a source-aware contour sampler and a trace for each boundary. The requested trace step is `0.85g`, where g is the supplied piece-relative guide length. Lines retain their endpoints; curves are sampled at equal parameter increments with the interval count based on control-polygon length. Subsequent resampling uses equal distances along each anchored polyline span. The traces supply fitting and fallback routes and clearance estimates without flattening the model in place.

#### SeamGuide.isContourRidge

Compare the measured cross-seam contrast with the nearby contrast estimate. A strict increase supports a local ridge. A broad uniform gradient can yield equal values and fail the test even though the two sides differ in color.

#### `SeamGuide.findCorners`

Before resampling, examine every original interior trace point. Probe backward and forward by the existing guide sample spacing. The unit arm dot product is cos(turn); the empirical .28 limit identifies turns exceeding approximately 74 degrees. Use the shared visible Oklab normal probes at the midpoints of both arms. Require their center contrast to exceed mean nearby parallel contrast, using the existing normal-search distance; a broad gradient does not by itself establish a localized ridge. Consolidate adjacent supported candidates into the strongest turn, keeping candidates separated by at least one guide spacing distinct. Endpoints survive; a closed trace without a retained interior point receives one interior anchor. Resample each anchor-bounded span, not the entire route. This is a source-supported artistic heuristic, not a general semantic corner recognizer. An unsupported original turn is eligible for movement, and a staircase is not frozen merely because each pixel step is a right angle. The previous resampled-index `BoundaryCurveFitter.findCorners` is removed.

#### `SeamGuide.calculateNearbyContrast`

The same mean of the two normal-offset contrast probes supplies the corner ridge comparison and the existing dynamic-programming reward. Each probe uses `calculateCrossSeamContrast` and the retained maximum normal shift; no second color metric or newly calibrated contrast threshold is introduced. This is a finite-scale contrast estimate, not an exact edge-localization test.

#### `BoundaryCurveFitter.fitBoundary`

Partition the guide at fixed anchors, fitting each interval using the same recursive routine. Store each fitted segment and its endpoint, remove the final endpoint from the intermediate join list, and preserve the boundary's shared vertex identities. A closed contour is anchored at both ends and at an interior sample, avoiding a single degenerate chord. No candidate fitting step itself grants permission to publish geometry.

#### `BoundaryCurveFitter.fitSpan`

First measure the largest point-to-chord distance relative to each sample's allowance. Prefer a straight segment when the largest ratio is at most one, in every style. Curved and flowing styles only attempt a cubic if the chord is inadequate. Otherwise estimate tangent directions from nearby samples inside the corner interval, fit a cubic, and check its error. If neither fits, let `n = last − first` be the sample-interval count and set `q = max(1, floor(n/4))`. Clamp the worst normalized chord-error sample index to `[first + q, last − q]` and recurse. Both spans shrink; the integer rule allows a split outside the exact middle half (for seven intervals, local indices 1 through 6 are allowed). The final fallback is a line between adjacent samples. Smooth internal subdivisions share tangent estimates; fixed corners do not require tangent continuity.

#### `BoundaryCurveFitter.fitCubic`

For endpoints P,Q and forward endpoint tangents u,v, choose controls `P + a × u` and `Q − b × v`. At chord-length parameter t the cubic is an endpoint-dependent base plus the two tangent terms `3a(1−t)²t × u − 3b(1−t)t² × v`. Minimize the sum of squared vector residuals by solving the two-by-two normal equations for a,b. Add diagonal regularization of 0.001 toward chord/3 handles (add 0.001 to each diagonal and 0.001 × chord/3 to each right-hand side). Divide by the determinant directly; there is no separate near-singularity test. Reject tangents not pointing forward, clamp handle lengths to 0.08–0.77 of the chord and reject backward control order. For a straight evenly spaced guide with aligned tangents, a=b=chord/3 gives the linear curve. The later sampled deviation checks and full cutting validator serve different purposes: a good sampled fit is not proof of valid topology. This adapts the historical constrained least-squares fit, not an externally imported optimizer.

#### `BoundaryCurveFitter.meetsFitCriteria`

Check the candidate at the guide's cumulative chord parameters and sample it in the reverse direction against closest points on the guide polyline. Forward checks prevent losing a guide feature; reverse checks discourage a curve bulging away between guide samples. The latter uses at least 16 intervals and an allowance associated with the nearest guide segment. This is a practical sampled error test, not a certified Hausdorff distance or a proof of simplicity. Geometry validation still checks the actual cubic controls and topology.

#### `SeamGuide.proposeBoundary`

Let g = √(mean piece area)/4 in geometry units. Identify supported corners before resampling, resample each anchored interval, limit neighbor averaging by estimated clearance and search for source-supported offsets. At an interior sample the initial fit tolerance is g times 0.54 for straight, 0.40 for curved, or 3.15 − (3.15 − 0.58) × support for flowing. Stronger support tightens the flowing fit.

Use the smaller of that tolerance and 0.42 times clearance, then apply a floor of 0.02g. Give each endpoint its adjacent sample's limit. Mean area 0.04 gives g = 0.05 and an initial straight tolerance of 0.027. Clearance of 0.04 tightens it to 0.0168, above the floor of 0.001. The scale is independent of the analysis pitch. Very short seams may be skipped. A proposal increasing the segment count is discarded. These artistic factors give no physical clearance guarantee.

#### `SeamGuide.simplifyOriginalBoundary`

After the guided pass, consider original two-owner seams that are still unchanged, including rejected, skipped and unchanged guided proposals. Only multi-segment polygonal seams are eligible. Use their original trace and supported corner anchors, with clearance-limited straight-fit tolerances. Propose only if the segment count decreases. The shared fitter uses no normal movement and produces line-only output; the candidate still needs validation and edit-policy acceptance.

#### `SeamGuide.chooseOffsets`

At each guide sample i enumerate seven offsets along the normal, bounded by the smaller of 0.65 times the guide length and 0.42 times the estimated clearance. States j and k are the current and preceding indices, 0 through 6 with center 3. The displacement is `(j − 3) × maximumDisplacement / 3`. Initialize the first center score to zero and other states to negative infinity. At each sample calculate the local reward and maximize the predecessor score:

```text
reward(j) = max(0, ridge − 0.80 × nearby) / 0.10 − 0.06 × abs(j − 3)
score(i,j) = max over k [score(i−1,k) + reward(j) − 0.16 × (j−k)²]
```

The positive-part clamp applies before displacement and transition costs. A ridge of 0.03 against nearby contrast of 0.05 contributes zero reward at the center. Endpoints and corners only permit the center. Backtrack from the final center, then move each free interior sample 30% toward the midpoint of its two neighbors, using the unsmoothed backtracked guide for both neighbors. Anchors remain fixed. This dynamic program rewards coherent contour tracking instead of zigzagging between isolated strong pixels. Cost is `O(n × 7²)` plus contrast probes; parameters are documented empirical adaptations, not a reconstruction guarantee.

#### `SeamGuide.estimateClearance`

Estimate the nearest distance from a sample to every other seam trace using the shared closest-point-on-segment calculation, capped at `3.15g / 0.42 = 7.5g`. Prune segments whose axis-aligned extents, expanded by the best distance, exclude the point. The normal offset search from the smoothed base uses `min(0.65g, 0.42 × clearance)`; for clearance 0.02 this is at most 0.0084 geometry units. Earlier neighbor averaging and later smoothing are separate movements. The current seam is excluded; other parts of it and exact curved clearance are not certified here. The full validator rejects intersections in a proposed edit. This is a guide budget rather than a fabrication spacing guarantee.

#### `SeamGuide.calculateEdgeSupport`

Divide sampled cross-seam contrast by the configured contrast scale and clamp to [0,1]. Half the scale gives support 0.5. Above the scale, support saturates at one. In flowing mode the result adjusts the fit tolerance locally.

#### `SeamGuide.calculateCrossSeamContrast`

Probe opposite sides of a seam in the direction perpendicular to its tangent, with geometric radius bounded below by half a source pixel under the mapping. Compare their unquantized Oklab samples using the shared squared-distance kernel, take its square root, and scale by the smaller opacity. This recognizes a visible chromatic transition and suppresses invisible RGB. A pure opacity silhouette with no visible colors on both sides is not a strong color ridge in this heuristic; cleanup separately protects opacity differences. It does not substitute a new reconstruction metric.

#### `BoundaryRefiner.applyCandidates`

Try each seam replacement in deterministic order against the latest accepted snapshot. Construct and fully validate the new partition, then score that seam's affected pieces using the caller's acceptance policy. A rejected seam changes nothing. Earlier batch validation could mask a destructive seam with an unrelated beneficial change when loss was assessed over the aggregate. Individual validation costs more but makes each independently accepted seam's justification local. A junction that moves several incident endpoints remains an atomic transaction, as does an explicitly enabled removal/recovery exchange. The old recursive batch splitting is removed.

#### `BoundaryRefiner.insertJunction`

Promote an existing internal join to an authoritative vertex, or bisect a single straight segment at its midpoint. Split the seam into two records, preserve the first ID and allocate the second, and replace all directed references in both owners' loops (reverse traversal uses the second seam first). This changes topology but not the geometric locus. The current recovery helper does not subdivide a single cubic with no existing join. Publication invokes the full validator; rejected trial sites do not change the original.

#### `JunctionRefinement.refine`

Inspect interior vertices with exactly three incident seams. Orient each arm away from the vertex and estimate its broad direction using the first outward trace sample at or beyond a cumulative distance of 5.1 [guide lengths](#seamguidecalculateguidescale), or the end of the arm if that distance is not reached. Near direction describes the immediate cut; broad direction describes the dominant contour. Choose a principal pair only when clearly supported, and update the vertex and all incident arms together. Exterior and higher-degree junctions stay anchored. Each accepted snapshot becomes the next input, preserving identities and topology.

Each proposed fully validated three-arm transaction is also submitted to the shared acceptance policy; for fixed-palette refinement all incident pieces are included through changed endpoints and boundaries.

#### `JunctionRefinement.findContinuation`

For two outward unit arms u,v, -u·v is one for an opposed pair and .5 at a symmetric 120-degree Y. Evaluate all three possible pairs using broad opposition plus .22 times average source support. Require a minimum opposition, reject already aligned pairs and protect strong corners, and demand a margin of .045 over the second candidate. Symmetric geometry and equal support tie, but symmetric geometry alone does not imply a tie. For straight 120-degree arms with supports 0.6, 0.6 and 0, the three pair scores are 0.632, 0.566 and 0.566, a lead of 0.066. The first pair is eligible; geometry and acceptance checks still decide whether it moves. Already-aligned pairs are excluded individually. These thresholds are historical contour-continuity choices adapted to current source probes.

#### `JunctionRefinement.applyJunction`

Project the old junction onto the chord between the selected broad arm points. Limit the move to the smaller of 1.10 [guide lengths](#seamguidecalculateguidescale) and 15% of the shortest immediate arm. If cross-seam contrast falls, keep the old vertex position. The arm controls can still change. All incident seams receive the same endpoint record, and opposite tangents are proposed for the principal pair. Each is used only when it points forward toward that arm’s first outward segment endpoint, as described by [adjustArm](#junctionrefinementadjustarm). A new snapshot validates the whole change; an unsafe fit leaves all three arms and vertex unchanged. This is a local chord continuation, not the historical full joint multi-arm curve search.

#### `JunctionRefinement.adjustArm`

Work in outward direction even when storage is reversed. Use a proposed tangent only when its dot product with the direction from the moved junction to the first outward segment endpoint is positive. Then form a cubic first control along the tangent with handle length one third of that segment chord. Preserve the old remote cubic control, use Q+(2/3)(C−Q) for a quadratic, or interpolate from the segment endpoint toward the old junction by one third for a line. With no forward tangent (including a side arm), a line remains a line, a cubic translates only its near control with the endpoint, and a quadratic translates its control by half that displacement. Reverse back for storage and change only the first outward segment. This preserves shared endpoints, not necessarily global curvature continuity.

#### `PieceCleanup.refineCount`

Measure every piece's area, approximate perimeter and source moments. Process starting grains in increasing area and ID; newly merged pieces are not new origins in this pass. Let A be total domain area divided by the requested count, a the grain area, b its neighbor’s area and C approximate perimeter squared divided by area. No geometric units remain in C.

| Decision | Actual rule |
|---|---|
| Above the goal | Excess count bypasses the small-grain, compact-grain, near-color, relative-area and contact gates. The shared gates below, protected IDs and complete-edit acceptance remain mandatory. |
| At the goal | Require `a < 0.31A`. Skip if `a > 0.19A` and `C < 26.4`. For two visible means farther than 0.02 apart, require `a ≤ 0.16A`. Also require `a ≤ 0.48b` and shared length at least `0.85 × sqrt(a)`. |
| Shared merge gates | Protect override IDs (both origin and neighbor). For two visible means reject Oklab distance above 0.10. Reject absolute mean-opacity difference above 0.10, average edge support above 0.40 or zero contact. If `C > 64`, union compactness must strictly improve, estimating union perimeter by subtracting twice the shared length. Rank by added scatter per removed length, then neighbor ID. |
| At or below the goal | At the goal, the first valid merge and its compensating split are one transaction. Failed recovery returns the pre-merge snapshot and ends the search. Below the goal, skip removal and try recovery only until the target or the first unsuccessful search. |
| Recovery | Short loops can gain new sites. Each child needs at least `0.25A` and `C ≤ min(120, max(64, parent C))`. A square has C = 16; each half of an equal rectangular bisection has C = 18, so the shape gate alone permits that increase. Sustained contour support, local validity, positive gain, global partition validation and the caller’s acceptance policy still apply. |

The search is deliberately conservative; a better exchange elsewhere may exist. No failed recovery can commit an unbalanced removal at the target. Above the goal accepted removals reduce the excess toward the goal, but reaching it is not guaranteed. See the [generator and refinement source relationships](#generator-and-refinement-source-relationships) for the origins of these thresholds. The separate 0.10 opacity and Oklab distance gates operate in different units; neither has externally established calibration.

The material-constrained path checks a proposed merge plus recovery cut against the pre-merge snapshot, not independently against the intermediate one. Above the target, a merge must satisfy the same complete-edit cost policy. Existing overrides remain protected from retirement.

#### `PieceCleanup.recoverCut`

Rank eligible pieces by total source scatter; try the highest-error pieces first. Enumerate at most eight spaced outer sites, including inserted straight midpoints where useful. Plan a chord split locally using the shared splitter; check minimum child area, shape compactness, sustained contour support, containment and overlap before source sampling. For positive combined weight, stable gain is `w1 × w2 / (w1 + w2) × ‖mean1 − mean2‖²`; if either weight is zero the gain is zero. Rank by gain times support and validate promising candidates globally. A perfect uniform piece offers no useful split. This is a bounded search over straight cuts, not a complete recovery of the historical merge lineage. It can stop early and miss a curved or nonlocal cut.

After publication of a valid ranked split candidate, apply the supplied complete-transaction predicate. If it fails, try the next ranked candidate instead of committing a worse fixed-palette result.

#### `PieceCleanup.scoreCutSupport`

For chord length L and [guide length](#seamguidecalculateguidescale) g, divide the chord into n = max(2, ceil(L/g)) equal intervals and probe their midpoints. Return zero if the mean support falls below 0.17 or fewer than two consecutive probes reach 0.17. Otherwise return 0.55 × mean support + 0.45 × (longest supported run / n). A single strong edge crossing cannot qualify the whole chord. These weights and thresholds are empirical.

#### `PieceCleanup.prepareRecoverySites`

A simple quadrilateral has only four corner sites, so its only nonadjacent corner chords are diagonals. Before recovery, try inserting shared midpoint junctions (or promoting original joins) to make across-piece cuts possible. Keep IDs and loops valid at every insertion. Limit site enumeration rather than tessellating every cut. The prepared partition is a local candidate: if no acceptable cut follows, the original topology is retained.

#### Retained cleanup and sampling constants

`ImageSampling.RECTANGLE_EDGE_ROUNDOFF_ULPS` names the existing four-ULP raster-edge allowance; it permits minor floating-coordinate rounding before clamping to the source edge, not a physical tolerance or a proof of exactness. `PieceCleanup.PERIMETER_PROBE_DIVISOR` names the existing sqrt(area)/16 sampling spacing. `RECOVERY_TRACE_SPACING_FACTOR` names the existing factor 10 applied to the geometry flatness when estimating seam lengths for ranking. The latter two are retained empirical implementation choices; no external coefficient derivation was established. At target count cleanup stops after the first validated merge whose recovery fails; it is not an exhaustive exchange search.

### Output coverage

#### MosaicRenderer.render

Compute the height by rounding width × reference height / reference width. Enforce one row minimum and checked integer conversion. A geometry area scales by the product of the two raster scale factors. The native clipping allowance is the partition area tolerance scaled by that product and capped at 0.5/255 square pixel, half an opacity step for full coverage. It is distinct from the base per-pixel coverage tolerance in [writeAndClearRow](#mosaicrendererrowwriteandclearrow). Both geometry types share the row accumulator. The final raster still requires W × H pixels.

#### MosaicRenderer.renderTiles

Map the top and bottom of the output row back through the height ratio and divide by tile size. Floor to get candidate tile rows and include one neighbor on either side to guard against boundary rounding. Project actual tile corners, including partial tiles. Skip vertical intervals outside the row or only touching it. Accumulate all relevant columns before writing and clearing that row. Many tile rows can contribute to a single downsampled row.

#### MosaicRenderer.renderPieces

Create an even-odd path with holes for each piece, transform it into raster coordinates and retain a Java2D area, bounds and display color. Sort by minimum y. Before writing row y, admit regions starting strictly before y + 1 and retire those ending at or before y. An edge coincident with a row boundary contributes zero across it.

Suppose two opaque regions span the same column. The upper ends at height 1.25 and the lower begins there. At row 0 only the upper region is active. At row 1 both contribute with heights 0.25 and 0.75. At row 2 the upper one has expired. Combine both contributions before writing row 1 to avoid an artificial seam. Rectangles take the analytic intersection route. Other shapes require clipping because a bounding box can enclose holes and empty corners.

Sorting P regions costs O(P log P). Further work follows the number of active regions per row, candidate pixels and intersection complexity. Tall intricate pieces can remain active throughout. Only the accumulation buffers are O(width). The paths, region bounds and final image require additional storage. Native clipping retains its numerical limits.

#### MosaicRenderer.Row constructor

Allocate separate arrays for coverage, visible alpha and three linear channel sums. Also track contribution counts and native clipping flags. Width 1,000 needs 5,000 double slots, 1,000 integer slots and 1,000 boolean slots regardless of height.

#### MosaicRenderer.Row.addRectangle

Iterate columns from floor(left) to ceil(right) exclusive, clipped to raster bounds. Multiply horizontal by vertical overlap. A rectangle covering [0.75, 1.5] horizontally for half a row contributes 0.125 and 0.25 to the two pixels. Integer boundaries contribute nothing to the next column.

#### MosaicRenderer.Row.addArea

Restrict columns by the bounds, then compute intersection with each unit pixel. Empty coverage adds nothing. A positive result different from one flags native clipping for the later coverage check. A hole inside a large bounding box can yield zero. The common accumulator receives actual area contributions without normalizing every pixel to full coverage.

#### `MosaicRenderer.Row.addPixelContribution`

For each piece/pixel intersection g, accumulate geometric coverage g, visible alpha `g × a`, and premultiplied linear RGB `g × a × c`. Example: equal opaque black and white halves give linear light 0.5, encoded sRGB about 188 (not 128). If one half is fully transparent, output is the other color with alpha 0.5.

#### `MosaicRenderer.Row.writeAndClearRow`

Divide premultiplied color by actual alpha only when positive, encode straight sRGB, and check geometric coverage separately. Do not normalize geometry gaps. The base tolerance is `64 × ulp(double(max(width,height))) × max(1,count)`, where count is the number of nonzero contributions to the pixel. A pixel flagged for native clipping uses the greater of that tolerance and the scaled, capped native allowance described under [render](#mosaicrendererrender). The native diagnostic allowance is provisional; full topology validation remains mandatory. Each successful pixel write clears that column’s color, coverage, alpha and diagnostic state for the next row. Row buffers bound working raster storage by width, apart from prepared paths and output image.

#### ComparisonGrid.compose

Lay out the supplied labeled previews in deterministic row-major order, scale each to fit its allocated thumbnail rectangle while preserving aspect ratio, and reserve a caption area. This is a presentation operation: it never changes the mosaic geometry or source mapping. The caller can use it without filesystem operations. Invalid dimensions and a raster exceeding the explicit pixel budget throw IllegalArgumentException. Overflow of checked layout arithmetic throws ArithmeticException.

### Material and palette workflow

#### MaterialCatalog constructor

Require a nonblank namespace and verify every material belongs to it. Insert by local ID in a sorted map, rejecting duplicate keys even when swatches match, then freeze the values. Preparation is O(M log M). A tie follows string order, so row-10 can precede row-2.

#### MosaicMaterial constructor

Require nonblank catalog, local ID and display name. A product code may be absent but cannot be blank when present. Neither display name nor swatch alone identifies a material. Two catalogs can both contain an Oak.

#### `MaterialCatalog.validateDefinitions`

A local identifier does not identify a product globally. The ordered pair (catalog namespace, local ID) does. For instance, catalog A's product `17` and catalog B's `17` can have identical encoded color and still require different stock. A definition includes the display name, optional original product code and display ARGB. Repeated equal definitions are expected when many pieces use one product; different definitions under the same pair indicate inconsistent data, not an opportunity to choose one silently. Nested maps check each namespace and local ID without using concatenated strings that could collide. Catalog construction is stricter: any duplicate local ID in a catalog is rejected, even an identical row. The caller owns namespace uniqueness and versioning; no random IDs or hidden catalog registry are introduced.

#### MaterialColorMatcher constructor

Require a nonempty catalog and convert each swatch to Oklab in catalog order. One cached entry per material costs linear space. Reuse the conversions for all pieces. Equal swatches keep separate identities.

#### MaterialColorMatcher.findNearestIndex

Start with index zero and compare squared distances in order. Replace only on strict improvement. With distances 0.09, 0.01 and 0.01 index one wins. This is an exhaustive linear search for a single input.

#### MaterialColorMatcher.findNearestColor

Return the cached color at the winning index. An unrounded mean can be compared directly, even if the winning product displays differently. Duplicate swatches do not uniquely identify a product. Request the material for inventory.

#### `MaterialColorMatcher.findNearestMaterial`

Let visible source samples have weights w_i and Oklab coordinates c_i, total weight W, and mean μ. Expanding Σ w_i||c_i-m||² about μ yields Σ w_i||c_i-μ||² + W||μ-m||² because the mixed term is zero. The first term is constant for a fixed piece. Thus the closest eligible catalog coordinate minimizes constrained error without rescanning the image or converting μ to clipped RGB. For a sample with W=3 and two swatches at squared distance .01 and .04, their extra loss is .03 and .12, respectively. The prepared matcher decodes each swatch once. Tie order uses local material ID within an explicitly namespaced catalog. Ineligible materials must be excluded by the caller; a fully invisible or absent sample has no nearest visible-color decision. No physical opacity/background policy is inferred. This method uses the same Oklab distance kernel as the statistics.

#### MaterialToPieceAssigner.isEligible

Require a visible representative and no manual override. An existing material alone does not protect the piece from reassignment. A transparent manual override is intentional and remains protected.

#### `MaterialToPieceAssigner.assignMaterials`

First prepare the catalog definitions and check them against the current assignments, including skipped overrides. Eligibility is a visible sampled mean and no manual override. An absent representative and a transparent representative are both skipped but counted separately; a previous explicit material remains intact. A visible existing material is deliberately eligible for rematching when this operation is invoked. Construct one operation-local matcher, replace eligible assignments with new immutable records preserving their samples, and publish the complete map once. An empty catalog is permitted only if nothing is eligible; otherwise fail before publication. The result counts explain the automatic assignments versus preserved states. Display alpha comes from the selected swatch, not from the source opacity; neither is a physical material property.

#### `PaletteGenerator.collectSamples`

For piece i let μ_i be its unquantized Oklab representative and α_i its average sampled opacity. Weight w_i = A_i α_i, where A_i is geometric covered area in original-source pixel-square units. For implicit tiles use the existing mapped rectangular bounds, including truncated edge tiles. For explicit pieces map the native path, including holes, back to the source and integrate its area with the existing polynomial contour integration. This agrees with the visible-area statistics mathematically, subject to the existing native clipping/roundoff differences. Exclude manual, absent and invisible samples. Example: a 4-pixel-area piece at opacity 0.25 contributes the same weight as one fully opaque pixel. Do not estimate weight by the number of pieces, or quantize the representative to display RGB.

#### `PaletteGenerator.calculatePaletteLoss`

For a fixed piece, the existing variance decomposition is S_i + w_i ||μ_i - m||². Since the unrestricted within-piece scatter S_i is constant when only colors change, the part affected by a nearest-swatch palette P is L(P) = Σ_i w_i min_{m∈P} ||μ_i-m||². A zero loss here does not mean perfect source reconstruction: the within-piece variation may remain large. This is an exact assignment-dependent objective in real arithmetic; the stored means and analytic area calculation are floating approximations. The method scores only eligible automatic assignments, not actual preserved manual or absent/invisible overrides. For actual source-reconstruction loss, use original-source moments and the constrained evaluator. When no eligible samples exist, loss is zero; an empty palette with eligible samples is invalid.

#### `PaletteGenerator.calculateCandidateLoss`

Store only the current nearest squared distance d_i for each sample. For a proposed decoded swatch m the new minimum becomes min(d_i, ||μ_i-m||²), so calculate the weighted sum without building a dense piece-by-catalog table. For example, if two samples have weights 2 and 1 and current distances 0.04 and 0.01, the current loss is 0.09; a candidate at distances 0.01 and 0.02 reduces it to 0.03. `updateNearest` applies that same minimum after the winning candidate is accepted. The candidate sweep and nearest-distance update use the existing `Oklab.squaredDistance` kernel. No empirical coefficient or secondary distance is introduced.

#### PaletteGenerator.updateNearest

For each sample take the smaller of the existing minimum and its squared distance to the new swatch. Previous minima [0.08, 0.03] and new distances [0.02, 0.06] yield [0.02, 0.03]. This linear update assumes earlier choices remain available. Removing a winner can increase a minimum.

#### `PaletteGenerator.selectPalette`

Start with every d_i = positive infinity. The first candidate with minimum weighted loss is the best single eligible swatch. At each subsequent step choose the unused candidate minimizing the resulting loss (equivalently maximizing improvement). The catalog is ordered by local ID and strict comparison retains the first candidate on exact ties. Stop at the requested maximum, exhaustion or no strict improvement. This is a maximum useful palette size rather than a guarantee of that many assigned products. With no visible eligible samples the result is an empty subset, including for a header-only catalog. With eligible samples, an empty catalog is rejected by the material matcher. Greedy selection is inspired by the historical PaletteReducer's area-weighted reduction, but the present objective operates directly on retained Oklab means, not previously quantized catalog assignments. It is a deterministic subset-selection heuristic, not a global optimality theorem. Work for K greedy additions is approximately O(KMN) for M swatches and N eligible pieces, plus geometry area measurement; prepared swatches and distances need O(M+N) additional storage.

#### `PaletteGenerator.improveBySwaps`

Greedy choices are irreversible unless subsequently reconsidered. Visit the selected slots in their original greedy order once. For a slot, reconstruct each sample's best distance among the other selected swatches. Evaluate each unused replacement exactly as an addition to that smaller set. Replace only if total nearest-palette loss is strictly lower, keeping the first ID on replacement ties. Example: a first greedy choice between two color clusters may be a compromise; after adding one cluster color, swapping the compromise for the second cluster color can improve the set. Recompute other distances because the removed swatch may have been the unique best for a sample. One sweep limits work to roughly O(KMN+K²N) without new tuning parameters or arbitrary numeric convergence thresholds; it need not converge to a local optimum or guarantee monotonic results between independently selected palette sizes. No dense distance table is retained.

#### `PaletteGenerator.generatePalette`

Use the same selector rather than implement another clustering engine. Collect distinct opaque clipped-sRGB encodings of the eligible original means, identify each virtual swatch by its encoded ARGB within the caller-supplied namespace, and score those candidates against the original unquantized means. Out-of-gamut clipping can change candidate colors; it does not change the stored samples. The caller may assign the resulting virtual materials explicitly, at which point swatch alpha controls display, or leave the design unrestricted, preserving sampled opacity. These virtual colors are not measured commercial products and are not automatically introduced into an external catalog.

#### `SameMaterialMerger.merge`

The material policy is explicit: only adjacent pieces with the same namespaced material identity and consistent definition may be joined. Neither a matching RGB nor the same product code is sufficient. Use sorted piece IDs and sorted adjacency, attempt a validated `PieceMerger` union, then resample the fresh piece identity from the original image and keep the selected material. Repeat after rebuilding adjacency because the union changes neighboring relationships. Stop at the caller's positive count floor or when no valid union exists. Manual and unassigned pieces are excluded; implicit grid seams are never converted or removed. Algebraically, representing a disjoint union by the same swatch preserves total source-to-swatch error even though unrestricted scatter and palette excess change individually. Native coverage and rounding still affect numerical measurements. This operation removes cuts only when explicitly requested, not during ordinary assignment.

#### MaterialCsvCodec.decode

Parse comma-separated records with the exact `id,name,product_code,argb` header and four fields. The caller supplies catalog identity. An empty product code becomes absent. A quoted comma stays inside the field.

#### MaterialCsvCodec.decodeHistorical

Choose the semicolon dialect explicitly. Check the legacy header, compare the six-digit hex value with the independent RGB triple and derive IDs such as row-1 from record order. Reject a disagreement. Save canonical data before reordering to retain the generated IDs.

#### MaterialCsvCodec.encode

Write one canonical record per material in order. Quote each text field. Format the swatch with a leading # and eight uppercase hex digits independent of locale. This preserves leading zeros and signed Java bit patterns. Supply the catalog ID on read.

#### MaterialCsvCodec.parseHex

Require six or eight hex digits after # according to dialect. Parse through a long so FFFFFFFF fits before narrowing to its 32-bit pattern. Supply alpha 255 for a six-digit value.

#### MaterialCsvCodec.quote

Double each embedded quote before enclosing the entire field in quotes. The name `Oak, "A"` becomes `"Oak, ""A"""`. Splitting text at every comma would destroy this field.

#### `MaterialCsvCodec.parseRows`

The shared parser distinguishes an unquoted field, an open quoted field, and a closed quoted field awaiting a delimiter or record ending. Inside quotes a delimiter or newline is literal text; doubled quotes decode to a single quote. Outside quotes a comma (canonical format) or semicolon (historical format) commits the field, and CRLF commits one record. The final synthetic record ending flushes a non-newline-terminated last row but never invents an extra blank record. For example `a,"Blue, dark",,#FF112233` has four fields, including an empty product code. Invalid quote placement is rejected rather than repaired. This independently written parser implements the documented project format, not a claim of comprehensive RFC 4180 conformance.

#### `MaterialCsvCodec.decodeRows`

After parsing, check the exact schema and four-field record shape before constructing materials. Canonical `#AARRGGBB` preserves display alpha. Historical `Color Name;Color Number;Hex;RGB` stores opaque colors; the two redundant color fields must agree after independently parsing each. Historic codes and names are not unique (the supplied Behr file contains 4,696 rows but only 4,656 distinct codes). Assign deterministic `row-<data-row>` IDs without changing names or coalescing products. A reordered historical file must use a new namespace or explicitly manage stable IDs in canonical format. Canonical encode/decode preserves all data under the separately supplied namespace. Raw historical data stays caller-owned; redistribution rights are not established.

### Saving designs and publishing results

#### MosaicJsonCodec.encodeDesign

The editable geometry is the source of truth, so the native writer copies IDs, topology and primitive controls directly. It never derives polygons from rendered pixels. Assignments refer to material identity by a pair of namespace and local ID rather than a concatenated ambiguous string; definitions are collected once. The source and sample records already express the required units, so they do not need another domain model. Jackson performs JSON syntax and record encoding (RFC 8259; FasterXML 2.21 LTS). Exact native round trips were exercised using Jackson 2.21.9; the schema preserves the distinct null states without deriving display colors.

#### MosaicJsonCodec.decodeDesign

Deserialization first parses a strict JSON tree and verifies that the version is an integral, representable, supported integer before any typed record binding. This version gate follows the final Glitch Lab RecipeJsonCodec precedent; it avoids treating malformed future-format fields as current-domain data. Jackson then binds known record types, and domain constructors reconstruct and validate the complete graph. Regular getter discovery remains enabled for record components; derived Boolean getters are disabled. Unlike Glitch Lab, nullable reference fields are intentionally accepted for absent samples, transparent means, overrides and geometry variants. Duplicate names are rejected at the parser, duplicate IDs at the index construction, and missing/unknown material references at assignment assembly. Only a complete validated design is returned. Null sample and null color inside a zero-opacity sample intentionally have different meanings. No class-name-based dispatch or source-image access is allowed.

#### `MosaicJsonCodec.indexById`

Insert entries into a sorted map in the order received. IDs 7 and 2 yield iteration order 2, 7. A second 7 fails even if both records describe identical geometry. Silent replacement would hide a malformed document.

#### MosaicJsonCodec.encodeGeometry

Tag the representation and save the domain. A grid needs its side length. An explicit partition needs ordered vertices, encoded boundaries, pieces and two allocation high-water marks. If ID 19 retired and 18 is the largest survivor, saving only 18 could permit reuse of 19. Store shared boundaries once.

#### MosaicJsonCodec.decodeGeometry

A tile grid has no explicit seam graph, so its tile side and domain suffice; it must not be inflated into a piece geometry. Explicit geometry restores all vertices, seam primitives and directed loops before construction of `PieceGeometry`. The high-water marks cannot be calculated from current maximum IDs, because removed identities must not be reused. The constructor runs the same full validator as ordinary generation and editing.

#### MosaicJsonCodec.encodeBoundary

A boundary owns an ordered sequence of primitives and interior joins, while the vertices own the endpoints. Writing the controls and joins rather than a sampled trace preserves the actual geometry and avoids duplicating the endpoint coordinate authorities. The line/quadratic/cubic type names are schema tags, not Java class names.

#### MosaicJsonCodec.decodeBoundary

The fixed tags select a known mathematical primitive and require exactly its number of controls. This makes reconstructing Bézier data straightforward without default polymorphic deserialization. `Boundary` validates list structure; the partition validator checks geometry and topology in context.

#### MosaicSvgCodec.encodeDesign

A shared cutting boundary is drawn once, not repeated independently for each incident piece. The viewBox uses the existing normalized geometry units and the displayed dimensions are reference pixels. The stroke width is one reference pixel for viewing, not kerf or physical thickness. Tiles remain implicit and export a read-only grid outline. SVG 2 chapter 9 supplies the path command semantics; the own-format metadata is a local design decision.

#### `MosaicSvgCodec.formatViewBox`

Emit zero origin and the two geometry extents. A 2:1 reference domain has the SVG `viewBox` value `0 0 1.0 0.5`. The spelling of the XML attribute belongs to the format.

#### `MosaicSvgCodec.encodeGridPath`

Trace the horizontal and vertical grid lines, clamping the last edge in each direction to the reference dimensions before scaling. For width 25 and tile size 10 the reference x coordinates are 0, 10, 20 and 25.

#### `MosaicSvgCodec.readPositiveId`

Read the named XML attribute as a signed Java integer, then require a value greater than zero. Missing, malformed and overflowing text fails parsing. A positive value still needs to match the expected topology.

#### MosaicSvgCodec.encodeBoundaryPath

The forward endpoint sequence is start vertex, interior joins, final vertex. Each line needs one endpoint, each quadratic one control and an endpoint, each cubic two controls and an endpoint. Writing those directly into M/L/Q/C commands preserves the actual parametric curve instead of flattening it. Closed seams return explicitly to their start coordinate.

#### MosaicSvgCodec.calculateBaseFingerprint

An edit needs a definite original geometry and source mapping. A SHA-256 mismatch guard hashes their version-one deterministic record representations, separated by a zero byte; SHA-256 comes from the Java standard provider (FIPS 180-4). This is not a signature or a cross-version canonical encoding. It intentionally does not bind assignments, since the supplied original design controls their current values. Native JSON remains the durable archive.

#### MosaicSvgCodec.decodeDesign

The import uses the caller's explicit original design and checks the version, base digest and fixed coordinate system. Tile edits are rejected rather than materializing an implicit grid. Explicit path edits are assembled and then validated before returning a new design. The original design and its assignment map are never changed. Unsupported SVG constructs are rejected; arbitrary artwork is not repaired.

#### MosaicSvgCodec.importPieceGeometry

Existing boundary identities identify which shared seams are replaced; record equality distinguishes unchanged geometry from modified primitives. Domain boundaries and authoritative endpoint vertices cannot move. A changed shared seam affects its two incident pieces, so both sampled colors become stale. Explicit overrides survive on the same piece identity; split children receive fresh IDs and no inherited assignment. New cuts call the existing PieceSplitter after the batch of replacements has passed full validation. Coupled edits are considered together and the entire operation is transactional.

#### MosaicSvgCodec.parseBoundary

The parser reads a strict whitespace-delimited subset of SVG 2 absolute path data. Its first and last coordinate pairs must equal the stored authoritative vertices. Intermediate endpoint coordinates become the existing domain join list; controls become the existing segment records. Unsupported commands are not converted approximately. The assembled seam is not considered valid until the complete partition passes the validator.

#### MosaicSvgCodec.parseRoot

JAXP (Oracle Java 21 security guide) handles XML syntax with secure processing enabled. Explicitly rejecting document type declarations and external DTD/schema access eliminates the intended entity/resource loading paths; XInclude and entity expansion are disabled. The root and direct path attribute allowlists exclude scripts, images, styles and transforms. This is an interchange parser, not a browser, and not a claim of immunity to resource exhaustion on arbitrarily large documents.

#### MosaicSvgCodec.appendPoint

Add a separator to a nonempty path. Write an optional command, then the decimal x and y separated by a space. In `Q 0.5 0.25 1.0 0.0` one quadratic command covers a control and an endpoint. Java's double conversion avoids fixed decimal truncation of shared coordinates.

#### MosaicSvgCodec.readNumber

Require a remaining token and check the supported decimal grammar before parsing. An extreme exponent can overflow even with valid syntax. Point construction supplies the finiteness check.

#### MosaicSvgCodec.readPoint

Consume exactly two coordinates in x, y order and construct a point. A truncated pair fails at the missing coordinate. Containment and agreement with incident boundaries require the reconstructed geometry.

#### MosaicSvgCodec.requireAttributes

Check the attribute count and every expected name. Count alone could accept a transform in place of an identity. Checking only required names could silently ignore a transform that changes the drawing.

#### MosaicSvgCodec.childElements

Walk direct children in order, skipping comments and blank text. Accept only empty path elements with the expected namespace and tag name. An enclosing group or a path with nested content falls outside the editable subset.

### File exports and output ownership

#### DesignFiles.readImage

Use an ImageIO reader to inspect the encoded dimensions before full raster decode. Check their product against the caller's pixel cap and close native reader resources; the path and I/O errors belong to the application layer rather than the core generator.

#### DesignFiles.readEditedSvg

Read the file as UTF-8 and supply its text and the original design to the in-memory importer. The original establishes the correspondence between paths and editable pieces. A visually similar standalone illustration need not preserve that contract.

#### DesignFiles.exportDesign

Pass a writer for the design and requested rendering to the bundle publisher. Successive writes occur in staging, keeping a partially written bundle out of the destination. A write failure must propagate.

#### DesignFiles.writeDesign

Write the existing JSON and own-format SVG codecs' results together with a preview from the existing renderer. No alternate persistence representation or geometry calculation belongs in the file API.

#### DesignFiles.publishBundle

Resolve the caller's actual existing parent to its real path before attaching the unchanged ordinary final component. Do not lexically normalize away traversal: if /work/link points to /archive/sub, the path /work/link/../bundle on a filesystem resolving the link first selects /archive/bundle, not /work/bundle. Empty paths, roots, terminal dot components and nonexistent or nondirectory parents are rejected. The same helper, `OutputWorkspace.resolveDestination`, serves explicit video, design bundle and PNG destinations. It does not follow the final component.

Create a private sibling staging directory for one explicit caller destination. Require a nonexistent destination; publish only after all selected outputs succeed. On failure attempt to delete the invocation-owned tree (or the single PNG staging file for `writePng`), without touching arbitrary caller directories. Preserve the original failure and attach any cleanup error as suppressed. The CLI has a separate, narrowly scoped authorization for replacing its designated output tree.

#### DesignFiles.exportComparison

Call the same design export and rendering operations for each supplied named design. Display labels may contain ASCII letters, digits, underscores, hyphens, spaces and plus signs, starting with a letter or digit. Use the label verbatim in the grid, followed by the actual piece count. Normalize the directory component to lowercase, replace each space with a hyphen and each plus with the literal word plus, and prefix design-. Reject normalization collisions and invalid labels before staging. Use the shared comparison compositor for the labeled grid. The generator selection belongs to the caller; a comparison is not a new generator or an artistic optimizer.

#### DesignFiles.exportPalette

Use the existing material inventory for the supplied physical snapshot and stage one palette.csv in a new directory. Group by namespaced material identity, not by color: two products with identical RGB remain distinct. Include product identifiers and names, #RRGGBB and #AARRGGBB, piece count, sums of nominal and net cutting area in mm², and piece IDs. Omitted pieces and unused catalog entries are excluded. Unassigned pieces occupy a distinct diagnostic row with blank IDs and hexadecimal colors. The CSV is a usage report, not an importable catalog or a manufacturing certificate. The destination parent must exist and publication refuses replacement. For example, DesignFiles.exportPalette(Path.of("palette-report"), FabricationGeometry.prepare(design, 300, Set.of())) writes a zero-grout, no-omission report for a 300 mm finished width.

#### DesignFiles.exportFabrication

Use one supplied physical snapshot for validation, template, stock and inventory outputs. Reject invalid required cutting geometry instead of exporting a supposedly manufacture-ready layout. Tile assembly reads the original implicit grid. Each export is staged as a single bundle. Filenames identify pieces, blocks or sheets, not material identities; use the accompanying inventory and metadata to resolve materials.

| Output | Meaning |
|---|---|
| `individual/piece-<id>.svg`, `assembly/block-<number>.svg`, `stock/sheet-<number>.svg` | Identifies the piece, block or sheet; material identity comes from accompanying data. |
| `inventory.csv` | Use the `TOTAL` rows for the design-wide totals by material. Keep unresolved entries separate. Assembly block rows are subsets of those same design totals. |
| `stock/stock-inventory.csv` | One row per sheet; group by (catalog, material), summing each sheet only once for purchased area. A material may span multiple sheets. |
| `stock/placement-index.csv` | One row per placement. Join on sheet within the same export; summing purchased sheet area after this join can count it once per piece. |

#### DesignFiles.writeStock

Write one SVG and one stock-inventory row per numbered sheet, plus one placement-index row per piece placement with its position, bounds and rotation. Join the two CSV views on sheet number within the same export, but sum purchased area from the sheet rows before joining. For three 10 × 10 mm tiles of one material on 10 × 10 mm stock with zero clearance, three sheet rows of 100 mm² total 300 mm² purchased area; the design inventory has one TOTAL row with count 3. Inspect SVG paths for actual shapes.

#### OutputWorkspace constructor

Resolve the working directory to its real path and derive only its direct input/ and output/ children. resolveInputDirectory creates input/ only when absent at startup; it rejects links, non-directories, and paths that canonicalize elsewhere, including directory junctions. The constructor checks the replacement policy before creating a private sibling staging directory. A link cannot redirect ordinary CLI input discovery outside the working project.

#### OutputWorkspace.validateTarget

An absent target is available. An existing target requires authorization and must be a real, nonredirected directory. An empty directory then qualifies. A nonempty one requires the exact regular ownership marker and a tree without links or nested project markers such as pom.xml or .git. The file-tree visitor checks each directory before descending: requireLocalDirectory compares its expected and real path, while validateOutputEntry rejects links, redirects and nested project markers. The workspace assumes ordinary caller control, not resistance to concurrent malicious filesystem changes.

#### OutputWorkspace.publish

This CLI-only resource owns the designated output/ tree. Revalidate input/ and the exact output ownership marker and reject links or nested project markers before replacement. Stage the new job beside the target. If an old authorized output exists, move it to a private backup first. If the initial backup move fails, attempt to delete only the empty backup and retain any cleanup exception as suppressed. If publication fails after backup, `restorePreviousOutput` attempts to move the old output back; a failed restoration retains the exact backup/output location (shown relative to the working project by Main). Successful restoration is reported separately even if deletion of the empty backup fails. Keep the primary publication failure as the cause and attach any secondary error as suppressed. Delete only invocation-owned staging and explicitly authorized previous output. This is failure-aware directory publication, not a filesystem crash-atomic multi-directory transaction or protection against hostile concurrent path changes.

#### OutputWorkspace.deleteOwnedTree

Walk an already authorized tree without following symbolic links. Materialize paths in reverse order and delete children before parents. Storage grows with the number of entries. An I/O failure can interrupt removal, so authorization and fallback belong to the caller.

#### Output publication cleanup status

`OutputWorkspace.publish` moves the completed stage to the target before deleting the previous-output backup. If deleting that owned backup fails, the IOException explicitly reports successful publication and the remaining backup location. The backup may be partially cleaned. The published flag prevents close() from deleting the new output. This is a cleanup failure, not an unsuccessful export. Likewise, a successful video publication with a subsequent staging cleanup error explicitly reports the completed destination; the completed processor session is retained.

### Reading a fabrication sheet

#### FabricationGeometry.CutPiece constructor

Require a positive ID, positive finite nominal area and nonnegative component count. Copy the mutable Java2D area on entry and again on access. A caller clearing the returned area cannot invalidate the stored outline. Nominal area describes the original footprint even after a grid inset.

#### FabricationValidator.Stock constructor

Require finite positive dimensions and a finite nonzero product. Even two positive doubles can multiply to zero through underflow. Clearance must be finite, nonnegative and smaller than half the shorter side. On 60 mm stock, 30 mm clearance would consume the entire short dimension.

#### FabricationValidator.fits

Subtract clearance at both ends of each dimension. A 100 × 60 mm sheet with 2 mm clearance accepts a 96 × 56 mm bounding rectangle exactly. Test each permitted orientation separately. Fitting alone does not ensure several pieces fit simultaneously.

#### FabricationSvg.appendLabel

Anchor the label at the bounding rectangle center and take the smaller of 3 mm and one third of the short side. A 12 × 6 mm box requests 2 mm type. A center point need not lie within a concave shape. Physical piece label planning has additional checks.

#### CuttingTemplateGenerator.generateLayout

Validate the margin and check the geometry against constraints without a stock selection. Plan labels first so the page reserves space for them. Emit outlines in cutting-paths and then a separate piece-labels group. A layout can show the same shared edge for both pieces. Avoid treating a repeated path or label as another physical cut.

#### CuttingTemplateGenerator.StockSheet.purchasedAreaMm2

Multiply the full stock width and height. A 100 × 60 mm sheet consumes 6,000 mm² of purchased stock even though clearance reduces its usable area.

#### CuttingTemplateGenerator.StockSheet.unusedStockAreaMm2

Subtract the net piece area from purchased area. At 3,500 mm² net coverage, 2,500 mm² remains. That includes material between or outside outlines and inside holes. Actual reusable scrap can be smaller.

#### CuttingTemplateGenerator.StockSheet.unoccupiedRectangleAreaMm2

Subtract the placed bounding rectangles instead. If they cover 4,200 mm² on the same sheet, 1,800 mm² lies outside them. The 700 mm² difference from the previous result lies inside rectangles but outside the outlines. Neither calculation compensates for physical cutting width.

### Fabrication — physical geometry, templates and assembly

#### FabricationGeometry.prepare

Let W,H be reference dimensions, D=max(W,H), F finished width in mm. The uniform scale is `(F/W)*D`, and height `(F/W)*H`. The nominal overload requests zero gap. Explicit `PieceGeometry` accepts only nominal fabrication; transform its filled paths, preserving holes and curves, without subtracting a stroke. For implicit tiles, derive both shared edges from their reference pixel edges and use exact represented finished extents at the exterior. In a 5×3 domain at width 50 mm, a 2×2 corner tile is 20×20 mm nominal or 19×19 with 2 mm gap; a 1×1 partial corner is 9×9. Subtract half the gap from each interior side, including a side beside an omitted tile, and do not inset exterior edges. A single tile has no interior side. Reject any positive inset that rounds to the unchanged endpoint; this is representability, not a physical tolerance. Retain any consumed tile as an empty cut, with its identity, for blocking validation. A rectangle is traced using explicit endpoints to avoid separately rounding a shared edge through x+width. Check finite dimensions and areas; no shape healing or alpha-based omission. Native Area may subdivide nominal Bézier curves but no curve approximation or simplification is intentionally applied. Copies preserve snapshot ownership. External spacing can enlarge an assembly; see FABRICATION_CONTRACTS.

#### `FabricationGeometry.CutPiece.netCutAreaMm2`

Measure the filled area of the derived cutting shape in square millimeters with `AreaMath.calculateArea`. A 10 × 8 rectangle with a 2 × 3 through-hole has net area 74 mm². The bounding rectangle still covers 80 mm². Nominal area describes the design before physical adjustments.

#### FabricationGeometry.countComponents

An Area iterator returns closed filled-region contours. Reconstruct each contour alone as a temporary filled ring; its orientation does not decide whether it is a hole. For each nonempty ring count strictly containing other rings using bounds prefilter and native set difference. In the parity rule, depth 0 is an outer filled component, depth 1 is a hole, depth 2 is an enclosed filled island, and so on. Thus one outer loop and one hole count as one component. A split dumbbell counts as two. No arbitrary minimum area filters the rings. The containment tests are numerical and can reject a nominally connected piece when clipping emits a tiny detached ring. The current safe behavior is to report and block, not to silently delete rings. Empty or nonpositive net area also blocks. This is a component-count diagnostic of native filled geometry, not an exact topological certification of all physical curves.

#### FabricationValidator.validate

Validate each included piece against the caller's minimum net area, width and stock constraints, after verifying a single native component. A 9×9 mm rectangle has 81 mm² and minimum side 9 mm; a requirement of 82 mm² or width 10 mm fails. A nonrectangular cut can be much narrower internally than its bounding rectangle. A bounding short side below the mandatory minimum is sufficient to reject; an adequate bounding rectangle is not sufficient to pass. For nonrectangular mandatory width, report unverified without running erosion; advisory diagnosis is separately requested by the caller. Stock also requires resolved physical material and a fitting orientation; actual geometry-only templates can retain unresolved IDs. No universal area/width defaults. A vanished shape remains represented for diagnosis. No number of passing checks certifies tool radius, kerf, strength or machine safety.

#### FabricationValidator.diagnoseClearance

For requested diagnostic width w, stroke the complete closed cut boundary at width w and subtract from the shape. Within the ideal centered-neighborhood model this removes points at distance less than w/2 from the boundary, including hole edges. Erosion can vanish or divide a dumbbell into two cores, revealing a potentially narrow connection. It can also remove an intentionally narrow band completely or erase a thin branch while retaining one large connected core. Therefore it is a screening test, not a certified minimum local width. Native stroke/clipping and tiny-fragment numerical limitations also apply. The experimental 3 mm probe in the study is a diagnostic comparison chosen for these 300 mm artworks, not a production threshold or physical standard.

#### FabricationSvg.openPage

SVG 2 viewport coordinates are independent of printer pixels. For a 265×185 mm design and margin m=6 mm, use page dimensions 277×197 mm and `viewBox="-6 -6 277 197"`. Identical numeric width/height in mm and viewBox units make one unit equal to one physical millimeter under the declared viewport mapping. Page origin leaves margin without shifting cut coordinates. Require finite dimensions and nonnegative margin. The illustrative 10 mm calibration line is separate from cuts and appears when the margin is at least 4 mm and content width at least 10 mm. Line/label positions use one quarter/three quarters of the top margin. The calibration label size is `min(3 mm, margin/3)`: at 6 mm margin it is 2 mm. Ordinary piece labels use a separate sizing rule. These constants are presentation decisions, not manufacturing limits. The 0.15 mm preview stroke is not kerf compensation. Real printers must use actual size and verify the mark.

#### FabricationSvg.appendCut

Iterate the shared physical Area using its native PathIterator, optionally applying the placement transform to all endpoints and controls. Emit absolute M/L/Q/C/Z commands; the coordinate buffer holds at most two cubic controls and one endpoint (six scalars, as required by the Java API). Preserve all holes as closed subpaths. The SVG stroke represents the cut centerline. Metadata identifies the stable piece and its exact catalog namespace/local product ID; unresolved material is explicit. Labels, stock guides and calibration marks are outside the cutting-path group. This SVG is not the editable SVG persistence schema and is not a compensated machine toolpath. At zero gap a layout of individual closed piece contours may duplicate a shared seam. Path syntax follows SVG 2 chapter 9, not a new curve format.

#### FabricationSvg.escape

Material namespaces and local IDs are caller text, not executable XML. Escape ampersand first, then markup and quote metacharacters, and use character references for XML-normalized whitespace. Reject code points forbidden by XML 1.0, including unpaired surrogates. This is output encoding, not general SVG input parsing or an additional security framework. Numeric geometry is emitted from finite validated native coordinates. The existing SVG editing codec remains separate because its input trust and topology responsibilities differ.

#### CuttingTemplateGenerator.generateIndividualTemplates

Translate the actual cutting shape by negative minimum x/y of its bounding rectangle. Its page width and height are the actual bound dimensions plus twice the caller's print margin, with an additional annotation strip if an interior label does not fit; holes and curves are unchanged. The translation is not scaling or kerf compensation. The returned map is keyed by stable piece IDs, and all templates are generated only after the shared validation passes. Label planning uses the same translated filled Area, not just the bounds. Cut geometry remains separate from annotation.

#### CuttingTemplateGenerator.generateStockSheets

Group by exact material definition (the design already disallows conflicting metadata for the same identity). A local ID or RGB value alone cannot establish a material group. Sort each group by decreasing maximum cut-bounding dimension then stable piece ID. Start at stock clearance from the left/top. A shelf holds disjoint enclosing rectangles; the next x is previous right + clearance. If no orientation fits, start a new shelf at previous top + maximum shelf height + clearance. If that also fails, finish the sheet and begin a new sheet. Preflight ensures the piece fits an empty sheet under the chosen rotation policy. No packing inside holes, backtracking or nesting optimizer. This next-shelf implementation is independently written, informed by the historical GroupedCutSheets workflow and ordering, not a proof of minimum sheet count.

#### CuttingTemplateGenerator.choosePlacement

At location (x,y), available width is stock width − edge clearance − x; available height is stock height − edge clearance − y. Test the actual bounding width/height, then swapped dimensions if permitted. Prefer the shorter feasible placement height, with the unrotated orientation on equality. Example: a 10×30 mm cut on 34×14 mm stock with 1 mm edge clearance cannot fit without rotation; rotated bounds 30×10 fit inside 32×12. Candidate ordering is deterministic, not an optimization guarantee. Clearance is between bounding envelopes, independent of grout and print margins.

#### CuttingTemplateGenerator.placementTransform

Let original bounds be [xmin,xmax]×[ymin,ymax]. For no rotation, `x'=x+X−xmin`, `y'=y+Y−ymin`, where (X,Y) is placement top-left. With clockwise quarter-turn in image coordinates, `x'=X+ymax−y`, `y'=Y+x−xmin`. The exact matrix entries 0,1,−1 swap bound dimensions without trigonometric roundoff. Translation applies to native curve controls too. The resulting curve enclosure is conservatively positioned within its designated rectangle. The curved and rectangular stock tests compare transformed native bounds to placement records, rather than assuming control points are actual bounds.

#### CuttingTemplateGenerator.createSheet

Use one `StockSheet` with placements, exact material, stock and rendered SVG. Net area is sum of existing `CutPiece.netCutAreaMm2()` (holes removed). Occupied rectangle area is sum(width×height) of disjoint placed bounds. Purchased area is full sheet area; unused stock area is purchased−net area (includes internal holes/offcuts and clearance). The separate unoccupied rectangle area is purchased−occupied rectangles. For the tile example net cut area 45,173.75 mm² requires seven 15,000 mm² sheets = 105,000 mm² of stock under this layout. Do not equate minimum theoretical material area with actual purchase requirement. The output is a conservative rectangular stock layout, not a cutting schedule or claimed optimal nest.

#### MaterialInventoryGenerator.generateInventory

The full inventory delegates to the subset grouping used for individual assembly blocks. Sort identities, group by exact material definition, preserve all piece IDs; a null material is a separate unresolved group. Sum nominal area and actual cut area from the same prepared shapes. No use of RGB as identity or re-sampling of source. Omitted identities are explicitly tracked on the physical snapshot, excluded from counts and stock. An inventory produced from an invalid snapshot is diagnostic only. Material procurement is calculated from actual stock sheets, not the inventory's net areas.

#### TileBlueprintGenerator.generateBlueprint

Operate directly on the immutable `TileGrid` and the physical snapshot of its original assignments. Iterate block rows and columns with `min(blockSize, remaining)`; this preserves edge blocks without padding. For each block derive extents from the first and last tile's nominal reference-pixel bounds, then multiply by mm/reference-pixel. Number blocks row-major (one-based), keep the original tile IDs within each block, and create one material legend shared across blocks and the total inventory. Partial tiles retain actual nominal widths/heights, including a last column narrower than ordinary tiles. Map the exact material identity to a legend number; unresolved is U and omitted is OMIT. Block inventories use included IDs and the same cut areas as the total inventory, so their union gives the same counts/areas. Blueprints are nominal assembly maps, not grout-adjusted cutting templates or a rendered-image reconstruction. The historical standalone TileBlueprints block concept motivates this workflow; no old intermediate CSV/SVG parsing is retained.

#### FabricationSvg.planPieceLabel

The bounding rectangle encloses the cut, but its center may be in a hole or a concave recess. Use the actual detached Area after applying the same placement transform as the cut path. Try the center with a text rectangle of width one em per digit plus a stroke allowance, and reserve a full font size above and below the central baseline. This is an intentionally conservative presentation box; `textLength` and `lengthAdjust` in SVG constrain its horizontal extent, not font-specific vertical metrics. The existing 3 mm cap and 0.15 mm annotation stroke are presentation decisions. Search sixteen evenly spaced cell centers per axis (256 candidates) only if the bounding center fails. The grid resolution is a bounded engineering choice for ordinary label placement, not a material or machining threshold. A successful native `Area.contains` test includes the holes and concavities in its decision. When no sampled text box fits, retain a verified interior point for an external callout. Do not move, shrink or repair the actual piece to make text fit. For the 100 mm enclosure, the outer and inner labels now have distinct interior anchors.

#### FabricationSvg.findInteriorAnchor

A thin frame or oblique strip can miss every regular grid point, so a second presentation-only search clips a detached copy into two equal halves of its bounding rectangle along the longer dimension. Retain the half with larger integrated filled area using `AreaMath.calculateArea`, then test its bounding center against the original filled cut. Halving is deterministic and biases toward a region with usable area without assuming the center of a concavity is interior. The limit is twice `Double.PRECISION` (106 bisections): a deliberately bounded search motivated by the 53-bit double significand and two coordinate axes, not a proof of convergence or a geometry tolerance. Empty or unchanged bounds also stop the search. Every successful anchor passes original containment; if no representable point is found, reject the annotated output explicitly. The thin-frame regression exercises this fallback. No clipping output is written back to the physical snapshot.

#### FabricationSvg.openCutPage

The right-side label strip is reserved only if external labels exist. One em per digit and one font-size of padding at either side determine its width. Each callout row receives two font sizes in height. Page height is the greater of the original physical height and total callout-row height. `openPage` adds the independent caller printing margin and preserves the original millimeter coordinate system. A larger sheet page therefore does not imply extra purchased stock; stock dimensions and cutting paths are unchanged. Use the stock guide and actual-size calibration, not the paper extent, to infer stock dimensions.

#### FabricationSvg.appendPieceLabels

Emit a stable `data-label-piece-id` group separate from the cut path. An interior label uses the planned point; an external label is placed in its deterministic row in the right-side strip. A blue leader and endpoint dot locate the verified anchor inside its associated cut. All annotations reuse the existing text writer and are not toolpaths. Leader crossings are possible in crowded layouts; individual templates and stable IDs remain authoritative. The SVG text length is set explicitly for piece IDs. There is no global label packing optimizer, physical font-fit guarantee or additional fabrication tolerance.

#### FabricationSvg.labelWidth

Use the length of the positive integer ID in decimal digits times the selected font size (one em per digit). This is a presentation convention and is made explicit in the SVG `textLength`; it is not a measurement of the cut, kerf or tool clearance.

### Frame observations and output clocks

#### VideoOptions constructor

The short overload disables exchange, persistence and cooldown. Adaptive mode requires positive seam attempts and a gain threshold in [0, 1]. Only adaptive mode allows piece exchange, positive persistence or a positive cooldown. Other modes require zero attempts and zero gain. Durations and switching margins must be finite and nonnegative. A supplied palette must be nonempty. A positive switching margin requires a palette. Independent observations cannot carry smoothing, switching hysteresis or timed regeneration. A positive pixel limit bounds frame size.

#### VideoMosaicProcessor constructor

A callback can generate from a fresh observation. Starting from a supplied design instead takes a defensive copy and rules out independent mode and periodic regeneration. Both forms retain the options and prepare a shared matcher if a palette exists. A fixed template and a generator can produce identical first frames while supporting different later operations.

#### VideoMosaicProcessor.canRegenerate

Check whether a generator callback is available. A fixed user-edited design alone cannot rebuild at a cut. A positive result establishes a capability without guaranteeing success on every input.

#### VideoMosaicProcessor.copyImage

Copy through the default ARGB representation to a fresh TYPE_INT_ARGB image. This linear operation gives independent pixel storage at the cost of another raster and an intermediate array. Original palette indices and excess channel precision are lost.

#### VideoMosaicProcessor.copyDesign

Reuse the validated geometry and source mapping while copying assignments into a new design. Immutable values can be shared and subsequent assignment edits stay local. This avoids reconstructing all curves.

#### VideoMosaicProcessor.getCurrentDesign

After a successful frame, return a copy of the committed design. Recoloring that copy cannot affect later observations. Before initialization or after reset there is no committed snapshot, so the method throws.

#### VideoMosaicProcessor.getIdentityEpoch

Zero denotes no committed frame. Fresh generation advances the epoch because a numeric piece ID can now refer to another region. Three independent frames reach epoch three. Three uninterrupted retained frames stay at epoch one. Interpret ID and epoch together within a run.

#### VideoMosaicProcessor.reset

Drop temporal state, including its clock and committed design, while retaining configuration and the generator or starting template. The next sequence may begin at zero. A callback's private state remains the caller's responsibility.

#### SceneRegeneration constructor

Freeze explicit source ordinals and require strictly increasing nonnegative values. Only explicit mode may supply a nonempty list. Only automatic mode takes a sensitivity, finite and greater than zero up to 100 percent. At 10 Hz ordinals 25 and 35 start new shots at 2.5 and 3.5 s. Variable-rate observations need their real timestamps.

#### VideoEncodingOptions constructor

Require a positive rational rate, positive resource limits and a timeout from one second through seven days. Frame and diagnostic maxima leave room below the largest int. MP4 requires an opaque background. MKV forbids one to preserve the alpha policy. Runtime checks still have to verify decoded dimensions, schedule and staged size.

#### VideoSource.probe

Supply FFprobe with explicit arguments, limited protocols and containers, bounded diagnostics and a time limit. Parse one JSON value and reject missing or trailing content even if the process returned zero. Preserve command and output context for malformed results. Subsequent checks validate stream-specific fields.

#### VideoSource.TimingScan constructor

For t source ticks at p/q seconds per tick and output rate n/d, elapsed output intervals equal t × p × n / (q × d). Cache p × n and q × d as arbitrary-precision integers. With a 1/1,000 second time base and 30 fps, 100 ticks span exactly three intervals and 33 ticks span 0.99. Delaying division prevents an early rounding decision.

#### VideoSource.createTimingDigest

Obtain fresh SHA-256 state from the JDK for each ordered scan. Updating it with fixed-width absolute timestamps allows two passes to compare the full clock with bounded digest storage. A change in the first tick matters even if every gap stays constant. Pixels and sound require separate checks.

#### VideoSource.inspect

FFprobe supplies actual per-frame best-effort presentation ticks and the rational stream time base. Subtract the first video tick to obtain a zero-based presentation clock; use last-frame start plus a positive reported final-frame duration as the exclusive end. Reject non-increasing/missing ticks, missing end duration, changing raster dimensions and cover art rather than guess. Bound small stream metadata; scan frame records individually using Jackson, retaining counts, extreme timestamps, final duration, interval flags and a fixed-size ordered digest. Frame-count limits remain work limits, not duration-dependent Java metadata allocations. The first video and first audio stream are selected. Restrict protocols and supported local demuxers. Frame scheduling retains exact integer ticks. [Conversion to double seconds](#videosourceconverttickstoseconds) supplies the frame processor with relative times and the result record with source duration.

#### `VideoSource.readIntegerField`

Require an integral probe field that fits a signed long. A quoted number or a decimal fails this check. Keeping presentation ticks integral avoids silently rounding a frame boundary.

#### VideoSource.scanFrames

Use Jackson's streaming parser for the FFprobe frames array. Materialize a single frame object, validate it through the consumer and discard it before reading the next. This avoids allocating a duration-dependent Java tree or list. Reject missing or incomplete arrays and trailing content. PCM sample counting uses the same traversal. On early rejection, the parser leaves the child stdout open until session cleanup; this avoids causing a broken pipe before native exit is observed. A bounded diagnostic collection preserves the original parse exception, exact command and available exit status, distinguished by input versus staged-output scan. A caller frame-count cap remains useful for work preflight even though memory no longer scales with that cap.

#### VideoSource.TimingScan.accept

Accumulate exact signed best-effort presentation ticks and detect dimension changes, duplicate or reversed starts and variable intervals. Compare each relative source tick times the rational CFR numerator with its expected frame index times the denominator, within one native tick. Record the most recent declared frame duration and reject an unknown exclusive end. Retain only the fixed-size state and digest, never individual timestamps.

#### VideoSource.updateTimingDigest

Feed each signed integer tick in fixed-width byte order into SHA-256; the export decoder repeats the same ordered digest. Identical count and digest provide a strong practical check that the native export uses the preflighted timeline, without a whole-video timestamp array. This is a consistency fingerprint, not a cryptographic authentication of source video contents. Java MessageDigest provides SHA-256.

#### `VideoSource.convertTicksToSeconds`

Multiply relative ticks by the rational time base for two callers. Frame processing needs the observation time. VideoResult reports the source duration. At 1/1,000 second per tick, 250 ticks give 0.25 s. Output frame ownership uses separate integer arithmetic so floating-point seconds cannot shift an observation across a boundary.

#### VideoSource.calculateOutputFrameIndex

For relative tick t, time base n/d and output rate p/q, the first output index at or after this instant is ceil(t n p/(d q)). For nonnegative integer numerator N and positive denominator D, ceil(N/D)=(N+D−1)/D with integer division. BigInteger prevents intermediate overflow. At the exclusive final time this gives the total number of output frames. Example: 1.0 s at 5 fps has indices 0–4, not 0–5. A source frame applies until the next actual presentation instant. Every actual source frame updates the processor once even when its output index interval is empty; repeated output frames reuse the same rendered bytes without advancing temporal state.

#### VideoSource.calculateAudioInputOffsetSeconds

Audio must follow the video presentation origin, not the container origin or a separately normalized audio origin. Negate the absolute first video PTS in seconds and pass that offset to the audio input. Example: video starts .4 s, audio .7 s, so audio begins .3 s into the export. At 1/1000 second per tick, starting ticks −400, 0 and 400 yield offsets +0.4, 0 and −0.4 seconds respectively. The command receives plain decimal text after DECIMAL128 division. FFmpeg performs the alignment and sample-rate operations.

#### VideoSource.outputAudioSamples

For F output frames at p/q fps and sample rate R, intended audio duration is Fq/p seconds. Compute round(FqR/p) by integer arithmetic, with ties upward, without multiplying overflowing longs. Output audio is padded or trimmed to this count, including the CFR interval's final extension where present. The source audio stream's first sample is positioned relative to the first video tick, with silence when audio begins later.

#### VideoSource.verifySchedule

Inspect the staged encoded file: required codec, pixel format, count, origin, and each frame's expected i q/p start. Cross multiply against the native stream's rational time base, allowing one native stream tick for presentation start rounding and two ticks for the independently rounded exclusive end. These are representation-scale checks rather than arbitrary seconds tolerances; they cannot certify a muxer with an arbitrarily coarse time base. Verify actual frame counts independently. No extra endpoint frame is intentionally encoded.

#### VideoSource.verifyAudio

For omitted or silent output, a successful probe must contain an actual `streams` array with zero elements. An absent, null, object, string or nonempty value cannot establish absence. A native exit of zero establishes only command completion, not schema validity. Strict stream-JSON reading also rejects trailing tokens.

Require expected first audio stream, codec and zero origin after alignment. For lossless PCM, add decoded sample counts exactly. AAC is lossy and may include encoder priming/padding; the MP4 track presentation duration is authoritative, checked against the requested audio sample count within one audio track tick. This does not claim bitwise preservation of source compressed audio. Explicit omission and silent sources must produce no audio stream.

### Video processing and native media export

#### `VideoMosaicProcessor.validatePixelBudget`

Check positive, integer-sized dimensions before multiplying in long precision. The product must fit both the configured frame budget and the integer pixel limit. A 4,000 × 3,000 raster exceeds a 9,000,000-pixel cap even if each dimension alone is acceptable.

#### VideoMosaicProcessor.processFrame

The session consumes source presentation instants, not output frame numbers. A frame transaction first checks finite nonnegative times (strictly increasing only in history-dependent modes) and source dimensions; a regeneration detaches the callback's input and returned assignments. Local adaptation, actual sampling, override selection, temporal display construction and rendering then run against candidate state. Only after rendering succeeds does the state reference change. Failed frames do not advance the clock or cursor. This protects internal state, not external side effects of caller code. The identity epoch starts at one and increases on regeneration, even when a generator happens to return the same numerical IDs. Reset discards all session history. There is no implied cross-epoch identity correspondence.

#### VideoMosaicProcessor.captureOverrides

Capture explicit manual or material overrides separately from samples at initialization. Every frame is sampled anew; a palette explicitly authorizes rematching nonmanual assignments. Without it, existing physical identities persist. Conflicting material definitions are rejected before a candidate can replace state. A detached design copies mutable assignments while sharing immutable geometry.

#### VideoMosaicProcessor.selectAssignment

Use the existing material matcher on the current unquantized representative. The improvement from changing an old eligible material to the best new material is the difference of squared Oklab distances. The area's visible weight would multiply both alternatives and cancels for a per-piece normalized decision. Retain the previous material when the improvement does not exceed the caller's margin, in squared Oklab units. A zero margin disables hysteresis and uses normal deterministic nearest matching. A positive margin never averages identities; manual ARGB takes precedence. An absent/invisible sample cannot establish a new nearest color and may retain the previous selected material. No claim of globally coherent labeling.

#### VideoMosaicProcessor.smoothRepresentativeColor

For a constant target x during a time step, the first-order response dx_display/dt=(x−x_display)/tau has solution x_display(t+dt)=x+(x_display(t)−x)exp(−dt/tau). The resulting blend a=1−exp(−dt/tau) is evaluated with −expm1(−dt/tau) for accuracy near zero. Both dt and tau are seconds. For tau=.4 s, .2 s yields a≈.39347; two such intervals with the same target equal one .4 s interval. This equality assumes a constant target, not arbitrary missing intermediate source frames. Blend visible moments and opacity separately: w_old=(1−a)alpha_old, w_new=a alpha_new; alpha=w_old+w_new, mean=(w_old mean_old+w_new mean_new)/alpha. Zero alpha has no visible color. An absent sample resets history; manual and material colors are not interpolated. The actual sample in getCurrentDesign remains unsmoothed. This is an independently derived first-order filter, not an externally calibrated perceptual model.

#### VideoMosaicProcessor.adaptGeometry

Each successful source time advances the observation history. A seam that satisfies the existing strict reconstruction-gain test records its first qualifying instant; subsequent consecutive observations must still qualify. Once elapsed time reaches the caller's persistence duration, the edit may commit. A pending seam holds the rotating candidate window; a missing observation drops its evidence. An accepted edit clears pending seam evidence conservatively. Cooldown records the most recent edit time for affected active piece IDs, expires in elapsed seconds, and prevents edits touching those pieces. Exchange evidence identifies the retired piece set, not the identical geometric proposal; this is a bounded identity-based continuity heuristic rather than motion tracking. A regeneration clears these maps, and retired IDs are pruned after an exchange. All history is committed only after rendering succeeds. Zero durations disable the corresponding restrictions; no universal artistic threshold has been inferred.

#### GeometryRefiner.adaptSeams

Filter to shared interior seams whose incident assignments are not protected. Visit a deterministic rotating subset, at most the caller's attempt budget; reuse SeamGuide, BoundaryRefiner and full partition validation. Evaluate only the two incident pieces under the same existing reconstruction loss or fixed-palette loss before and after. Accept strictly positive improvement satisfying before−after ≥ before×minimumRelativeGain. The strict inequality rejects zero improvement even at a zero threshold. No additive tolerance is introduced. The candidate guide is prepared on the starting snapshot, and each proposal is validated against the current accepted geometry; this is not a global optimization. This method does not relocate junctions or change topology. The separate bounded exchange method invokes existing splitting and merging resources; tile grids must use retained/independent modes. The attempt count bounds proposed edits, not the underlying full validation cost. Palette-constrained scoring assumes nearest eligible materials, not the subsequent hysteresis decision.

#### GeometryRefiner.adaptExchange

Use the existing PieceCleanup count-preserving workflow to propose a merge and useful compensating split. The caller’s candidate limit bounds eligible origins, ranked neighbor trials per origin and ranked recovery regions. Measuring all grains and scoring all adjacent candidates can still precede those trial limits; the setting is not a bound on total frame time. Respect explicit assignment and cooldown protections. Compare total reconstruction loss of the affected old and new piece sets in the same units; only strictly positive improvement satisfying the relative requirement is eligible. If the exchange cannot preserve count, fails validation, or does not improve, keep the original geometry. No second optimizer or speculative cut. The fixture's 7.282871243 to 0.594262063 loss is evidence for that case only.

#### `MosaicApplication.VideoEstimate.combinedFrameBufferBytes`

Add the two frame payloads using checked long arithmetic. A 9 × 7 source needs 252 BGRA bytes and a 10 × 8 padded rendering needs 320. The sum is 572 bytes. This counts one of each frame and excludes other allocations, codec storage and disk use.

#### MosaicApplication.estimateVideo

Preflight exact source/output frame counts and single-frame BGRA payloads using checked integer arithmetic. The rendered estimate assumes the full source aspect ratio, including encoding padding; actual callback dimensions and combined pixel visits are checked during export. `combinedFrameBufferBytes()` adds the two single-frame payloads. It excludes disk usage and other memory costs. Raster, renderer, callback and FFmpeg memory add to that payload; encoded output size depends on codec/content. Resource limits and deadlines are explicit, not automatic claims about available memory.

#### MosaicApplication.processVideo

The short overload selects continuous scene handling. Both forms take explicit paths, a fresh or reset processor and encoding limits. Scene-based regeneration requires a generator. Check the destination, inspect the input media and check encoder availability. Before creating a staging directory, check output count, source pixel work, explicit scene ordinals and available space. The first actual rendered frame establishes the encoded dimensions. The pipeline can then check the combined work and buffer sizes. A callback can change the aspect ratio assumed by the preliminary estimate.

Use a single decoder, processor session and encoder for export. Process each source frame once, including those that contribute no output frame. Write scheduled repetitions directly to the encoder. Check actual staged size, dimensions, clock and audio before publication. FFmpeg’s `-fs` limit can overshoot on a packet write. Final size validation protects publication but cannot enforce a hard disk quota.

Recheck the destination. With replacement permission request an atomic move and fail if the filesystem cannot supply it. Otherwise move without replacing an existing path. On a failed export inside the processing block, reset the processor and clean the owned workspace. A cleanup error can also surface after a successful publication; it reports the destination and staging location, while the completed processor session is retained. Keep this distinct from a single failed call to [processFrame](#videomosaicprocessorprocessframe), where the last committed state survives.

#### MosaicApplication.validateOutput

Use the [same destination resolver as the bundle exporter](#designfilespublishbundle): resolve the actual existing parent directory to its real path without lexical normalization, then attach the unchanged ordinary leaf. Require the suffix for the selected format. Reject an input alias, symbolic-link target or unauthorized replacement. An existing target must be a regular file. The method returns the checked path. [processVideo](#mosaicapplicationprocessvideo) creates the sibling staging directory later and checks the destination again before publication. The checks assume a caller-controlled workspace.

#### MosaicApplication.preflightEncoders

Ask FFmpeg for actual available encoders before expensive work. Required video encoder is FFV1 or libx264, with PCM or AAC when audio is requested and present. The native command must still succeed on the supplied input; availability is not proof of every format combination. No Java wrapper or bundled executable is added.

#### MosaicApplication.streamVideo

Decode the first video stream to BGRA stdout without automatic rotation or frame-rate conversion. The same filter graph emits an ordinal and integer PTS on stderr for each source frame. Read its metadata and pixel buffer; use one next-frame timestamp lookahead to compute the half-open interval of output indices with `VideoSource.calculateOutputFrameIndex`. The processor is called once even for an empty interval. Reuse the raw BGRA buffer for all repeated samples. Verify frame count, monotonicity, ordered timestamp digest, native exits and exact output count, including end of both input pipes. Audio enters the single encoder through a separate source input, shifted to the video origin. No batch resets, full-duration raw stores or intermediate encode/decode stages. The overall deadline owns both native processes. FFprobe preflight and final verification are separate sequential metadata scans, not additional export pipelines. The only duration-growing Java-owned staged file is encoded output; native codec buffers and muxer indexes are not certified constant-space.

#### MosaicApplication.readFrameEvent

FFmpeg `scdet` adds `lavfi.scd.time` on detected events. Use only the presence of that event, and require its metadata header to have the same frame ordinal and integer PTS as the mandatory marker. The rounded decimal value is not the scheduling key. Continuous mode omits scdet. Explicit mode consumes increasing zero-based source frame IDs; frame zero is valid. Regenerate on the actual source frame even if it receives no output sample. A flash may trigger a false detection; no automatic sensitivity is chosen by the library.

#### MosaicApplication.readFrameTick

Require the expected ordinal and parse the signed PTS as a long in the source time base established by the filter graph. Ignore `pts_time`, which is formatted for diagnostics. Reject an unexpected header rather than treating warnings or arbitrary output as a clock.

#### MosaicApplication.readFrame

Reconstruct a single ARGB raster from four BGRA bytes per pixel. Convert signed Java bytes to unsigned channel values and use the established ARGB resource. Frame byte count and raster dimensions are checked before allocating. Never retain source pixels from every frame in memory.

#### `MosaicApplication.calculateEncodedDimension`

MP4 needs even dimensions in this export pipeline. Add the remainder modulo two using checked addition, so 9 becomes 10 and 10 stays 10. The lossless MKV path keeps 9.

#### `MosaicApplication.compositeChannel`

Convert both encoded channels to linear light, blend with weights α and 1−α and encode once. Half-opaque white on black has linear intensity 0.5, which encodes to about 188 on the eight-bit sRGB scale.

#### MosaicApplication.convertFrameToBgra

MKV preserves BGRA alpha. MP4 requires an explicit opaque background; combine foreground and background in linear light using alpha and convert back to encoded sRGB through existing conversion resources. Pad the right/bottom edge by one pixel for odd dimensions as required for the selected H.264 4:2:0 output, using that background. This is presentation padding, not geometry rescaling. The native 4:2:0 encoder is lossy and may alter displayed RGB values.

#### MosaicApplication.buildEncodingCommand

Raw scheduled BGRA frames enter the native encoder at the explicit CFR rate. MKV uses FFV1 and PCM; MP4 uses H.264 and AAC. For audio, keep original timing with `-copyts` and the video-origin offset, align samples using `aresample=async=1:first_pts=0`, then pad and trim to the exact computed interval. Only the first audio stream is preserved, with explicit omission supported. Output timing, codec, pixel format, audio and budget are verified before publication. See the FFmpeg manuals listed in the provenance register for native option meanings.

#### MosaicApplication.calculateMovieTimescale

The MP4 movie clock must represent both the video frame interval and the audio sample interval. Reduce rate p/q to coprime terms; p ticks per second can represent every video interval exactly. Audio requires R ticks per second. Their least common multiple pR/gcd(p,R) gives a common clock, calculated without silent overflow and rejected when unsupported. At 30000/1001 with 48000 Hz the clock is 240000 ticks/s. This replaces the muxer's default millisecond movie clock, which rounded AAC presentation duration in the regression fixture. The derivation is independent integer arithmetic, not an artistic coefficient.

### Native processes and diagnostics

#### FFmpegProcess.runCommand

Adapted from the actual Glitch Lab final distribution's FFmpegProcess; no recipe timing or pause code reused. Pass arguments as a list to ProcessBuilder, merge diagnostics, read them concurrently with a virtual thread, stop on caller byte budget or timeout, and preserve the interruption signal. This helper handles bounded textual metadata and diagnostics; frame bytes now travel through the distinct binary pipes owned by runStreaming. Timeout covers draining and process exit. The caller supplies executable paths through system properties. FFmpeg is external; no process is started by the memory-only API.

#### FFmpegProcess.runStreaming

A virtual-thread task owns a native-process session, with a caller-specified overall deadline. On failure, cancellation or interruption, close the session and terminate its native processes; a blocked pipe can then fail rather than waiting forever for the peer. A canceled session refuses new process starts. The caller cannot publish output until the worker completes successfully. This is process ownership, not a sandbox or a guarantee that arbitrary caller callbacks stop when interrupted.

#### FFmpegProcess.Session.start

Separate binary stdout from stderr. For ordinary native diagnostics, drain stderr on its own virtual thread and retain at most the configured byte limit plus one byte for overflow detection. The drain now retains its bounded prefix even before EOF. A decoder emitting structured metadata instead has its stderr consumed incrementally by the pipeline; the same reader keeps a bounded recent transcript and unexpected metadata rejects the export. The short list of owned processes is not a per-frame history. Start and close synchronize to prevent creation after cancellation.

#### FFmpegProcess.Pipe.verifyExit

Once the required media bytes have been consumed or the input stream closed, wait for the native exit and the diagnostic drain. A nonzero exit or overflowing diagnostics is a failure even if the media prefix looks valid. The surrounding deadline bounds the wait. Preserve interruption rather than convert it into apparent success.

#### FFmpegProcess.readMetadataLine

Read only one bounded metadata line from the buffered native pipe. Count every consumed byte before the line feed, including dropped carriage returns; do not count the line-feed delimiter. A record at the limit is accepted, a longer record is rejected, not truncated. Return null only at clean EOF without any consumed record bytes. Native frame fields are ASCII; this is deliberately not a general text-file parser.

#### FFmpegProcess.Pipe.createDiagnosticException

The worker can reject metadata while a child is still writing to an unread pipe; waiting unconditionally for exit would deadlock until the outer deadline. Observe the process status if already available, or allow at most a short 200 ms failure-only grace capped by the existing monotonic session deadline. The timed process wait and the diagnostic future share this cutoff. Time spent waiting for exit reduces the time available for the drain. Collect the ordinary stderr prefix from the existing drain (including partial bytes if it has not finished), or the structured decoder stderr tail from its sole reader. Preserve the original IOException as the cause and record any diagnostic-collection exception as suppressed. A fake probe exiting 42 with an absent frames array must show both the original parse error and native exit 42; a fake returning malformed metadata with exit 0 must show exit 0, not a claimed native crash. If still running, status is explicitly unavailable and the session requests termination; Java exit values are reported as observed, not interpreted as signals. No second metadata reader and no unconditional wait. Grace is an engineering choice for promptly exiting commands, not a mathematical guarantee or a new timeout. Retained diagnostics are bounded by the configured limit, with ordinary overflow detection at one extra byte. A failure close may itself fail; try-with-resources and caller suppression preserve primary errors. This does not join the canceled worker or fix the separately deferred cancellation gap.

#### FFmpegProcess.MetadataTranscript.read

Wrap the decoder's existing buffered stderr reader. Store each consumed byte in a lazily growing bounded circular buffer, overwriting oldest bytes once full. An example cap of 4 retains `bcde` after reading `abcde`. The metadata line parser continues to receive the original bytes unmodified. Capacity starts at min(limit,4096) and doubles only as needed; work per byte is amortized constant and memory is bounded by the configured cap. The tail can begin mid-line or mid-UTF-8 sequence; it is evidence, never a replacement for parsed PTS. This is an independent failure-diagnostic implementation, not an imported logging framework.

#### FFmpegProcess.MetadataTranscript.captureAvailable

On rejection, inspect only the currently available bytes from the same reader, up to one configured cap. No competing reader consumes frame markers. A blocked child may not have emitted every diagnostic yet; do not wait for all remaining media or claim the tail is exhaustive. The session deadline remains authoritative; the eventual termination result is not fabricated.

#### FFmpegProcess.MetadataTranscript.transcript

If the buffer has not wrapped, decode its retained prefix. Otherwise copy from the next write position to the end and append bytes from the start up to that position, restoring chronological order. Decoding is UTF-8 and bounded; incomplete sequences may be represented with replacement characters. The original parse exception remains the authoritative interpretation of metadata.

#### FFmpegProcess.Session.close

Serialize closure with process creation. Mark the session closed before requesting termination of every registered child. A newly arriving start cannot join that closed session. This does not prove that every caller-supplied worker has stopped at the instant cancellation returns.

#### FFmpegProcess.terminateProcess

Immediately request forced termination of discovered descendants and the root on failure, then wait up to five seconds for the root. Child discovery is best-effort. The bounded five-second cleanup interval and shared seven-day maximum command timeout are operational constraints adapted from Glitch Lab. They are not image-processing thresholds. Process creation, interruption and native failures must not publish incomplete files. OS-level resource quotas and guarantees against processes external to the owned process tree are outside the contract.

### Guided CLI

#### Main.run

The menu dispatches to existing core and file APIs. Main starts with the actual working directory, creates input/ if absent, and uses only its direct children for discovery. A canceled or failed operation leaves prior output intact unless publication has already succeeded. The exact retained backup or restoration location is reported relative to the CLI root; formatRelativeDiagnostic rewrites project-path prefixes in displayed errors while preserving recovery detail. Successful publication displays Saved to output/. Publication internals retain canonical paths for identity and safety checks. Run Main from the folder containing pom.xml (IntelliJ: $PROJECT_DIR$). This is a project-relative application convention, not an OS sandbox.

#### `Main.extractFileSuffix`

Use the last dot in the file name and lowercase the suffix with the root locale. `study.v2.PNG` yields `png`. A missing or trailing dot gives an empty suffix. This filters menu choices before decoding.

#### `Main.readSourceImage`

Select a supported image from the input directory and delegate decoding and raster size checks to `DesignFiles.readImage`. Analysis resolution is chosen separately.

#### `Main.readMaterialCatalog`

Select a CSV file, ask for a catalog namespace and choose the historical semicolon format only when requested. The namespace identifies the intended catalog version across saved assignments.

#### `Main.generateDesign`

Read the source and apply the selected public generator. Advanced mode additionally offers refinement. Both modes offer optional material assignment or palette generation, followed by optional used-material palette and fabrication exports (each defaults to No). When fabrication is selected, reuse its physical snapshot for any selected palette report; otherwise a palette-only report uses the requested width, zero grout and no omissions. Stage all selected reports and the native design together before publication.

#### Main.selectFile

Discover immediate regular files inside the validated input/ directory with supported suffixes, exclude symbolic links and sort names. The menu accepts only a listed filename by selection index, never an arbitrary path. Revalidate input/ and the selected regular file after the prompt; reject a selected path whose real path differs from the expected child. The CLI convention does not constrain explicit application API paths: DesignFiles and MosaicApplication accept relative Path arguments resolved against the caller’s working directory and absolute Path arguments, using their existing publication rules. Core image, geometry and frame APIs need no files.

#### Main.chooseGenerator

Build a standard Java callback for the chosen still-image generator and its typed options. Adaptive video excludes implicit tile geometry because local editing requires shared boundaries. The callback is the same public generation function available to consumers, not a video-specific generator.

#### Main.refine

Read fit style, then ask whether the piece count may change. Only an affirmative answer requests a positive target. A separate choice controls rematching against a fixed catalog, retaining implicit tile geometry in that case. Ordinary refinement turns this grid into individually editable pieces. Keep the original grid design for positive grout and tile assembly blueprints. The CLI prints this notice before offering refinement of an implicit grid. Both options use the same refinement machinery as programmatic callers.

#### `Main.assignMaterials`

Generate a virtual palette or load a catalog with optional selection of a smaller palette. Then call `MaterialToPieceAssigner.assignMaterials`. The representative sample and manual display override survive assignment.

#### Main.readArgb

Require # followed by eight alpha-first hexadecimal digits. Parse through a wider integer before taking the low 32 bits. Thus #FF000000 means opaque black although it is a negative Java int. Invalid text repeats the prompt.

#### `Main.saveDesign`

Preflight the preview height at the chosen width against the CLI raster budget before calling `DesignFiles.exportDesign`. The CLI reports the actual piece count. The workspace handles publication.

#### Main.editDesign

Load native JSON, optionally import edited own-format SVG against the original design and request explicit source resampling or refinement where needed. Assignment operations remain explicit. This workflow uses the same public codecs and editing contracts as noninteractive callers.

#### Main.compareGenerators

Comparison mode asks for a source, desired piece count and analysis cap. Generate four base designs: Tile Generator, Rectangle Generator, Triangulation Generator and Irregular Generator. For the historical polygon-mesh curved treatment, independently refine the triangulation with CURVED. Independently refine the irregular base with STRAIGHT, CURVED and FLOWING, yielding eight designs in total. Each refinement starts from its unrefined base and holds the actual piece count fixed. None inherits the preceding refinement or assigns materials. Tile counts are approximate; generators may return fewer pieces than requested. Export all eight native designs, editable SVGs and previews, with one labeled 3 × 3 comparison grid including the original. This compares the consolidated modern operations, not the discontinued historical algorithms. Grid dimensions affect presentation only.

#### Main.generateFabricationOutputs

Load a saved native design and optionally assign materials. Delegate the physical controls and fabrication export to Main.exportFabrication; optionally export the palette from that same snapshot (default No), then save the design within the job staging directory.

#### Main.readFinishedWidth

Read a positive finished mosaic width in millimeters (default 300). Palette-only and fabrication workflows share this scale prompt. Height is derived from the design aspect ratio.

#### Main.exportPalette

Warn if any included pieces are unassigned, then pass the same prepared physical snapshot to DesignFiles.exportPalette. Write into the job staging directory under palette/.

#### Main.exportFabrication

Read finished width, optional grout for implicit tiles only and explicit omissions, then prepare one physical geometry snapshot. Ask for caller minimum constraints, optional stock layout, printing margin and cutting templates, plus assembly blocks for implicit tile grids. The application exporter validates constraints before writing selected resources. Unsupported mandatory width and invalid positive-grout cuts remain failures, not hidden repairs. Return the same prepared snapshot for optional palette export.

#### Main.processVideo

Collect typed processor and encoding controls, including optional elapsed-time evidence, cooldown and topology exchange. The default scene policy is continuous. Report preflight frame counts and the sum of one decoded and one rendered frame payload. Caller limits constrain work, diagnostics, encoded staging and native deadline. Pass one processor session to the same file API used by the programmatic example. The guided 30 fps, 9,000-frame, 8 GiB encoded-budget and one-hour deadline settings are operational convenience defaults, not tested universal performance limits; expensive long exports may require extension.

#### Main.chooseScenePolicy

The advanced retained and adaptive workflows offer three choices. **Continuous** requests no scene resets. **Explicit** accepts strictly increasing, nonnegative, zero-based source frame numbers. **Automatic** requires a finite FFmpeg `scdet` threshold greater than 0 and at most 100 percent. For example, 0.001 and 100 are valid. Zero is rejected. Choose Continuous to disable scene detection. This choice leaves any separate periodic regeneration interval in effect. See [SceneRegeneration](#sceneregeneration-constructor) and [frame events](#mosaicapplicationreadframeevent).

#### `ConsoleInput.readText`

Print and flush the prompt, strip surrounding whitespace and return the displayed fallback for a blank line. End of input propagates to the session.

#### `ConsoleInput.readInteger`

Parse a decimal integer and enforce both inclusive limits before returning. An invalid answer goes back through the shared validation loop.

#### `ConsoleInput.readDecimal`

Parse a finite double and check the inclusive range. An explicit finiteness test rules out NaN, which would evade ordinary less-than and greater-than checks.

#### `ConsoleInput.readYesNo`

Accept y, yes, n or no without regard to case. An empty line uses the displayed default. Any other text triggers another prompt.

#### `ConsoleInput.chooseOption`

Display numbered choices starting at one and return the zero-based index. Choosing 2 yields index 1. An empty set of choices is rejected before prompting.

#### ConsoleInput.readValidatedAnswer

Read a complete line, show the default and validate with the supplied small parser. Retry invalid input without changing the current job. End-of-input cancels an unpublished workspace rather than manufacturing a result.

### Method index

Use this appendix to locate each documented method; simple declarations rely on their source Javadoc.

##### Index: mosaic.app

###### [ConsoleInput.java](src/main/java/mosaic/app/ConsoleInput.java)

[chooseOption](#consoleinputchooseoption) · [readDecimal](#consoleinputreaddecimal) · [readInteger](#consoleinputreadinteger) · [readText](#consoleinputreadtext) · [readValidatedAnswer](#consoleinputreadvalidatedanswer) · [readYesNo](#consoleinputreadyesno)

###### [DesignFiles.java](src/main/java/mosaic/app/DesignFiles.java)

[exportComparison](#designfilesexportcomparison) · [exportDesign](#designfilesexportdesign) · [exportFabrication](#designfilesexportfabrication) · [exportPalette](#designfilesexportpalette) · [publishBundle](#designfilespublishbundle) · [readEditedSvg](#designfilesreadeditedsvg) · [readImage](#designfilesreadimage) · [writeDesign](#designfileswritedesign) · [writeStock](#designfileswritestock)

###### [FFmpegProcess.java](src/main/java/mosaic/app/FFmpegProcess.java)

[MetadataTranscript.captureAvailable](#ffmpegprocessmetadatatranscriptcaptureavailable) · [MetadataTranscript.read](#ffmpegprocessmetadatatranscriptread) · [MetadataTranscript.transcript](#ffmpegprocessmetadatatranscripttranscript) · [Pipe.createDiagnosticException](#ffmpegprocesspipecreatediagnosticexception) · [Pipe.verifyExit](#ffmpegprocesspipeverifyexit) · [Session.close](#ffmpegprocesssessionclose) · [Session.start](#ffmpegprocesssessionstart) · [readMetadataLine](#ffmpegprocessreadmetadataline) · [runCommand](#ffmpegprocessruncommand) · [runStreaming](#ffmpegprocessrunstreaming) · [terminateProcess](#ffmpegprocessterminateprocess)

###### [Main.java](src/main/java/mosaic/app/Main.java)

[assignMaterials](#mainassignmaterials) · [chooseGenerator](#mainchoosegenerator) · [chooseScenePolicy](#mainchoosescenepolicy) · [compareGenerators](#maincomparegenerators) · [editDesign](#maineditdesign) · [extractFileSuffix](#mainextractfilesuffix) · [exportFabrication](#mainexportfabrication) · [exportPalette](#mainexportpalette) · [generateDesign](#maingeneratedesign) · [generateFabricationOutputs](#maingeneratefabricationoutputs) · [processVideo](#mainprocessvideo) · [readArgb](#mainreadargb) · [readFinishedWidth](#mainreadfinishedwidth) · [readMaterialCatalog](#mainreadmaterialcatalog) · [readSourceImage](#mainreadsourceimage) · [refine](#mainrefine) · [formatRelativeDiagnostic](#mainrun) · [run](#mainrun) · [saveDesign](#mainsavedesign) · [selectFile](#mainselectfile)

###### [MosaicApplication.java](src/main/java/mosaic/app/MosaicApplication.java)

[VideoEstimate.combinedFrameBufferBytes](#mosaicapplicationvideoestimatecombinedframebufferbytes) · [buildEncodingCommand](#mosaicapplicationbuildencodingcommand) · [calculateEncodedDimension](#mosaicapplicationcalculateencodeddimension) · [calculateMovieTimescale](#mosaicapplicationcalculatemovietimescale) · [compositeChannel](#mosaicapplicationcompositechannel) · [convertFrameToBgra](#mosaicapplicationconvertframetobgra) · [estimateVideo](#mosaicapplicationestimatevideo) · [preflightEncoders](#mosaicapplicationpreflightencoders) · [processVideo](#mosaicapplicationprocessvideo) · [readFrame](#mosaicapplicationreadframe) · [readFrameEvent](#mosaicapplicationreadframeevent) · [readFrameTick](#mosaicapplicationreadframetick) · [streamVideo](#mosaicapplicationstreamvideo) · [validateOutput](#mosaicapplicationvalidateoutput)

###### [OutputWorkspace.java](src/main/java/mosaic/app/OutputWorkspace.java)

[OutputWorkspace constructor](#outputworkspace-constructor) · [deleteOwnedTree](#outputworkspacedeleteownedtree) · [publish](#outputworkspacepublish) · [resolveDestination](#designfilespublishbundle) · [restorePreviousOutput](#outputworkspacepublish) · [resolveInputDirectory](#outputworkspace-constructor) · [requireLocalDirectory](#outputworkspacevalidatetarget) · [validateOutputEntry](#outputworkspacevalidatetarget) · [preVisitDirectory / visitFile](#outputworkspacevalidatetarget) · [validateTarget](#outputworkspacevalidatetarget)

###### [SceneRegeneration.java](src/main/java/mosaic/app/SceneRegeneration.java)

[SceneRegeneration constructor](#sceneregeneration-constructor)

###### [VideoEncodingOptions.java](src/main/java/mosaic/app/VideoEncodingOptions.java)

[VideoEncodingOptions constructor](#videoencodingoptions-constructor)

###### [VideoSource.java](src/main/java/mosaic/app/VideoSource.java)

[TimingScan constructor](#videosourcetimingscan-constructor) · [TimingScan.accept](#videosourcetimingscanaccept) · [calculateAudioInputOffsetSeconds](#videosourcecalculateaudioinputoffsetseconds) · [calculateOutputFrameIndex](#videosourcecalculateoutputframeindex) · [convertTicksToSeconds](#videosourceconverttickstoseconds) · [createTimingDigest](#videosourcecreatetimingdigest) · [inspect](#videosourceinspect) · [outputAudioSamples](#videosourceoutputaudiosamples) · [probe](#videosourceprobe) · [readIntegerField](#videosourcereadintegerfield) · [scanFrames](#videosourcescanframes) · [updateTimingDigest](#videosourceupdatetimingdigest) · [verifyAudio](#videosourceverifyaudio) · [verifySchedule](#videosourceverifyschedule)

##### Index: mosaic.color

###### [ARGB.java](src/main/java/mosaic/color/ARGB.java)

[alpha](#argbalpha) · [blue](#argbblue) · [green](#argbgreen) · [pack](#argbpack) · [quantize](#argbquantize) · [red](#argbred) · [rgb](#argbrgb)

###### [ColorConversion.java](src/main/java/mosaic/color/ColorConversion.java)

[createLinearChannelTable](#colorconversioncreatelinearchanneltable) · [toLinear](#colorconversiontolinear) · [toSrgb](#colorconversiontosrgb)

###### [ColorMath.java](src/main/java/mosaic/color/ColorMath.java)

[squaredDistance](#colormathsquareddistance)

###### [Oklab.java](src/main/java/mosaic/color/Oklab.java)

[Oklab constructor](#oklab-constructor) · [cube](#oklabcube) · [fromArgb](#oklabfromargb) · [squaredDistance](#oklabsquareddistance) · [toArgb](#oklabtoargb) · [toLinearRgb](#oklabtolinearrgb)

##### Index: mosaic.fabrication

###### [CuttingTemplateGenerator.java](src/main/java/mosaic/fabrication/CuttingTemplateGenerator.java)

[StockSheet.purchasedAreaMm2](#cuttingtemplategeneratorstocksheetpurchasedareamm2) · [StockSheet.unoccupiedRectangleAreaMm2](#cuttingtemplategeneratorstocksheetunoccupiedrectangleareamm2) · [StockSheet.unusedStockAreaMm2](#cuttingtemplategeneratorstocksheetunusedstockareamm2) · [choosePlacement](#cuttingtemplategeneratorchooseplacement) · [createSheet](#cuttingtemplategeneratorcreatesheet) · [generateIndividualTemplates](#cuttingtemplategeneratorgenerateindividualtemplates) · [generateLayout](#cuttingtemplategeneratorgeneratelayout) · [generateStockSheets](#cuttingtemplategeneratorgeneratestocksheets) · [placementTransform](#cuttingtemplategeneratorplacementtransform)

###### [FabricationGeometry.java](src/main/java/mosaic/fabrication/FabricationGeometry.java)

[CutPiece constructor](#fabricationgeometrycutpiece-constructor) · [CutPiece.netCutAreaMm2](#fabricationgeometrycutpiecenetcutareamm2) · [countComponents](#fabricationgeometrycountcomponents) · [prepare](#fabricationgeometryprepare)

###### [FabricationSvg.java](src/main/java/mosaic/fabrication/FabricationSvg.java)

[appendCut](#fabricationsvgappendcut) · [appendLabel](#fabricationsvgappendlabel) · [appendPieceLabels](#fabricationsvgappendpiecelabels) · [escape](#fabricationsvgescape) · [findInteriorAnchor](#fabricationsvgfindinterioranchor) · [labelWidth](#fabricationsvglabelwidth) · [openCutPage](#fabricationsvgopencutpage) · [openPage](#fabricationsvgopenpage) · [planPieceLabel](#fabricationsvgplanpiecelabel)

###### [FabricationValidator.java](src/main/java/mosaic/fabrication/FabricationValidator.java)

[Stock constructor](#fabricationvalidatorstock-constructor) · [diagnoseClearance](#fabricationvalidatordiagnoseclearance) · [fits](#fabricationvalidatorfits) · [validate](#fabricationvalidatorvalidate)

###### [MaterialInventoryGenerator.java](src/main/java/mosaic/fabrication/MaterialInventoryGenerator.java)

[generateInventory](#materialinventorygeneratorgenerateinventory)

###### [TileBlueprintGenerator.java](src/main/java/mosaic/fabrication/TileBlueprintGenerator.java)

[generateBlueprint](#tileblueprintgeneratorgenerateblueprint)

##### Index: mosaic.generation

###### [AdaptiveRegionGrowth.java](src/main/java/mosaic/generation/AdaptiveRegionGrowth.java)

[AdaptiveRegionGrowth constructor](#adaptiveregiongrowth-constructor) · [belongs](#adaptiveregiongrowthbelongs) · [calculateCellContrast](#adaptiveregiongrowthcalculatecellcontrast) · [calculateLocalAverage](#adaptiveregiongrowthcalculatelocalaverage) · [calculateNormalizedContrast](#adaptiveregiongrowthcalculatenormalizedcontrast) · [calculateSquaredContrastScale](#adaptiveregiongrowthcalculatesquaredcontrastscale) · [createIntegralTable](#adaptiveregiongrowthcreateintegraltable) · [createWeightedTile](#adaptiveregiongrowthcreateweightedtile) · [getCellMoments](#adaptiveregiongrowthgetcellmoments) · [growRegions](#adaptiveregiongrowthgrowregions) · [offerNeighborCell](#adaptiveregiongrowthofferneighborcell) · [offerNeighbors](#adaptiveregiongrowthofferneighbors) · [placeSeeds](#adaptiveregiongrowthplaceseeds) · [sumRectangle](#adaptiveregiongrowthsumrectangle) · [wouldCreateDiagonalContact](#adaptiveregiongrowthwouldcreatediagonalcontact)

###### [DelaunayMesh.java](src/main/java/mosaic/generation/DelaunayMesh.java)

[DelaunayMesh constructor](#delaunaymesh-constructor) · [Edge constructor](#delaunaymeshedge-constructor) · [Triangle.edges](#delaunaymeshtriangleedges) · [Triangle.opposite](#delaunaymeshtriangleopposite) · [addPoint](#delaunaymeshaddpoint) · [addTriangle](#delaunaymeshaddtriangle) · [contains](#delaunaymeshcontains) · [createGeometry](#delaunaymeshcreategeometry) · [insertSite](#delaunaymeshinsertsite) · [isExterior](#delaunaymeshisexterior) · [legalizeEdges](#delaunaymeshlegalizeedges) · [removeTriangle](#delaunaymeshremovetriangle)

###### [IrregularGenerator.java](src/main/java/mosaic/generation/IrregularGenerator.java)

[calculateLatticeDomain](#irregulargeneratorcalculatelatticedomain) · [generate](#irregulargeneratorgenerate) · [generateGeometry](#irregulargeneratorgenerategeometry) · [generateRefined](#irregulargeneratorgeneraterefined) · [prepareGeometry](#irregulargeneratorpreparegeometry)

###### [RectangleGenerator.java](src/main/java/mosaic/generation/RectangleGenerator.java)

[enqueueRegion](#rectanglegeneratorenqueueregion) · [findBestCut](#rectanglegeneratorfindbestcut) · [generate](#rectanglegeneratorgenerate) · [generateGeometry](#rectanglegeneratorgenerategeometry) · [splitRegion](#rectanglegeneratorsplitregion)

###### [RegionAgglomeration.java](src/main/java/mosaic/generation/RegionAgglomeration.java)

[RegionAgglomeration constructor](#regionagglomeration-constructor) · [Region constructor](#regionagglomerationregion-constructor) · [Seam.add](#regionagglomerationseamadd) · [addSeam](#regionagglomerationaddseam) · [belongs](#regionagglomerationbelongs) · [calculateMergeCost](#regionagglomerationcalculatemergecost) · [connectRegions](#regionagglomerationconnectregions) · [labels](#regionagglomerationlabels) · [mergeRegions](#regionagglomerationmergeregions) · [mergeUntil](#regionagglomerationmergeuntil) · [recoverUsefulCut](#regionagglomerationrecoverusefulcut) · [wouldCreateContact](#regionagglomerationwouldcreatecontact)

###### [TileGenerator.java](src/main/java/mosaic/generation/TileGenerator.java)

[calculateNearestGridLength](#tilegeneratorcalculatenearestgridlength) · [generate](#tilegeneratorgenerate)

###### [TriangulationGenerator.java](src/main/java/mosaic/generation/TriangulationGenerator.java)

[createSites](#triangulationgeneratorcreatesites) · [enqueueRegion](#triangulationgeneratorenqueueregion) · [generate](#triangulationgeneratorgenerate) · [generateGeometry](#triangulationgeneratorgenerategeometry) · [splitRegion](#triangulationgeneratorsplitregion)

##### Index: mosaic.geometry

###### [AreaMath.java](src/main/java/mosaic/geometry/AreaMath.java)

[calculateArea](#areamathcalculatearea) · [calculatePixelCoverage](#areamathcalculatepixelcoverage) · [calculateRectangleCoverage](#areamathcalculaterectanglecoverage) · [containsArea](#areamathcontainsarea) · [readPoint](#areamathreadpoint) · [subtractArea](#areamathsubtractarea)

###### [BezierMath.java](src/main/java/mosaic/geometry/BezierMath.java)

[evaluatePoint](#beziermathevaluatepoint) · [evaluateQuadratic](#beziermathevaluatequadratic) · [reverseSegment](#beziermathreversesegment)

###### [BoundaryCurveFitter.java](src/main/java/mosaic/geometry/BoundaryCurveFitter.java)

[calculateDotProduct](#boundarycurvefittercalculatedotproduct) · [calculatePolylineLength](#boundarycurvefittercalculatepolylinelength) · [calculateUnitDirection](#boundarycurvefittercalculateunitdirection) · [findPointAlongTrace](#boundarycurvefitterfindpointalongtrace) · [fitBoundary](#boundarycurvefitterfitboundary) · [fitCubic](#boundarycurvefitterfitcubic) · [fitSpan](#boundarycurvefitterfitspan) · [meetsFitCriteria](#boundarycurvefittermeetsfitcriteria) · [offsetPoint](#boundarycurvefitteroffsetpoint) · [resampleTrace](#boundarycurvefitterresampletrace) · [traceBoundary](#boundarycurvefittertraceboundary)

###### [BoundaryLoops.java](src/main/java/mosaic/geometry/BoundaryLoops.java)

[findOuterLoop](#boundaryloopsfindouterloop) · [reconstructLoops](#boundaryloopsreconstructloops)

###### [BoundaryRefiner.java](src/main/java/mosaic/geometry/BoundaryRefiner.java)

[applyCandidates](#boundaryrefinerapplycandidates) · [insertJunction](#boundaryrefinerinsertjunction) · [reshapeBoundary](#boundaryrefinerreshapeboundary) · [splitReference](#boundaryrefinersplitreference)

###### [BoundarySimplifier.java](src/main/java/mosaic/geometry/BoundarySimplifier.java)

[extendChain](#boundarysimplifierextendchain) · [joinChains](#boundarysimplifierjoinchains) · [rebuildPartition](#boundarysimplifierrebuildpartition) · [replaceLoop](#boundarysimplifierreplaceloop)

###### [CoordinateConversion.java](src/main/java/mosaic/geometry/CoordinateConversion.java)

[createRasterTransform](#coordinateconversioncreaterastertransform) · [createSourceTransform](#coordinateconversioncreatesourcetransform) · [fromReferencePixels](#coordinateconversionfromreferencepixels) · [fromRelativePosition](#coordinateconversionfromrelativeposition) · [toReferencePixels](#coordinateconversiontoreferencepixels) · [toRelativePosition](#coordinateconversiontorelativeposition)

###### [CuttingGeometryValidation.java](src/main/java/mosaic/geometry/CuttingGeometryValidation.java)

[ExactPoint constructor](#cuttinggeometryvalidationexactpoint-constructor) · [ExactPoint.midpoint](#cuttinggeometryvalidationexactpointmidpoint) · [Primitive constructor](#cuttinggeometryvalidationprimitive-constructor) · [diameter](#cuttinggeometryvalidationdiameter) · [endpointsAuthorized](#cuttinggeometryvalidationendpointsauthorized) · [monotone](#cuttinggeometryvalidationmonotone) · [requireSeparated](#cuttinggeometryvalidationrequireseparated) · [separated](#cuttinggeometryvalidationseparated) · [side](#cuttinggeometryvalidationside) · [sideRange](#cuttinggeometryvalidationsiderange) · [subdivide](#cuttinggeometryvalidationsubdivide) · [toExact](#cuttinggeometryvalidationtoexact) · [validate](#cuttinggeometryvalidationvalidate) · [validatePair](#cuttinggeometryvalidationvalidatepair) · [validateSimple](#cuttinggeometryvalidationvalidatesimple)

###### [GeometryAdjacency.java](src/main/java/mosaic/geometry/GeometryAdjacency.java)

[GeometryAdjacency constructor](#geometryadjacency-constructor) · [getIncidentBoundaryIds](#geometryadjacencygetincidentboundaryids) · [getIncidentPieceIds](#geometryadjacencygetincidentpieceids) · [getNeighborPieceIds](#geometryadjacencygetneighborpieceids)

###### [GeometryRefiner.java](src/main/java/mosaic/geometry/GeometryRefiner.java)

[acceptConstrainedEdit](#geometryrefineracceptconstrainededit) · [acceptUnrestrictedEdit](#geometryrefineracceptunrestrictededit) · [adaptExchange](#geometryrefineradaptexchange) · [adaptSeams](#geometryrefineradaptseams) · [countCurveControls](#geometryrefinercountcurvecontrols) · [explicitGeometry](#geometryrefinerexplicitgeometry) · [findChangedPieceIds](#geometryrefinerfindchangedpieceids) · [isSimpler](#geometryrefinerissimpler) · [pieceChanged](#geometryrefinerpiecechanged) · [refine](#geometryrefinerrefine) · [refineDesign](#geometryrefinerrefinedesign) · [refineGeometry](#geometryrefinerrefinegeometry)

###### [GeometryValidation.java](src/main/java/mosaic/geometry/GeometryValidation.java)

[createValidatedPieceArea](#geometryvalidationcreatevalidatedpiecearea) · [flattenRing](#geometryvalidationflattenring) · [hasCollinearReversal](#geometryvalidationhascollinearreversal) · [isDomainBoundary](#geometryvalidationisdomainboundary) · [validateBoundarySegments](#geometryvalidationvalidateboundarysegments) · [validateDisjointRings](#geometryvalidationvalidatedisjointrings) · [validateIncidence](#geometryvalidationvalidateincidence) · [validatePartition](#geometryvalidationvalidatepartition) · [validateSimpleRing](#geometryvalidationvalidatesimplering)

###### [JunctionRefinement.java](src/main/java/mosaic/geometry/JunctionRefinement.java)

[adjustArm](#junctionrefinementadjustarm) · [applyJunction](#junctionrefinementapplyjunction) · [findContinuation](#junctionrefinementfindcontinuation) · [refine](#junctionrefinementrefine)

###### [LatticePartitionBuilder.java](src/main/java/mosaic/geometry/LatticePartitionBuilder.java)

[addReference](#latticepartitionbuilderaddreference) · [createGeometry](#latticepartitionbuildercreategeometry) · [findOrCreateVertexId](#latticepartitionbuilderfindorcreatevertexid) · [incidentLabel](#latticepartitionbuilderincidentlabel) · [traceSeams](#latticepartitionbuildertraceseams)

###### [PieceCleanup.java](src/main/java/mosaic/geometry/PieceCleanup.java)

[measureGrain](#piececleanupmeasuregrain) · [measureGrains](#piececleanupmeasuregrains) · [measurePerimeter](#piececleanupmeasureperimeter) · [prepareRecoverySites](#piececleanuppreparerecoverysites) · [recoverCut](#piececleanuprecovercut) · [refineCount](#piececleanuprefinecount) · [scoreCutSupport](#piececleanupscorecutsupport)

###### [PieceMerger.java](src/main/java/mosaic/geometry/PieceMerger.java)

[mergePieces](#piecemergermergepieces)

###### [PiecePathBuilder.java](src/main/java/mosaic/geometry/PiecePathBuilder.java)

[appendBoundary](#piecepathbuilderappendboundary) · [appendSegment](#piecepathbuilderappendsegment) · [createBoundaryPath](#piecepathbuildercreateboundarypath) · [createLoopPath](#piecepathbuildercreatelooppath) · [createPiecePath](#piecepathbuildercreatepiecepath) · [getVertexPoint](#piecepathbuildergetvertexpoint)

###### [PieceSplitter.java](src/main/java/mosaic/geometry/PieceSplitter.java)

[SplitCandidate.createValidatedPartition](#piecesplittersplitcandidatecreatevalidatedpartition) · [copyLoopArc](#piecesplittercopylooparc) · [findLoopStartVertexIndex](#piecesplitterfindloopstartvertexindex) · [planSplit](#piecesplitterplansplit) · [splitPiece](#piecesplittersplitpiece)

###### [PointMath.java](src/main/java/mosaic/geometry/PointMath.java)

[calculateCrossProduct](#pointmathcalculatecrossproduct) · [calculateDistance](#pointmathcalculatedistance) · [findClosestPointOnSegment](#pointmathfindclosestpointonsegment) · [inCircle](#pointmathincircle) · [interpolatePoint](#pointmathinterpolatepoint) · [orientation](#pointmathorientation) · [segmentsIntersect](#pointmathsegmentsintersect) · [sign](#pointmathsign) · [withinSegmentBounds](#pointmathwithinsegmentbounds)

###### [PolygonMath.java](src/main/java/mosaic/geometry/PolygonMath.java)

[calculateCentroid](#polygonmathcalculatecentroid) · [calculatePerimeter](#polygonmathcalculateperimeter) · [calculateSignedArea](#polygonmathcalculatesignedarea)

###### [RectangularPartitionBuilder.java](src/main/java/mosaic/geometry/RectangularPartitionBuilder.java)

[EdgeKey.of](#rectangularpartitionbuilderedgekeyof) · [addEdge](#rectangularpartitionbuilderaddedge) · [createGeometry](#rectangularpartitionbuildercreategeometry) · [createRing](#rectangularpartitionbuildercreatering) · [findOrCreateVertex](#rectangularpartitionbuilderfindorcreatevertex)

###### [SeamGuide.java](src/main/java/mosaic/geometry/SeamGuide.java)

[SeamGuide constructor](#seamguide-constructor) · [calculateCrossSeamContrast](#seamguidecalculatecrossseamcontrast) · [calculateEdgeSupport](#seamguidecalculateedgesupport) · [calculateGuideScale](#seamguidecalculateguidescale) · [calculateNearbyContrast](#seamguidecalculatenearbycontrast) · [chooseOffsets](#seamguidechooseoffsets) · [estimateClearance](#seamguideestimateclearance) · [findCorners](#seamguidefindcorners) · [isContourRidge](#seamguideiscontourridge) · [proposeBoundary](#seamguideproposeboundary) · [simplifyOriginalBoundary](#seamguidesimplifyoriginalboundary)

##### Index: mosaic.image

###### [AnalysisImage.java](src/main/java/mosaic/image/AnalysisImage.java)

[calculateAnalysisDomain](#analysisimagecalculateanalysisdomain)

###### [AnalysisOptions.java](src/main/java/mosaic/image/AnalysisOptions.java)

[AnalysisOptions constructor](#analysisoptions-constructor) · [fullResolution](#analysisoptionsfullresolution)

###### [ColorMomentAccumulator.java](src/main/java/mosaic/image/ColorMomentAccumulator.java)

[ColorMomentAccumulator constructor](#colormomentaccumulator-constructor) · [add](#colormomentaccumulatoradd) · [addPixel](#colormomentaccumulatoraddpixel) · [addPixelFrom](#colormomentaccumulatoraddpixelfrom) · [addStoredSummary](#colormomentaccumulatoraddstoredsummary) · [calculateConstrainedError](#colormomentaccumulatorcalculateconstrainederror) · [calculateRepresentativeColor](#colormomentaccumulatorcalculaterepresentativecolor) · [calculateSplitGain](#colormomentaccumulatorcalculatesplitgain) · [clear](#colormomentaccumulatorclear) · [colorError](#colormomentaccumulatorcolorerror) · [coverage](#colormomentaccumulatorcoverage) · [mean](#colormomentaccumulatormean) · [merge](#colormomentaccumulatormerge) · [toDisplayArgb](#colormomentaccumulatortodisplayargb) · [visibleArea](#colormomentaccumulatorvisiblearea) · [writePixelTo](#colormomentaccumulatorwritepixelto) · [writeSummaryTo](#colormomentaccumulatorwritesummaryto)

###### [ContourAnalysis.java](src/main/java/mosaic/image/ContourAnalysis.java)

[ContourAnalysis constructor](#contouranalysis-constructor) · [calculateContrast](#contouranalysiscalculatecontrast) · [calculateProbeRadius](#contouranalysiscalculateproberadius) · [sample](#contouranalysissample)

###### [ImageSampling.java](src/main/java/mosaic/image/ImageSampling.java)

[collectColorStatistics](#imagesamplingcollectcolorstatistics) · [collectPieceStatistics](#imagesamplingcollectpiecestatistics) · [collectRectangleStatistics](#imagesamplingcollectrectanglestatistics) · [collectRegionBlock](#imagesamplingcollectregionblock) · [resampleDesign](#imagesamplingresampledesign) · [sampleDesign](#imagesamplingsampledesign) · [sampleMean](#imagesamplingsamplemean)

###### [LatticePixelCoverage.java](src/main/java/mosaic/image/LatticePixelCoverage.java)

[LatticePixelCoverage constructor](#latticepixelcoverage-constructor) · [denominator](#latticepixelcoveragedenominator) · [forEachPixel](#latticepixelcoverageforeachpixel)

###### [PieceReconstructionEvaluator.java](src/main/java/mosaic/image/PieceReconstructionEvaluator.java)

[calculateMaterialConstrainedError](#piecereconstructionevaluatorcalculatematerialconstrainederror) · [calculateReconstructionError](#piecereconstructionevaluatorcalculatereconstructionerror)

###### [RectangularRegionStatistics.java](src/main/java/mosaic/image/RectangularRegionStatistics.java)

[RectangularRegionStatistics constructor](#rectangularregionstatistics-constructor) · [addStoredCellSummary](#rectangularregionstatisticsaddstoredcellsummary) · [arrayLength](#rectangularregionstatisticsarraylength) · [calculateCellOffset](#rectangularregionstatisticscalculatecelloffset) · [calculateColorError](#rectangularregionstatisticscalculatecolorerror) · [calculateEligibleSplitGains](#rectangularregionstatisticscalculateeligiblesplitgains) · [calculateSplitGains](#rectangularregionstatisticscalculatesplitgains) · [collectLine](#rectangularregionstatisticscollectline) · [collectStatistics](#rectangularregionstatisticscollectstatistics) · [estimateTableBytes](#rectangularregionstatisticsestimatetablebytes) · [populateCells](#rectangularregionstatisticspopulatecells) · [populateStrips](#rectangularregionstatisticspopulatestrips) · [validateRegion](#rectangularregionstatisticsvalidateregion) · [validateTableBudget](#rectangularregionstatisticsvalidatetablebudget)

###### [SplitGainVerification.java](src/main/java/mosaic/image/SplitGainVerification.java)

[FirstMoments.add](#splitgainverificationfirstmomentsadd) · [FirstMoments.calculateGain](#splitgainverificationfirstmomentscalculategain) · [FirstMoments.ofColor](#splitgainverificationfirstmomentsofcolor) · [FirstMoments.subtract](#splitgainverificationfirstmomentssubtract) · [calculateGains](#splitgainverificationcalculategains) · [isAmbiguous](#splitgainverificationisambiguous)

##### Index: mosaic.material

###### [MaterialCatalog.java](src/main/java/mosaic/material/MaterialCatalog.java)

[MaterialCatalog constructor](#materialcatalog-constructor) · [validateDefinitions](#materialcatalogvalidatedefinitions)

###### [MaterialColorMatcher.java](src/main/java/mosaic/material/MaterialColorMatcher.java)

[MaterialColorMatcher constructor](#materialcolormatcher-constructor) · [findNearestColor](#materialcolormatcherfindnearestcolor) · [findNearestIndex](#materialcolormatcherfindnearestindex) · [findNearestMaterial](#materialcolormatcherfindnearestmaterial)

###### [MaterialCsvCodec.java](src/main/java/mosaic/material/MaterialCsvCodec.java)

[decode](#materialcsvcodecdecode) · [decodeHistorical](#materialcsvcodecdecodehistorical) · [decodeRows](#materialcsvcodecdecoderows) · [encode](#materialcsvcodecencode) · [parseHex](#materialcsvcodecparsehex) · [parseRows](#materialcsvcodecparserows) · [quote](#materialcsvcodecquote)

###### [MaterialToPieceAssigner.java](src/main/java/mosaic/material/MaterialToPieceAssigner.java)

[assignMaterials](#materialtopieceassignerassignmaterials) · [isEligible](#materialtopieceassigneriseligible)

###### [MosaicMaterial.java](src/main/java/mosaic/material/MosaicMaterial.java)

[MosaicMaterial constructor](#mosaicmaterial-constructor)

###### [PaletteGenerator.java](src/main/java/mosaic/material/PaletteGenerator.java)

[calculateCandidateLoss](#palettegeneratorcalculatecandidateloss) · [calculatePaletteLoss](#palettegeneratorcalculatepaletteloss) · [collectSamples](#palettegeneratorcollectsamples) · [generatePalette](#palettegeneratorgeneratepalette) · [improveBySwaps](#palettegeneratorimprovebyswaps) · [selectPalette](#palettegeneratorselectpalette) · [updateNearest](#palettegeneratorupdatenearest)

###### [SameMaterialMerger.java](src/main/java/mosaic/material/SameMaterialMerger.java)

[merge](#samematerialmergermerge)

##### Index: mosaic.model

###### [Boundary.java](src/main/java/mosaic/model/Boundary.java)

[Boundary constructor](#boundary-constructor) · [directedEndVertexId](#boundarydirectedendvertexid) · [directedStartVertexId](#boundarydirectedstartvertexid)

###### [DesignDomain.java](src/main/java/mosaic/model/DesignDomain.java)

[DesignDomain constructor](#designdomain-constructor) · [coordinateScale](#designdomaincoordinatescale) · [geometryHeight](#designdomaingeometryheight) · [geometryWidth](#designdomaingeometrywidth)

###### [MosaicDesign.java](src/main/java/mosaic/model/MosaicDesign.java)

[MosaicDesign constructor](#mosaicdesign-constructor) · [displayArgb](#mosaicdesigndisplayargb) · [getAssignments](#mosaicdesigngetassignments) · [setAssignment](#mosaicdesignsetassignment) · [setAssignments](#mosaicdesignsetassignments) · [sourceTransformation](#mosaicdesignsourcetransformation)

###### [Piece.java](src/main/java/mosaic/model/Piece.java)

[Piece constructor](#piece-constructor) · [loops](#pieceloops)

###### [PieceAssignment.java](src/main/java/mosaic/model/PieceAssignment.java)

[PieceAssignment constructor](#pieceassignment-constructor) · [displayArgb](#pieceassignmentdisplayargb) · [withManualColor](#pieceassignmentwithmanualcolor) · [withMaterial](#pieceassignmentwithmaterial) · [withRepresentativeColor](#pieceassignmentwithrepresentativecolor) · [withoutOverride](#pieceassignmentwithoutoverride)

###### [PieceGeometry.java](src/main/java/mosaic/model/PieceGeometry.java)

[PieceGeometry constructor](#piecegeometry-constructor) · [highestId](#piecegeometryhighestid)

###### [Point.java](src/main/java/mosaic/model/Point.java)

[Point constructor](#point-constructor)

###### [RepresentativeColor.java](src/main/java/mosaic/model/RepresentativeColor.java)

[RepresentativeColor constructor](#representativecolor-constructor) · [displayArgb](#representativecolordisplayargb)

###### [SourceTransformation.java](src/main/java/mosaic/model/SourceTransformation.java)

[SourceTransformation constructor](#sourcetransformation-constructor) · [identity](#sourcetransformationidentity) · [toSourceBounds](#sourcetransformationtosourcebounds) · [validateSource](#sourcetransformationvalidatesource)

###### [TileGrid.java](src/main/java/mosaic/model/TileGrid.java)

[TileGrid constructor](#tilegrid-constructor) · [columns](#tilegridcolumns) · [countCells](#tilegridcountcells) · [pieceId](#tilegridpieceid) · [rows](#tilegridrows) · [tileBounds](#tilegridtilebounds)

##### Index: mosaic.render

###### [ComparisonGrid.java](src/main/java/mosaic/render/ComparisonGrid.java)

[compose](#comparisongridcompose)

###### [MosaicRenderer.java](src/main/java/mosaic/render/MosaicRenderer.java)

[Row constructor](#mosaicrendererrow-constructor) · [Row.addArea](#mosaicrendererrowaddarea) · [Row.addPixelContribution](#mosaicrendererrowaddpixelcontribution) · [Row.addRectangle](#mosaicrendererrowaddrectangle) · [Row.writeAndClearRow](#mosaicrendererrowwriteandclearrow) · [render](#mosaicrendererrender) · [renderPieces](#mosaicrendererrenderpieces) · [renderTiles](#mosaicrendererrendertiles)

##### Index: mosaic.serialization

###### [MosaicJsonCodec.java](src/main/java/mosaic/serialization/MosaicJsonCodec.java)

[decodeBoundary](#mosaicjsoncodecdecodeboundary) · [decodeDesign](#mosaicjsoncodecdecodedesign) · [decodeGeometry](#mosaicjsoncodecdecodegeometry) · [encodeBoundary](#mosaicjsoncodecencodeboundary) · [encodeDesign](#mosaicjsoncodecencodedesign) · [encodeGeometry](#mosaicjsoncodecencodegeometry) · [indexById](#mosaicjsoncodecindexbyid)

###### [MosaicSvgCodec.java](src/main/java/mosaic/serialization/MosaicSvgCodec.java)

[appendPoint](#mosaicsvgcodecappendpoint) · [calculateBaseFingerprint](#mosaicsvgcodeccalculatebasefingerprint) · [childElements](#mosaicsvgcodecchildelements) · [decodeDesign](#mosaicsvgcodecdecodedesign) · [encodeBoundaryPath](#mosaicsvgcodecencodeboundarypath) · [encodeDesign](#mosaicsvgcodecencodedesign) · [encodeGridPath](#mosaicsvgcodecencodegridpath) · [formatViewBox](#mosaicsvgcodecformatviewbox) · [importPieceGeometry](#mosaicsvgcodecimportpiecegeometry) · [parseBoundary](#mosaicsvgcodecparseboundary) · [parseRoot](#mosaicsvgcodecparseroot) · [readNumber](#mosaicsvgcodecreadnumber) · [readPoint](#mosaicsvgcodecreadpoint) · [readPositiveId](#mosaicsvgcodecreadpositiveid) · [requireAttributes](#mosaicsvgcodecrequireattributes)

##### Index: mosaic.video

###### [VideoMosaicProcessor.java](src/main/java/mosaic/video/VideoMosaicProcessor.java)

[VideoMosaicProcessor constructor](#videomosaicprocessor-constructor) · [adaptGeometry](#videomosaicprocessoradaptgeometry) · [canRegenerate](#videomosaicprocessorcanregenerate) · [captureOverrides](#videomosaicprocessorcaptureoverrides) · [copyDesign](#videomosaicprocessorcopydesign) · [copyImage](#videomosaicprocessorcopyimage) · [getCurrentDesign](#videomosaicprocessorgetcurrentdesign) · [getIdentityEpoch](#videomosaicprocessorgetidentityepoch) · [processFrame](#videomosaicprocessorprocessframe) · [reset](#videomosaicprocessorreset) · [selectAssignment](#videomosaicprocessorselectassignment) · [smoothRepresentativeColor](#videomosaicprocessorsmoothrepresentativecolor) · [validatePixelBudget](#videomosaicprocessorvalidatepixelbudget)

###### [VideoOptions.java](src/main/java/mosaic/video/VideoOptions.java)

[VideoOptions constructor](#videooptions-constructor)

## Mathematical and source provenance

This section identifies the mathematical references, source adaptations and engineering constants used by the distributed implementation. Named constants and detailed derivations are explained at the corresponding [developer guide methods](#method-index). Mathematical precedent is not evidence that source code was copied or that numerical parameters have independent empirical calibration. Production generation is deterministic, without a random seed or random process.

### Color, sampling and statistics

- **Packed color and sRGB:** Java 21 [ColorModel](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/image/ColorModel.html) identifies the default packed sRGB ARGB layout. Bit shifts/masks are the direct four-byte decomposition. IEC 61966-2-1 specifies the piecewise sRGB transfer; the owner-supplied `ColorConverter.java` also documents the encoded transfer. The lookup table and inverse are independent implementations.
- **Oklab:** Björn Ottosson, [A perceptual color space for image processing](https://bottosson.github.io/posts/oklab/), December 2020, matrices updated 2021-01-25. The forward/inverse matrix coefficients and cube-root/cube transforms come from this publication; the Java implementation is independent of the supplied C++ source, which the author offers under public-domain or MIT terms. Squared Euclidean distance is computed on unquantized coordinates; gamut clipping is display-only. Numerical representability uses independent absolute row-sum upper bounds (3 and 8) and factor-two overflow headroom; these are mathematical engineering bounds, not perceptual limits.
- **Weighted central moments:** `ColorMomentAccumulator`, `PieceReconstructionEvaluator`, and material matching use effective weight equal to fractional area times opacity. The combined scatter identity is derived by expanding the squared norm around the weighted mean; the cross term vanishes and the added scatter is `W_A W_B / (W_A + W_B) × ||μ_B − μ_A||²`. Related mathematical precedent: Chan, Golub and LeVeque, [Algorithms for Computing the Sample Variance: Analysis and Recommendations](https://doi.org/10.1080/00031305.1983.10483115), 1983. The implementation is independently derived. Fixed-material loss adds total weight times squared distance to the material color.
- **Fractional coverage:** `LatticePixelCoverage` uses a common integer denominator given by the lattice dimension product, direct interval intersection and original pixel samples. `ImageSampling` uses product overlap for rectangles, recursively partitions integer blocks and clips partial coverage with Java Area. Four coordinate ULPs are a local boundary-rounding allowance, not a published accuracy guarantee. `AnalysisImage` selects an aspect-preserving analysis lattice without resampling the original color data.
- **Rectangular statistics:** the 16-cell strip length and 1,024 MiB default indexed payload budget are project engineering choices; neither is an external mathematical constant or total JVM heap guarantee. `SplitGainVerification` derives gain from exact first moments of represented binary-double coordinates and integer area/alpha weights. For weights P,Q, coordinate sums S,T and denominator D, gain is `||QS−PT||² / (P Q (P+Q) D)`. DECIMAL128 is used for final division; the IEEE unit-roundoff filter uses the `γ_n = n u/(1−n u)` form and conservative local factors, not a formal forward-error guarantee.
- **Rendering:** premultiplied area-weighted linear-RGB accumulation followed by straight-alpha reconstruction is independently derived. The raster coverage diagnostic scales the partition tolerance into pixel units and caps it at half an encoded opacity step; 64 coordinate ULPs per contribution are an engineering allowance, not a native clipping error certificate. Actual coverage is not normalized.

### Geometry and numerical validation

- `PointMath`, `PolygonMath`, and `CoordinateConversion`: Euclidean distance, projections, cross products, translated signed triangle area and centroid, affine coordinate mapping. Translation reduces cancellation; the centroid factor of three is the triangle's arithmetic vertex mean. Independent algebraic implementations.
- `BezierMath`, `PiecePathBuilder`: de Casteljau interpolation, Bézier polynomial evaluation, control reversal and native line/quadratic/cubic paths, using independent implementations of standard identities. Java 21 [Path2D](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/geom/Path2D.html), [PathIterator](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/geom/PathIterator.html), [AffineTransform](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/geom/AffineTransform.html), and [Area](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/geom/Area.html) supply geometry interfaces/Boolean operations.
- `AreaMath`: Green's theorem gives oriented area `1/2 ∫(x y′ − y x′) dt`. For translated power coefficients a_i the integral is `Σ_{i<j} (j−i)/(i+j) cross(a_i,a_j)`. Substitution of Bézier controls yields the line, quadratic and cubic expressions documented at [calculateArea](#areamathcalculatearea); direct derivation, exact in real arithmetic for the represented polynomial contours. Floating-point and native clipping remain limiting factors.
- `PointMath.orientation` and `inCircle`: Jonathan R. Shewchuk, [Adaptive Precision Floating-Point Arithmetic and Fast Robust Geometric Predicates](https://www.cs.cmu.edu/~quake/robust.html), 1997, mathematical/numerical precedent. The orientation filter uses local error reasoning and exact decimal fallback for represented binary doubles; the translated lifted determinant uses exact decimal sign evaluation. No expansion/C code copied. Segment intersection uses the standard orientation and collinear-bound tests.
- `GeometryValidation`: independent shared-boundary incidence and ring checks, native Area containment, point orientation and signed-area checks. Collinear reversal uses a local dot product. Nonnegative cubic chord derivative follows from the scalar quadratic Bernstein polynomial (with negative middle control b, interior negativity iff b² > ac when a,c ≥ 0). Flattening 1e-5, minimum area 1e-12 and relative partition-area check 1e-9 are local numerical allowances, not certified fabrication tolerances.
- `CuttingGeometryValidation`: independent exact dyadic subdivision with the Bernstein control-hull property and supporting-line signs, using explicit endpoint authorization. Depth 52 relates to binary64 significand precision as a resource bound; uncertain separation rejects. Not an external proof implementation or manufacturing tolerance.
- `GeometryAdjacency`, `BoundaryLoops`, `PieceSplitter`, `PieceMerger`, `BoundaryRefiner`, `BoundarySimplifier`: original directed-incidence bookkeeping, canceled shared edges and cycle reconstruction under the authoritative geometry model. Deterministic increasing identities and transactional validation are internal design decisions.

### Generator and refinement source relationships

The owner-supplied `MosaicGenerator_vFinal.zip` (SHA-256 `009d2d259ffea844cfdc02baba6bc982e6bd9b8b99cd9047cda6e14502a4ffe4`) supplies project-specific algorithmic precedent. Reference to a class identifies the source of inspiration/adaptation; the ultimate external authorship of inherited heuristics is not established. No license is newly assigned to that source.

- **Tiles and rectangles:** `generation/TileGenerator.java` informs tile row sizing, crop semantics and the 500,000-cell policy; `generation/intarsia/RectangleGenerator.java` informs greedy error-driven binary subdivision and aligned T-junctions. The current implementation uses shared original-source Oklab moments and independently implemented shared topology. Summed-area inclusion–exclusion and the least-squares split gain are standard identities.
- **Triangulation:** `ImageAdaptiveMeshGenerator.java` informs adaptive regional allocation. Standard incremental Delaunay insertion and Lawson edge legalization are described in [ETH Zürich computational geometry lecture notes](https://ti.inf.ethz.ch/ew/lehre/CG12/lecture/CG%20lecture%20notes.pdf) and [University of Bern Delaunay mesh generation notes](https://slides.cgg.unibe.ch/GP20/07_Delaunay_Mesh_Generation.html); independently implemented with the shared predicates. Interior insertion adds two faces, exterior insertion one; flips preserve face count. Deterministic centers, exterior candidates and tie ordering are project choices.
- **Irregular generation:** `ImageContourGenerator`, `EdgeGuidedContourGenerator`, `AdaptiveIntarsiaGenerator`, `AdaptiveRegionSegmenter`, `AdaptiveDetailMap`, `AdaptiveRegionGraph`, `ArtisticIntarsiaGenerator`, `BoundaryGuidedSegmenter`, and `RasterVectorizer` inform image-driven connected regions, detail-weighted median partition, site oversampling (2.65, rounded to 3), 110 analysis cells per target piece, contour/site-color growth, seam evidence and temporary binary merge histories. Current density, RMS contrast normalization, contour probes, short-contact protection and squared-area concentration are independent project heuristics, not published calibrated constants. Joe H. Ward Jr., [Hierarchical Grouping to Optimize an Objective Function](https://doi.org/10.1080/01621459.1963.10500845), 1963, is conceptual precedent for least-increase grouping; the normalized, adjacency-constrained objective is not Ward clustering. `wouldCreateContact` derives local corner occupancy directly from four-connected cells. Scalar integral tables, area concentration increment and graph updates are independently derived.
- **Refinement:** owner-source `SeamMath`, `SharedVertexSmoother`, `SharedSeamRefiner`, `IntarsiaContourRefiner`, `FlowingSeamRefiner`, `JunctionSeamRefiner` and `RefinedIntarsiaGenerator` inform arc-length parameterization, least-squares endpoint handles, broad-turn anchoring, normal-offset search, clearance bounds, junction continuation and grain recovery. The current implementation adapts these artistic principles and empirical choices onto shared geometry and validates each edit. `BoundaryCurveFitter` uses independent two-variable normal equations for handle lengths; sampled fit checks and 16-sample minimum are engineering choices, not Hausdorff certificates. `SeamGuide` uses a guide length of one quarter of mean-piece square-root area, seven offset states, .85 sampling, .65 normal shift, .42 clearance fraction, .54/.40/.58–3.15 style scales and .02 positive fit floor. Oklab contrast scale .1 and displacement/jump weights .06/.16 are project adaptations. The .28 corner dot-product gate is inherited artistic guidance; none of these values is a published physical or perceptual standard.
- **Cleanup and geometry acceptance:** `PieceCleanup` uses compactness P²/A, exact shared-seam perimeter subtraction, original-source scatter and bounded candidate enumeration. Opacity and Oklab gates both use the empirical value .10 but have different units. The 16 perimeter-probe divisor and 10 trace-spacing multiplier have no established external calibration. `GeometryRefiner.SIMPLIFICATION_LOSS_FRACTION` is .05, an internal empirical relative loss allowance per invocation; the independent non-replenishing proportional budget spends the affected loss without increasing remaining allowance. Fixed-palette refinement accepts nonincreasing constrained loss. These are conservative engineering/representation policies, not calibrated cutting-time or universal visual standards.

### Materials and palette

- `PaletteGenerator`: owner-source `material/PaletteReducer.java` motivates greedy area-weighted palette reduction. The current summed loss `Σ w_i min_m ||μ_i−m||²` follows from weighted variance; greedy candidate evaluation and a single improving-swap sweep are independent work-bounded choices, not a global optimum.
- `MaterialColorMatcher` and `MaterialToPieceAssigner`: nearest eligible swatch minimizes the additive constrained Oklab loss; exact unique product identity determines tie order and assignment. Preserve source opacity for display; it does not measure physical material opacity.
- `MaterialCsvCodec`: legacy `material/MaterialCatalog.java` and its Behr/Minecraft semicolon catalogs establish the optional historical input schema. Canonical four-column encoding and strict record parser are independently implemented. Hexadecimal radix and four byte-field widths are representation choices. No third-party material catalog is included; supply data for which you have permission.
- `SameMaterialMerger`: the eponymous owner-source operation motivates explicit product-equivalent seam removal. Current code uses the namespaced identity, common piece merger and geometry validator with original-source resampling; the equal-swatch loss adds across disjoint regions.

### Persistence, files and fabrication

- **JSON:** [RFC 8259](https://www.rfc-editor.org/rfc/rfc8259) and FasterXML Jackson mapper/parser APIs; schema version 1 and field contracts are project-defined. Version gating and Boolean-getter handling adapt owner-supplied Glitch Lab `RecipeJsonCodec` conventions. Jackson licensing and exact versions are listed in [Third-party notices](#third-party-notices).
- **Editable SVG:** [W3C SVG 2 paths and coordinate system](https://www.w3.org/TR/SVG2/paths.html), Java 21 JAXP Security Guide. Restricted absolute-command grammar, version and allowlist are original implementation choices. Base fingerprints use Java `MessageDigest` SHA-256 (NIST FIPS 180-4); deterministic separators are internal mismatch guards, not authentication.
- **Fabrication:** `FabricationGeometry` uses direct uniform physical scaling and half-gap tile insets; collapsed represented geometry rejects; explicit pieces are nominal only. `diagnoseClearance` uses independently derived centered-stroke erosion approximation through [BasicStroke](https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/BasicStroke.html), Area and Green integration; advisory only. `GroupedCutSheets.java`/`CutTemplateExporter.java` in the owner source motivate grouped actual-size SVG; current deterministic shelf/quarter-turn arrangement is independent. Owner-supplied `TileBlueprints.java` motivates block definitions, maps and legends; row-major numbering is local. SVG/XML syntax uses [SVG 2](https://www.w3.org/TR/SVG2/) and [XML 1.0](https://www.w3.org/TR/xml/), CSV field escaping uses [RFC 4180 §2](https://www.rfc-editor.org/rfc/rfc4180).
- **Fabrication labels:** 10 mm calibration ruler, .15 mm illustrative outline, 3 mm label cap, 4 mm calibration margin, 1/3 label-size fraction, .25/.75 ruler/text fractions, 16 sampling intervals and one em per digit are local presentation choices, not cutting standards. The fallback sampling cap uses twice the Java binary64 significand size. Cutting templates are geometric centerlines, not toolpaths; confirm calibration, actual material and physical fit.

### Video and application layer

- `VideoMosaicProcessor`: first-order exponential representative smoothing independently derived with premultiplied visible Oklab moments and Java `Math.expm1` / `Math.fma`. Strict affected-piece reconstruction improvement, elapsed-second persistence and cooldown, and caller-supplied gain/hysteresis/material/frame limits are project-defined, not literature-calibrated values.
- `VideoSource`, `MosaicApplication`: direct rational/integer scheduling, ceiling for half-open CFR, nearest audio sample and integer movie clocks. One native tick per start and two at end account for separate rounded times. Exact event ordinal/PTS linkage, audio silence on pauses, BGRA transport and odd-size right/bottom encoding padding are interface/application policies. Refer to [FFmpeg](https://ffmpeg.org/ffmpeg.html), [FFprobe](https://ffmpeg.org/ffprobe.html), [filters](https://ffmpeg.org/ffmpeg-filters.html) (scdet, metadata, settb, aresample, apad, atrim) and [formats](https://ffmpeg.org/ffmpeg-formats.html). H.264/AAC and FFV1/PCM are supported format contracts, not imported Java algorithms.
- **Glitch Lab source attribution:** the owner-supplied `GlitchLab-Final-Distribution.zip` (SHA-256 `8f9f9bb082881db71134dfd335de5ba301d8fdce10927aea2f74414c38e4f825`) supplies source precedent for `FFmpegProcess` (virtual-thread/FutureTask combined-output drain, interruption-preserving child termination, five-second grace and seven-day operational timeout ceiling). `MediaSources`, `NativeVideoEncoder`, `ExportLimits`, `OutputWorkspace`, `ComparisonGrid`, `Main`, and `ConsoleInput` inform compatible file ownership, preflight, comparisons and guided menus. MosaicGenerator's recipe-independent scheduling and workspace policies are independently implemented. The bounded stderr prefix/ring transcript, 200 ms failure-only grace, 4096-byte initial/chunk capacity and caller budgets are operational choices. Java NIO canonical paths, no-follow discovery and checked traversal implement project-relative CLI access; no OS sandbox is claimed.

## Distribution rights

The identified benchmark media are licensed according to their source records. Their CC0 dedication does not license MosaicGenerator source, documentation, other catalogs or dependencies. The dependency licenses and notices in `licenses/` must be retained. No new project license is assigned here.
