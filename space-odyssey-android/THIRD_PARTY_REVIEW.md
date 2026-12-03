# Third-party review ledger — not distribution clearance

## الحالة / Status

هذا جرد تقني جزئي، وليس اعتماداً قانونياً أو إثباتاً لحقوق إعادة التوزيع.
وجود اسم ترخيص في ملف الاعتمادات لا يغني عن التحقق من المصدر الأصلي وشروطه.

The repository root LICENSE is MIT for project contributions; it does not relicense
third-party libraries, models, embedded textures, trademarks, or other upstream works.
Do not treat a successful build or this document as Google Play/license approval.

## Declared Android build dependencies

These versions are taken from Gradle source, not a complete transitive license list:

| Scope | Coordinate / tool | Declared version |
|---|---|---|
| Runtime | androidx.core:core-ktx | 1.13.1 |
| Runtime | androidx.appcompat:appcompat | 1.7.0 |
| Runtime/compiler support | Kotlin Android plugin (may add stdlib) | 2.0.20 |
| Build only | com.android.application | 8.5.2 |
| CI build tool | Gradle | 8.7 |
| Unit tests only | junit:junit | 4.13.2 |
| Unit tests only | org.json:json | 20240303 |

CI attaches `SpaceOdyssey3D-provenance-review`: the Gradle releaseRuntimeClasspath
report, asset SHA-256/size inventory, this ledger and the model credits. The dependency
report records resolved versions for that build, not license texts, an SBOM, vulnerability
scanning, dependency locking or proof of all packaged code. Hashes identify bytes only.
Artifacts have finite GitHub retention; archive the exact distribution's evidence separately.

## Shipped models

`app/src/main/assets/models/CREDITS.md` maps all 54 current GLBs to recorded source,
author and claimed license. Automated tests reject missing/stale/duplicate filename rows;
they do not verify the identity or legal accuracy of those rows.

Before claiming distribution clearance:

- Pin exact upstream paths/revisions and preserve the original license/notice texts.
- Verify each derivative GLB and embedded image against that source and document edits.
- Review `wreck_satellite.glb`'s recorded CC-BY 3.0 claim: establish the original author,
  original work URL, license URL, required credit and modification notice. A mirror name
  alone is insufficient; do not assume the existing table satisfies attribution.
- Individually verify NASA/STScI/JAXA entries and third-party material restrictions;
  public-domain labels are not a blanket waiver for logos, endorsement or all content.
- Collect notices for resolved runtime/transitive libraries and determine what must ship
  inside the APK / in an accessible credits screen. This pass adds no legal-notices UI.
- Review launcher art, shaders, generated audio and other non-GLB assets/code separately.

Until these are resolved, #975 remains partial with explicit release-review debt.
