import { definePaywall } from "superwall/config";

/**
 * Unlure Plus, design A: the native paywall's design A (UnrotPaywall.kt › DesignA), rebuilt so
 * Superwall can show it beside the native one. Yearly first, monthly second (plan pair "ym").
 * The gift after "Continue with Free" stays native: it is not a purchase.
 */
export default definePaywall({
  name: "Plus A",
  platforms: ["android"],
  background: { light: "#09090a", dark: "#09090a" },
  products: {
    yearly: "unrot_plus:yearly:sw-auto",
    monthly: "unrot_plus:monthly:sw-auto",
  },
});
