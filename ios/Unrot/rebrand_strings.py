#!/usr/bin/env python3
"""Rename Hisn to Unrot in the built app's Localizable.strings (Unrot edition only).

The shared Shield, Setup and More screens were written for Hisn. Unrot reuses them,
so after Xcode copies the string tables into UnrotMobile.app this rewrites the
values (never the keys) with Unrot's name in English and Arabic. The source files
stay Hisn's, so the Hisn build and its tests are unchanged.
"""
import argparse
import json
import pathlib
import subprocess

NAMES = {"Hisn": "Unlure", "حصن": "أنلور"}

# Unlure's plain words for the shared rule editor (app v2): the Hisn edition keeps its own.
OVERRIDES = {
    "en": {
        "apps.budget": "One daily limit for these apps",
        "apps.budgetScope": "The apps you chose share one daily limit. When it is used up, they stay closed until tomorrow.",
        "apps.pause": "A breath before they open",
        "apps.editor.how": "How should Unlure hold them?",
        "apps.editor.scope": "Unlure reads these settings back from your iPhone. Turning off Screen Time access removes every rule.",
        "apps.editor.dailyMinutes.suffix": "One limit, shared by the apps you chose.",
        "apps.mode.budget.detail": "Some minutes a day, then closed until tomorrow.",
        "apps.registered": "Saved. iPhone now keeps this rule.",
        "apps.failed": "The rule could not be saved. Choose at least one app and allow Screen Time, then try again.",
        "apps.health.budgetRegistered": "Your daily limit is saved",
        "apps.health.pauseConfigured": "Your breath-first rule is saved",
        "apps.health.quietHoursRegistered": "Your quiet hours are saved",
        "apps.health.alwaysConfigured": "Your always-closed rule is saved",
        "apps.windowScope": "The apps you chose close during these hours on the days you picked. A window that runs past midnight counts for the day it starts.",
        "apps.consentBody": "The apps you chose may not open when the rule says so. Keep the apps you need open. You can change the rule here, except while the lock is on.",
    },
    "ar": {
        "apps.budget": "حدّ يومي واحد لهذه التطبيقات",
        "apps.budgetScope": "تتشارك التطبيقات التي اخترتها حدًّا يوميًا واحدًا. عندما ينتهي تبقى مغلقة حتى الغد.",
        "apps.pause": "نَفَس قبل أن تُفتح",
        "apps.editor.how": "كيف يمسكها أنلور؟",
        "apps.editor.scope": "يقرأ أنلور هذه الإعدادات من جهازك. إيقاف إذن مدة استخدام الجهاز يزيل كل قاعدة.",
        "apps.editor.dailyMinutes.suffix": "حدّ واحد تتشاركه التطبيقات التي اخترتها.",
        "apps.mode.budget.detail": "دقائق قليلة كل يوم، ثم تُغلق حتى الغد.",
        "apps.registered": "حُفظت. يحتفظ الجهاز الآن بهذه القاعدة.",
        "apps.failed": "تعذّر حفظ القاعدة. اختر تطبيقًا واحدًا على الأقل واسمح بمدة استخدام الجهاز، ثم حاول مرة أخرى.",
        "apps.health.budgetRegistered": "حُفظ حدّك اليومي",
        "apps.health.pauseConfigured": "حُفظت قاعدة النَّفَس أولًا",
        "apps.health.quietHoursRegistered": "حُفظت ساعاتك الهادئة",
        "apps.health.alwaysConfigured": "حُفظت قاعدة الإغلاق الدائم",
        "apps.windowScope": "تُغلق التطبيقات التي اخترتها في هذه الساعات في الأيام التي حددتها. الفترة التي تتجاوز منتصف الليل تُحسب ليوم بدايتها.",
        "apps.consentBody": "قد لا تُفتح التطبيقات التي اخترتها حين تقول القاعدة ذلك. أبقِ التطبيقات التي تحتاجها مفتوحة. يمكنك تغيير القاعدة هنا، إلا والقفل قائم.",
    },
}


def rebrand(path: pathlib.Path) -> int:
    raw = subprocess.run(["plutil", "-convert", "json", "-o", "-", str(path)],
                         check=True, capture_output=True).stdout
    table = json.loads(raw)
    changed = 0
    for key, value in OVERRIDES.get(path.parent.stem, {}).items():
        if key in table and table[key] != value:
            table[key] = value
            changed += 1
    for key, value in table.items():
        new = value
        for old, name in NAMES.items():
            new = new.replace(old, name)
        if new != value:
            table[key] = new
            changed += 1
    if changed:
        subprocess.run(["plutil", "-convert", "binary1", "-o", str(path), "-"],
                       input=json.dumps(table, ensure_ascii=False).encode(), check=True)
    return changed


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bundle", required=True, help="The built app's resources folder")
    args = parser.parse_args()
    tables = sorted(pathlib.Path(args.bundle).glob("*.lproj/Localizable.strings"))
    if not tables:
        raise SystemExit("no Localizable.strings in the built app")
    for table in tables:
        print(f"{table.parent.name}: {rebrand(table)} values renamed")


if __name__ == "__main__":
    main()
