import * as React from "react";
import { useActions, useHaptics, useProducts, usePurchase, useTranslation } from "superwall/hooks";
import { Button } from "@/components/Button";
import { Compare } from "../components/Compare";
import { PlanCard, type Plan } from "../components/PlanCard";

const TERMS_URL = "https://unlure.app/terms";
const PRIVACY_URL = "https://unlure.app/privacy";

/** Free days of a product, as a number; 0 when the store offers none or has not said. */
function trialDays(days: unknown): number {
  const n = Number(days);
  return Number.isFinite(n) && n > 0 ? n : 0;
}

export default function Index() {
  const { close, restore, openUrl } = useActions();
  const { getProduct } = useProducts();
  const { purchase } = usePurchase();
  const { t } = useTranslation();
  const haptics = useHaptics();

  const [picked, setPicked] = React.useState<Plan>("yearly");
  const [notice, setNotice] = React.useState<string>();

  const yearly = getProduct("yearly");
  const monthly = getProduct("monthly");
  const priced = Boolean(yearly?.variables.price || monthly?.variables.price);
  const chosen = picked === "yearly" ? yearly : monthly;
  const days = trialDays(chosen?.variables.trialPeriodDays);
  const price = chosen?.variables.price;
  const per = picked === "yearly" ? t("plan.perYear") : t("plan.perMonth");

  const pick = (plan: Plan) => {
    haptics.selection();
    setPicked(plan);
  };

  return (
    <main className="page">
      <div className="glow" aria-hidden="true" />
      <h1 className="title">
        {t("title.lead")}
        <em>{t("title.em")}</em>
        {t("title.tail")}
      </h1>

      <Compare />

      <div className="plans" role="radiogroup">
        {priced ? (
          <>
            <PlanCard plan="yearly" product={yearly} picked={picked === "yearly"} first onPick={pick} />
            <PlanCard plan="monthly" product={monthly} picked={picked === "monthly"} first={false} onPick={pick} />
          </>
        ) : (
          <p className="status" role="status">{t("loading")}</p>
        )}
      </div>

      <div className="actions">
        {notice ? (
          <p className="notice" role="status">
            {notice}
          </p>
        ) : null}
        <Button
          variant="primary"
          disabled={!price}
          onClick={async () => {
            haptics.light();
            setNotice(undefined);
            // Never a loading state: the Play sheet is the feedback and the SDK owns it.
            const result = await purchase(picked);
            if (result.status === "completed") haptics.success(); // the SDK dismisses the paywall
            else if (result.status === "failed") setNotice(t("purchase.failed"));
          }}
        >
          {days > 0 ? t("cta.trial", { days }) : t("cta.plain")}
        </Button>
        {price ? (
          <p className="fine">{days > 0 ? t("terms.trial", { days, price, per }) : t("terms.now", { price, per })}</p>
        ) : null}
        <button
          type="button"
          className="free"
          onClick={() => {
            haptics.light();
            close();
          }}
        >
          {t("free")}
        </button>
        <nav className="links">
          <button
            type="button"
            className="link"
            onClick={async () => {
              haptics.light();
              setNotice(undefined);
              const result = await restore();
              if (result.status === "restored") haptics.success();
              setNotice(result.status === "restored" ? t("restore.restored") : t("restore.failed"));
            }}
          >
            {t("links.restore")}
          </button>
          <button type="button" className="link" onClick={() => { haptics.light(); openUrl(TERMS_URL); }}>
            {t("links.terms")}
          </button>
          <button type="button" className="link" onClick={() => { haptics.light(); openUrl(PRIVACY_URL); }}>
            {t("links.privacy")}
          </button>
        </nav>
      </div>
    </main>
  );
}
