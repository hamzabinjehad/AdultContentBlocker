import { useProducts, useTranslation } from "superwall/hooks";

type Product = ReturnType<ReturnType<typeof useProducts>["getProduct"]>;

export type Plan = "yearly" | "monthly";

/**
 * One plan: radio, name, a badge on the plan picked first when it has a trial, the small line
 * (yearly: its price a month; monthly: its trial), and the billed price largest on the right.
 */
export function PlanCard({ plan, product, picked, first, onPick }: {
  plan: Plan;
  product: Product;
  picked: boolean;
  first: boolean;
  onPick: (plan: Plan) => void;
}) {
  const { t } = useTranslation();
  const v = product?.variables;
  if (!v?.price) return null;
  const n = Number(v.trialPeriodDays);
  const days = Number.isFinite(n) && n > 0 ? n : 0;
  const sub = plan === "yearly"
    ? (v.monthlyPrice ? t("plan.aMonth", { price: v.monthlyPrice }) : null)
    : (days > 0 ? t("plan.daysFree", { days }) : null);
  const badge = days > 0 && first ? t("plan.daysFreeBadge", { days }) : null;
  return (
    <button
      type="button"
      role="radio"
      aria-checked={picked}
      className="plan stone"
      data-picked={picked ? "" : undefined}
      onClick={() => onPick(plan)}
    >
      <span className="plan-lit" aria-hidden="true" />
      <span className="radio" aria-hidden="true" />
      <span className="plan-text">
        <span className="plan-name">
          {plan === "yearly" ? t("plan.yearly") : t("plan.monthly")}
          {badge ? <span className="badge">{badge}</span> : null}
        </span>
        {sub ? <span className="plan-sub">{sub}</span> : null}
      </span>
      <span className="plan-price">
        <span className="price">{v.price}</span>
        <span className="per">{plan === "yearly" ? t("plan.perYear") : t("plan.perMonth")}</span>
      </span>
    </button>
  );
}
