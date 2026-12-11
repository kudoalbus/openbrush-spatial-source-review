# PICO contest application

The Android application source comes from the PICO 1.11-dev contest baseline `01be732`. Android and the PICO Spatial SDK are Gradle dependencies. The public Android module includes the studio, editable drawings, viewer and Book Nook gallery. The earlier portable source review and its tests remain under `pico/`. The project's Apache-2.0 license and the attribution in [NOTICE](../NOTICE) apply to the source as described in the [asset inventory](ASSETS.md).

## Artwork in the public build

| Resource | Public build |
| --- | --- |
| Palette, book, basic brushes | Original procedural meshes using the app's hand-menu coordinates. The picker, tabs, stroke history and tool selection use the same application logic. |
| Brush thumbnails | Original name cards arranged in the existing catalog order. |
| Texture slots | Original procedural texture fallbacks. External images supplied in the imported model folder take precedence. Some brushes look different from the author's full test APK. |
| Depth-only hulls | The public build uses the renderer's visible hull fallback. The proprietary shader bundle is excluded. |
| Example and launcher | A generated three-strand TILT example and a two-color vector brush icon. |

The new public runtime artwork is provided for building, installing and evaluating this project. It is listed separately from source-code licensing. PICO SDK binaries, upstream brush paintings, original brush atlases, SDK demonstration models, signing credentials and development-machine paths are excluded. No private repository or credentials are needed for this build.
