# 0015 — Offline handwriting recognition and model downloads

- **Date** 2026-11-29
- **Status** Accepted for M2-T13. Desktop evaluations are complete. Engine selection remains open.

## Decision

- Support modern German and English handwriting first. Recognition runs entirely on-device, including conversion
  to text and background indexing of saved strokes. The owner approved an optional model download for these
  languages when the user explicitly requests it in Settings. Show the download size before the request. Repeat
  the request for a replacement model and keep the installed model usable offline. Handwriting, derived text,
  device identifiers and usage metrics stay out of model download requests.
- Keep ML Kit Digital Ink out of BetterNotes under the no-telemetry rule in `AGENTS.md`. Google says the SDK
  reports diagnostics and usage analytics, including configured recognition languages. Its published Android
  integration and model manager APIs describe model controls. They provide no documented metrics opt-out.
  [ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure),
  [Android integration](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android),
  [Model manager API](https://developers.google.com/android/reference/com/google/mlkit/common/model/RemoteModelManager)
- Evaluate self-contained inference on rasterized lines from saved strokes. Start with PaddlePaddle's PP-OCRv6
  Tiny and Small recognition exports. Compare recognition on both languages before choosing a model or runtime.
  Keep the evaluation separate from editor drawing and production indexing.
  [PP-OCRv6 language coverage](https://github.com/PaddlePaddle/PaddleOCR/blob/main/docs/version3.x/pipeline_usage/OCR.en.md),
  [Tiny model card](https://huggingface.co/PaddlePaddle/PP-OCRv6_tiny_rec_onnx)
- Prefer a runtime build with telemetry disabled at compile time. An ONNX Runtime Android build with only the
  needed operators and `--no_telemetry` is one candidate. Verify the release APK size, offline operation, and
  effect on the pen and editor on the reference tablet before production integration.
  [ONNX Runtime custom builds](https://onnxruntime.ai/docs/build/custom.html),
  [ONNX Runtime telemetry configuration](https://github.com/microsoft/onnxruntime/blob/main/docs/Privacy.md#disabling-telemetry)

## Size and quality evidence

- The existing arm64 release APK is 11.69 MB against the 25 MB target. Google estimates around 20 MB of installed
  model data per language for Digital Ink, so German (`de`) and English (`en`) would use roughly 40 MB of model
  storage. The published `digital-ink-recognition:19.0.0` AAR includes a 6.89 MB uncompressed arm64 native library
  and a 2.02 MB `classes.jar`. These are archive entry sizes. A release APK delta with dependencies and R8 was
  outside the evaluation because the SDK conflicts with the telemetry rule.
  [Model download requirements](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android#managing-model-downloads),
  [Language IDs](https://developers.google.com/ml-kit/vision/digital-ink-recognition/base-models)
- PP-OCRv6 Tiny is 4.46 MB and Small is 21.2 MB as published ONNX weights. The authors report 39.3% and 61.1%
  recognition accuracy for Tiny and Small on their English handwriting benchmark. These results are from the
  publisher's dataset. Compare character error and expected search hits on representative saved notebook strokes
  in both languages, including German umlauts and ß. Tiny is worth testing for size. Small gives a quality
  comparison and would need separate model delivery at its published size.
  [Tiny weights](https://huggingface.co/PaddlePaddle/PP-OCRv6_tiny_rec_onnx/tree/main),
  [Small weights](https://huggingface.co/PaddlePaddle/PP-OCRv6_small_rec_onnx/tree/main),
  [Recognition benchmark](https://arxiv.org/html/2606.13108v1#S3.T6)
- MyScript's native recognition uses a per-device online activation and device-based licensing. These requirements
  conflict with the local-first and free distribution requirements. Android's handwriting input API accepts live
  stylus input for a compatible keyboard and provides no API to replay saved notebook strokes for indexing.
  [MyScript on-device licensing](https://developer.myscript.com/support/on-device/on-device-license-management/),
  [Android handwriting input](https://developer.android.com/develop/ui/views/touch-and-input/stylus-input/custom-text-editors)

## Consequences

- M2-T13a and M2-T13c cover local proofs using existing stroke data and public evaluation samples. M2-T13d
  checks the strongest candidates on purpose-written notebook pages. M2-T13b covers Android packaging,
  model installation, and on-device verification. M2-T14 and M2-T16 use the measured recognizer after that
  evaluation. Scanned PDF OCR gets its own engine evaluation.

## M2-T13a results (2026-12-01)

Production integration stays on hold. Small outperformed Tiny in each sample set. It recovered 29 of 72 expected
search prefixes on lines composed of German tablet strokes and 70 of 162 on the English photos. Those rates are
too low for reliable handwriting search. Tiny was smaller and faster on the desktop and missed more terms.

| Sample | Lines | Tiny character error | Small character error | Tiny search prefixes | Small search prefixes |
| --- | ---: | ---: | ---: | ---: | ---: |
| German scans | 54 | 22.2% | 12.6% | 89/193 | 133/193 |
| German tablet words combined into lines | 24 | 33.2% | 22.3% | 22/72 | 29/72 |
| English photo crops | 45 | 43.4% | 36.0% | 50/162 | 70/162 |
| English synthetic stroke lines | 13 | 10.4% | 8.4% | 34/45 | 38/45 |

- Weights plus YAML occupy 4,518,210 bytes for Tiny and 21,309,957 bytes for Small. Median CPU inference plus
  decoding ranged from 2.4 to 9.2 ms for Tiny and 11.2 to 47.2 ms for Small across the four sets on a Ryzen 7
  9800X3D. A printed German and English calibration line decoded correctly on both models. See the
  [evaluation instructions](../../tools/handwriting/README.md) for sources, model hashes and scoring.
- The dataset sample is small. Only two human writers contributed the German tablet trajectories. English
  synthetic strokes are a pipeline check. The English photo results contain capture and cropping noise. The next
  evaluation needs genuine English pen samples and a handwriting-specific recognizer, starting with the
  German DE·HTR v2 release. Establish a separate baseline for English on the same fixtures before choosing an
  Android candidate. [DE·HTR v2 model card](https://huggingface.co/naeyn/de-htr-web-v2)

## M2-T13c results (2026-12-01)

The two handwriting specialists improved German stylus recall from 29 to 40 of 72 expected prefixes. Paddle
Small led on genuine English stylus data with 53 of 74. The best results still miss 32 German and 21 English
prefixes. Keep engine selection open and evaluate recall and false hits on purpose-written BetterNotes pages
before packaging a candidate.

| Sample | Lines | Paddle Tiny | Paddle Small | DE·HTR v2 | Inria HTR |
| --- | ---: | ---: | ---: | ---: | ---: |
| German scans | 54 | 22.2%, 89/193 | 12.6%, 133/193 | 1.4%, 189/193 | 199.5%, 30/193 |
| German tablet words combined into lines | 24 | 33.2%, 22/72 | 22.3%, 29/72 | 17.1%, 40/72 | 13.9%, 40/72 |
| English BRUSH stylus lines | 24 | 17.1%, 39/74 | 7.6%, 53/74 | — | 13.6%, 47/74 |
| English photo crops | 45 | 43.4%, 50/162 | 36.0%, 70/162 | — | 35.5%, 83/162 |
| English synthetic stroke lines | 13 | 10.4%, 34/45 | 8.4%, 38/45 | — | 9.9%, 35/45 |

- Cells show character error rate and recovered search prefixes. The English BRUSH set uses one genuine
  drawing per writer, with 13 distinct prompts across 24 writers. The German strokes still come from two
  writers and contain estimated pen lifts. The scans and photo crops include capture and segmentation noise.
  [BRUSH by Kotani, Tellex and Tompkin](https://github.com/brownvc/decoupled-style-descriptors#brush-dataset)
- DE·HTR v2 uses 10,397,727 bytes of model and configuration files. Inria uses 12,985,390 bytes. On German
  stylus lines the single-threaded desktop median was about 39 ms for Inria, around 14 ms for Paddle Small,
  and over 400 ms for DE·HTR v2. These timings exclude rasterization and do not estimate tablet latency.
  [DE·HTR v2 model card](https://huggingface.co/naeyn/de-htr-web-v2),
  [Inria source model](https://zenodo.org/records/21788405),
  [Inria ONNX conversion](https://huggingface.co/Magn1mf/pp-ocrv6-small-htr-onnx)
- DE·HTR v2 lists FH Südwestfalen scans among its training sources, so the German scan results cannot establish
  held-out performance. Inria inserted enough extra characters on these crops to push its error rate over 100%.
  The tablet trajectories are the German comparison for engine selection.
  [Evaluation instructions](../../tools/handwriting/README.md)
