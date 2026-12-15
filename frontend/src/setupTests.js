import "@testing-library/jest-dom";
import { TextDecoder, TextEncoder } from "util";

// jsdom (CRA's Jest 27) lacks these; react-router 7 and lib/token.js use them.
if (!global.TextEncoder) global.TextEncoder = TextEncoder;
if (!global.TextDecoder) global.TextDecoder = TextDecoder;
