/**
 * The jar on Unrot's closed page. Behind cracked glass the plant holds still;
 * once a breath has sealed the crack with gold (unrot/blocked.js says so with
 * the "unrot-sealed" event) it wakes again. Loaded by unrot/blocked.page only,
 * so the Hisn build, which shares blocked.js, never needs unrot/alive.js.
 */
import { alive, joy, mood } from "./alive.js";

alive();
mood("hurt");
document.addEventListener("unrot-sealed", () => { mood(""); joy(); });
