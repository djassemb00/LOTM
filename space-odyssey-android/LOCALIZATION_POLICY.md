# سياسة الترجمة والمصطلحات / Localization policy

هذه سياسة تحرير أولية، لا شهادة مراجعة عربية أصلية أو إثبات توحيد كل النصوص.
This is an initial editorial policy, not native-speaker approval or proof of full adoption.

| Concept | Preferred Arabic | Boundary |
|---|---|---|
| Wing | سرب | Small local flight group; not Squadron |
| Squadron | كتيبة | Larger organization; do not substitute سرب |
| Fleet carrier | حاملة أسطول | حاملة may be used after full label when context is unambiguous |
| Supercruise | سرعة ضوئية | Existing UI term; does not claim physical accuracy |
| Shield | درع | Use consistently for the shield gauge |
| Hull | هيكل | Distinguish from shield |
| Local simulation | محاكاة محلية | Must remain explicit for prototype network features |

## Embedded Latin terms / المصطلحات اللاتينية

- Retain proper names, identifiers and established unit symbols (e.g. ly, AU) when intentional.
- Explain a new acronym in surrounding Arabic on first use; CQC is not a translation by itself.
- Do not mass-replace names or glossary terms without checking context. Existing enums and
  embedded literals have not been migrated to a centralized key catalog.
- Display-only numeric/unit runs should use the scoped NumericText policy where adopted.
  Never insert bidi formatting into save keys, protocol values or simulation calculations.
- Arabic punctuation should be reviewed in prose (، ؛ ؟); ASCII punctuation is legitimate
  in code, identifiers and examples. There is no automatic project-wide punctuation pass.

## Acceptance / الاعتماد

Before release, review Arabic and English in context on narrow landscape screens, RTL and
largest system fonts. Check clipping, units, faction names, terminology and screen-reader
pronunciation. Record reviewer, build and findings; do not infer human review from CI.
`audit_localization.py` checks only the limited literal-pair scope it prints. External
translation updates, third languages and strings.xml migration are not implemented by
this document. Language choice instructions are in LANGUAGE_SETTINGS.md.
