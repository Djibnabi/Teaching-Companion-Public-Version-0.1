// PDF.js (Mozilla) for the preview and for printing: loaded as a module, made available to the page as window.pdfjsLib.
import * as pdfjsLib from '../../node_modules/pdfjs-dist/build/pdf.min.mjs';
const here = p => new URL('../../node_modules/pdfjs-dist/' + p, import.meta.url).href;
pdfjsLib.GlobalWorkerOptions.workerSrc = here('build/pdf.worker.min.mjs');
// what some PDFs need: fonts that are not inside the file, Asian characters, scanned (JPEG 2000) pictures and colour profiles
window.pdfOpts = { cMapUrl: here('cmaps/'), cMapPacked: true, standardFontDataUrl: here('standard_fonts/'), wasmUrl: here('wasm/'), iccUrl: here('iccs/'), isEvalSupported: false };
window.pdfjsLib = pdfjsLib;
