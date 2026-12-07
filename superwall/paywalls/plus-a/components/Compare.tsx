import { useTranslation } from "superwall/hooks";

function Tick({ label }: { label: string }) {
  return (
    <svg className="tick" viewBox="0 0 14 14" width="14" height="14" role="img" aria-label={label}>
      <path d="M3 7.4 5.8 10 11 4" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

/** Free against Plus, four rows, as the native design A draws it. */
export function Compare() {
  const { t } = useTranslation();
  const yes = t("compare.yes");
  return (
    <table className="compare stone">
      <thead>
        <tr>
          <th scope="col"><span className="sr">{t("compare.free")} / {t("compare.plus")}</span></th>
          <th scope="col" className="col">{t("compare.free")}</th>
          <th scope="col" className="col col--plus">{t("compare.plus")}</th>
        </tr>
      </thead>
      <tbody>
        <tr>
          <th scope="row">{t("compare.adult")}</th>
          <td className="col"><Tick label={yes} /></td>
          <td className="col col--plus"><Tick label={yes} /></td>
        </tr>
        <tr>
          <th scope="row">{t("compare.help")}</th>
          <td className="col"><Tick label={yes} /></td>
          <td className="col col--plus"><Tick label={yes} /></td>
        </tr>
        <tr className="strong">
          <th scope="row">{t("compare.rules")}</th>
          <td className="col col--dim">{t("compare.rulesFree")}</td>
          <td className="col col--plus">{t("compare.rulesPlus")}</td>
        </tr>
        <tr className="strong">
          <th scope="row">{t("compare.coming")}</th>
          <td className="col col--dim"><span aria-label={t("compare.no")}>–</span></td>
          <td className="col col--plus col--small">{t("compare.comingPlus")}</td>
        </tr>
      </tbody>
    </table>
  );
}
