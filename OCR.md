# Local OCR
The editor's OCR is available in a saved document's selection toolbar: press and hold a document, choose Lainnya, then Ekstrak teks. Pick Indonesia, English, or both and run extraction. The model is downloaded on first use (about 6.7 MB for both languages and core). The recognized text is indexed locally in IndexedDB, and can be copied or downloaded as searchable PDF.

Only the saved rendered page image is passed to Tesseract, so permanent redactions are respected. No OCR API, account or image/text upload is involved. Models and worker scripts are fetched only from Markvacy's own origin. Markvacy uses an explicit service-worker cache restricted to the five pinned OCR runtime/model files and Tesseract caches language datasets; subsequent OCR works without a network connection with the loaded app and available cache. WebView/browser cache eviction or a new browser may require downloading models again. On locked documents OCR is disabled and cached recognition is removed on encryption. Revision mismatches remove text from search until re-extracted. PDF invisible text represents recognized text on the saved image and can contain recognition mistakes; review before sharing.

## Deployment
Run from repository root:
```
python3 scripts/fetch-ocr-assets.py
# Then run node scripts/deploy.mjs with your existing deployment environment.
```
This stages the 5 runtime and 3 license files in `vendor/ocr`, using versions and SHA-256 checks in `ocr-assets.json`. Serve the listed paths via same-origin KV static loader as binary base64 chunks, with MIME types specified in the manifest. The WASM core is embedded in the JS artifact (the separate .wasm file is not needed). Keep the OCR asset routes cacheable. Do NOT set Content-Encoding: gzip on the *.traineddata.gz response; Tesseract decompresses language files itself. No remote runtime CDN access or relaxed connect-src is necessary. The model files themselves are licensed under Apache-2.0; notices are included.

## Regression
```
CHROMIUM_PATH=/path/to/chrome-headless-shell node tests/ocr-local.mjs
```
Runs the entry flow (long press → select action dock → Lainnya → OCR), actual bilingual OCR against synthetic text, PDF extraction with pdftotext, content search, lock/revision checks and an explicitly offline repeat run. Asserts only same-origin GET requests and blob reads occur. Requires local assets from fetch script and Poppler's pdftotext. This is a browser test, not physical Android installation.
