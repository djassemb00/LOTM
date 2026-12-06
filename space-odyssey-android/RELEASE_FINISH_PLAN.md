# خطة الوصول إلى نهاية واضحة / Release finish plan

## ماذا انتهى، وما الذي لم ينتهِ؟

- اكتمل **تصنيف** سجل `ISSUES_1000.md` حتى البند1000؛ ليس إصلاح كل بنوده.
- توجد إصلاحات واختبارات JVM وفحوص مصدر وتقارير تغطية وبناء CI فعلية.
- نُفذت اختبارات Android فعلية على محاكيَي API29/35؛ لا اعتماد أجهزة فعلية أو صور مرجعية أو أداء/تشغيل ساعات أو قبول شامل.
- نجاح البناء لا يغلق مراجعات الخصوصية وحقوق الأصول وسياسات المتجر أو التوقيع النهائي.
- الأرقام الأصلية عن حجم الملفات وأعداد الاختبارات في السجل تاريخية، وليست جرداً لحظياً.

**الجواب العملي عن «كم بقي؟»: 12 مسار إغلاق منظماً أدناه: نواةR02 أُنجزت علىمحاكيين، و11مساراًمازالمفتوحاً.**
هذا عدد مسارات العمل المتبقية في هذه الخطة، لا عدد الأخطاء ولا عدد الجلسات أو الأيام،
ولا يعني أن كل مسار يبدأ من الصفر. لا توجد نسبة إنجاز موثوقة للمشروع كله بعد.
هذه حصيلة بوابات الإصدار المعروفة، وليست تدقيقاً جديداً شاملاً لكل أسطر البنود1000.

## نطاق النهاية المعتمد للتخطيط

اختار المستخدم: **APK لاختبار محدود، جمهور عام غير موجّه للأطفال، وكل الميزات الظاهرة
هدفٌ للدعم**. لا موافقة على اختزال الإصدار إلى نواة محلية أو استبعاد ميزة ظاهرة بصمت.
التفاصيل ومصفوفة القبول: [RELEASE_SCOPE_AND_ACCEPTANCE.md](RELEASE_SCOPE_AND_ACCEPTANCE.md).
هذا اعتماد هدف النطاق، لا شهادة جاهزية أو موافقة حقوق/متجر. R01 جارٍ: الأجهزة الفعلية
وتعداد كل الأفعال والتبويبات لا تزال تحتاج استكمالًا؛ خدمات الشبكة/التصدير غير المنفذة
حواجز معلنة، ولا يُنشأ backend أو رفع بيانات تلقائيًا من هذا القرار.

## المسارات وشروط الإغلاق

كل صف **مفتوح** باستثناءنواةR02المحدودةبالمحاكيين؛ ترتيبP0/P1 أولويةمقترحةلااعتمادإصدار.

| ID | الأولوية والمسار | الموجود الآن | شرط الإغلاق القابل للتحقق |
|---|---|---|---|
| R01 | P0 — نطاق المنتج والقبول | قرارات القناة/الجمهور/هدف كل الظاهر معتمدة؛ مصفوفة أولية16عائلة و20تصريححوار، ليست جردميزاتكامل | تحديد الجمهور وقناة التوزيع والأجهزة والميزات المدعومة/غير المتاحة؛ مسار UI ونتيجة متوقعة لكل ميزة مدعومة؛ مراجعة README والادعاءات داخل التطبيق مقابل التنفيذ |
| R02 | P0 — أساس اختبارات Android | **مُنجز كنواةمحاكٍ:** 3اختباراتناجحةعلىAPI29و35 فيCI47484407413؛ انظرANDROID_FOUNDATION_STATUS.md | androidTest قابل للبناء والتشغيل على محاكي/جهاز محدد، مع نتائج فعلية مؤرشفة ودخان تشغيل/إيقاف/استئناف، لا مجرد تجميعAPKاختبار |
| R03 | P0 — استمرارية الحفظ | رفض حمولة/إصدار/غلاف تالف، حدود ضغط، حقن فشل الكتابة/القراءة | اختبارات Android لفشلcommit وprocess death والاستعادة؛ عقد واضح لفشل منتصفdeserialize والكتابة الجزئية؛ fixtures تاريخية ممثلة إن وُعد بتوافقها؛ لا فقد تقدم في مسارات القبول |
| R04 | P0 — الموافقة والحذف والاحتفاظ | opt-in محلي افتراضيoff؛ تشخيص مخفض وحدود احتفاظ محددة | تحقق جهاز لأول تشغيل وإعادة تشغيل وفشل كتابة الموافقة؛ تدفق حذف محلي مؤكد يشمل التقدم والخانات والتفضيلات، مع كشف الفشل وحدود النسخ الخارجية؛ سياسة احتفاظ متسقة مع الواجهة |
| R05 | P0 — حدود الإصدار والمدخلات | اختباراتRelease لأدواتdebug وEngineLog؛ عقدManifestمصدر وحدود نص مختارة | فحص merged manifest وLogcat لإصدار غيرdebuggable؛ Intent/device tests؛ جرد الحقول المتبقية ومخاطر الحفظ؛ توثيق أن checksum ليس مصادقة وأن الحفظ قابل للتعديل |
| R06 | P0 — الخصوصية القانونية وحقوق التوزيع | دليل تقني وجرد أصول/اعتماديات مع فجوات معلنة | مراجع بشري مسؤول يراجع سياسة الخصوصية والجمهور/Data safety إن كان متجراً، ونصوص التراخيص والمنشأ والإشعارات، خصوصاًCC-BY وNASA/JAXA؛ لا إغلاق منCIفقط |
| R07 | P1 — إدخال ووصولية وعربية | سياساتRTL/تباين وأرقام وtrackerلمس مختبرة جزئياً | MotionEventفعلي، إلغاء/focus-loss وتعددأصابع، TalkBack ولوحةمفاتيح، العربية/الإنجليزية وfontScale/RTL/tablet عبر مسارات القبول، مع مراجعة لغوية بشرية وحدود معلنة |
| R08 | P1 — الرسم والأصول على جهاز | shader/GLB/source tests لا صور مشهد | مشاهد وكاميرات ثابتة، كشف شاشة سوداء ومقارنةصور بعتبات موثقة، دورة فقدGLcontext/إعادةإنشاء، ومصفوفةGPU/دقة مع نتائج لا countersداخلية |
| R09 | P1 — الأداء والتشغيل الطويل | قياسات جزئية فيruntime؛ لاmacrobenchmark/soak مثبت | تحديد ميزانية بدء/إطارات/ذاكرة ومدةsoak قبل القياس؛ تنفيذ فعلي بوقت monotonic وwarmup وعينات وحرارة/موارد على أجهزة مستهدفة؛ تحليل نتائج لا محاكاة ساعات فورية |
| R10 | P1 — التغطية والعقود السلوكية | تقاريرJUnit وJaCoCoDebug وفحص صحة XML | نتيجةأساس محفوظة للنطاق نفسه وسياسة regression مراجعة، مع فحص تغير المقام والاستبعادات؛ مصفوفة عقود الأنظمة عاليةالخطر، لا اعتبار نسبةالأسطر قبولميزات |
| R11 | P1 — الاقتصاد والتوليد والمخاطر البنيوية | حدود تبرع/أسهم وعينةتوليد؛ محرك كبير وعداداتInt باقية | اختبارات أوسع للأموال/الحمولة/العدادات وP&Lوالمدخلاتالمستوردة؛ حملبذور reproducible؛ مراجعة الأقفال/دورةالحياة ومساراتالقبول للانهيار/الجمود؛ تحديد ما يؤجل من إعادةالهيكلة مع سبب |
| R12 | P0 قبل التوزيع — حزمةالإصدار والتسليم | unsignedReleaseبـlint وDebugAPK؛ تقاريرداخلية لا تثبتتوقيعاً | حزمةإصدار مناسبة للقناة وموقعة بالمفتاح المعتمد دون كشفه، تحقق تثبيت/ترقية/حفظ وإشعاراتتراخيص؛ أرشفةSHAوالتقارير والقيود؛ إقرار قبول من المسؤول عن الإصدار |

## المراجع التي تحدد التفاصيل، لا قوائم إضافية منفصلة

- [سجل البنود](ISSUES_1000.md): مصدر التاريخ والتصنيف؛ الصفوف أعلاه تجمعه ولا تلغيه.
- [بوابات QA](QA_RELEASE_REVIEW.md): R02/R03/R07–R11 واختبارات الجهاز والقبول.
- [بوابات الأمن والخصوصية](SECURITY_RELEASE_REVIEW.md): R03–R06 وحدود الادعاءات.
- [مراجعة الأطراف الثالثة](THIRD_PARTY_REVIEW.md): R06 وإشعاراتR12.
- [أوامر ونطاق الاختبارات](TESTING.md): الأدلة الموجودة وقيودJVM/Debug.
- [إرشادات البيانات للمستخدم](SECURITY_AND_DATA.md): ما يجب أن يتوافق معهR04/R05.
- [العمارة والقيود](ARCHITECTURE.md): الديون البنيوية وحدود كل دفعة.
- [سياسة الترجمة](LOCALIZATION_POLICY.md) و[إعدادات اللغة](LANGUAGE_SETTINGS.md): R07.

لا تجمع أعداد البنود من هذه الملفات لاستخراج نسبة؛ فيها تداخل، وتصنيفات لا تعادل
حجم الجهد. وألوان عناوين الأقسام ليست شهادة بإغلاق بوابات الإصدار.

## طريقة التنفيذ من الآن

1. **استكمالR01**: القناة/الجمهور وهدف كل الميزات الظاهرة معتمدة؛ أكمل تفصيل القبول والأجهزة والفجوات، ولا تخلط سجل1000بند بالميزات.
2. **R02 أُنجز كنواةمحاكٍ**: أُنشئ أساس androidTest صغير واختبارتخزين/موافقة
   وشُغلت معه دورةحياةالنشاطعلىAPI29و35. التاليهوR03/R04باستخدامهذاالأساس؛ لاادعاءاعتمادGPU.
3. استخدام هذاالأساس لإثباتR03/R04/R05، وبالتوازي جمع أدلةR06 البشرية.
4. تنفيذR07–R11 وفق مساراتR01 والأجهزة المختارة، ثمR12 علىحزمةالإصدارنفسها.

### حد العمل على #990

أُنجزت دفعات JVM كثيرة للفشل والضغط والأغلفة. **لا نواصل تحسينcodec بلاحد** باعتباره
طريق إغلاق البند. معيار الدفعة التالية: جهاز/تخزين فعلي أو فشل محدد قابل لإعادةالإنتاج.
لا يُغلق#990 من دون دليلR03، ولا تعني هذه الوقفة أن deserialization أصبحمعاملةذرية.
يمكن إصلاح عيب حرج جديد عند اكتشافه، مع اختبار وحدود، دون تغيير أولويات الخطة بصمت.

## سجل الإغلاق المطلوب لكل مسار

- ID والحالة: مفتوح / جارٍ / ينتظر دليل خارجي / مغلق.
- SHA الدقيق ونسخةالحزمة والأوامر وبيئةSDK/JDK أوالجهاز/OS/GPU عندالحاجة.
- المتوقع،النتيجةالملاحظة،التقاريروالصورالمطلوبة بعدإزالةالبياناتالحساسة.
- حالاتالفشل والبواقي، ومَن راجع قرارالإغلاق؛ لا اسممراجع مختلق أوcheckbox بلا دليل.
- إذااختيرتأجيلميزة: توثيققرارالنطاق فيR01، وتحديثUIوالوثائق والاختبارات ذاتالصلة.

**خط النهاية:** لا حاجب حرج مفتوح ضمنالنطاقالمثبت، وإغلاقالمساراتالمنطبقة بأدلة
للإصدارالمحدد، أو قراراستثناءصريح ومراجع لا يمس سلامةالبيانات/حقوقالتوزيع. الوثيقة
نفسها لا تمنح تلكالموافقة ولا تفوّض نشرAPK أو توقيعه أو إعادةترخيص الأصول.

## English summary

The 1000-item ledger is classified, not fully repaired. This plan consolidates remaining
release gates into12 workstreams (the limited R02 emulator foundation is established;11 remain open), not12 bugs/days/sessions or a completion percentage.
Start by fixing release scope, then establish actual Android instrumentation and use it
for save/privacy/input evidence. Stop treating incremental JVM codec fixes as sufficient
to close device-save failure testing. Rendering, performance/soak, behavioral/coverage
regression, accessibility/localization, legal/license evidence and signed release acceptance
remain separate gates. All gate closures require reproducible evidence for an exact build;
no release approval or human sign-off is asserted here.

### تقدمR03/R04 — دليلجزئيبعدنواةR02

CI47486372563 عند9fb40b6 ناجح: ستةاختباراتAndroidلكلمنAPI29و35، معJVM/build.
أُضيفتجربةفسادحمولةSharedPreferencesمعcacheسابقورفضها، ثمإعادةالحمولةالصحيحة؛
ومصفوفةاحتفاظ/أنواعحقولcrash؛ وعزلمسحتشخيصاتالأعطالعنبايتاتخانةالحفظوقابليةتحميلها.
راجعANDROID_FOUNDATION_STATUS.mdللحدود. لااختبارprocess-deathأوفشلcommitفعلي،
ولاإثباتUIالموافقةأوحذفجنائي/شامل؛ R03وR04مفتوحان، ولاينقصعددالمساراتالمتبقيةبهذهالدفعة.

### R03/R04: process-boundary evidence update

CI47492170845 at e65dece passed the ordered three-process protocol on API29/35:
slot1 credits and diagnostics opt-in survive a forced stop; after disabling diagnostics,
another new process observes opt-out and still loads the saved credits. Six regular
foundation methods per API and JVM/build also passed. The phase method is skipped only
in the unordered suite and explicitly executed in all three host-controlled phases.
See ANDROID_FOUNDATION_STATUS.md for protocol, artifacts, initial harness failures and
limits. This is after completed commits, not a kill mid-write/power-loss/full-disk test;
R03/R04 remain partial and no additional workstream is closed.

### R03: main-save missing-primary recovery evidence

CI47498776556 at41e34a0 passed nine regular Android methods per API29/API35,
the three-process slot/consent protocol and JVM/build. Fixed an early return that
ignored a valid staged main save when the primary preference key was absent.
Android tests also cover corrupt-primary recovery, valid-primary precedence, and
malformed stage/both-copy rejection preserving sentinel credits and stored evidence.
See ANDROID_FOUNDATION_STATUS.md for exact scope. Synthetic persisted layouts are not
actual interrupted-write/full-disk tests; no whole-world rollback or main-save
process-death durability is claimed. R03/#990 remain partial, R04 remains open and
no additional workstream is closed. Next: controlled failure/order/counter evidence.

### R03 controlled write-failure evidence (still partial)

CI47500050758 at00b1ee4 passed13 regular Android methods per API29/35, plus the
three-process protocol and JVM/build. Four new pre-delegate fault-injection cases cover
false/throw at staging/promotion: no promotion after failed staging, one attempt/failure,
no success/time advance, previous-primary load and successful retry. See
ANDROID_FOUNDATION_STATUS.md for exact protocol and Android commit-memory caveat.
This is not actual disk failure or rollback after a partially applied commit; R03/#990
remain partial, and the number of open workstreams is unchanged.

### R04 privacy-dialog evidence extension

CI47502474001 at792d54b passed15 regular Android methods per API29/35 plus the
three-process protocol and JVM/build. English/Arabic production privacy dialogs now
have direct Android button-action tests for close/no-change, enable, disable/clear,
disclosure labels and preserved sentinel credits. The dialog is bound to an isolated
engine and callback spy, not the Activity's actual engine/save callback. Initial
queued-button test synchronization failure is documented, not hidden. Details:
ANDROID_FOUNDATION_STATUS.md. No touch/TalkBack/layout/whole-menu acceptance or full
data erasure is claimed; R04/R07 remain open and workstream counts are unchanged.

### CURRENT R04/R07 blocker — real menu journey fails

CI47506085248 at8d7d07a: JVM/build passes, API29/API35 instrumentation fails the
new real-menu journey after recreation (no focused dialog root). No17-case success or
current process-protocol success is claimed. The two new tests remain active, with the
XML minimum17. Pause-menu scrolling and privacy-dialog width were adjusted following
Espresso reachability failures; they are not complete layout acceptance. Historical
15-case green CI47502474001 remains valid only for its tested SHA. Exact runs, observed
errors and next bounded window/focus investigation: ANDROID_FOUNDATION_STATUS.md.
R04/R07 remain open, no workstream-count change.

### Current menu diagnostic result (not green)

CI47519838220 at e38aa2a: JVM/build passes; API29/35 instrumentation still fails.
A direct post-recreate snapshot identified ImmersiveModeConfirmation owning focus.
The emulator runner now records/validates that OS tutorial as already confirmed; this
excludes first-use tutorial interaction, not app focus/click assertions. Subsequent
API35 focus is on MainActivity but Espresso reports AppNotIdleException; API29 also
reports a coordinate-click failure. No complete journey fix,17-case pass or new closure
is claimed. Complete evidence/limits/next steps: ANDROID_FOUNDATION_STATUS.md.

### UIAutomator input cross-check remains blocked

CI47533977668 at c234022 passes JVM/build but fails Android API29/35. The same
bilingual real-menu methods now use actual UIAutomator OS gestures with active-window,
visible-target and resulting-state checks, not global Espresso idle waits. Initialization
was fixed, but rejected taps/absent privacy dialog remain. No17-case success or gate
closure is claimed; this is evidence against an Espresso-only explanation. Exact runs,
harness waiting semantics and next input-delivery tracing: ANDROID_FOUNDATION_STATUS.md.

### Current real-menu result — both emulator APIs green

CI47541755810 atc1b02c2 passed17 regular Android methods per API29/API35, the
three-process slot/consent protocol and JVM/coverage/build. This supersedes earlier
current-blocker notes for this tested SHA. Real input, real Activity engine/save callback,
consent/clear, Back, recreation and saved-credit checks are retained. Tests explicitly
wait for input-window readiness and completed dialog dismissal; they do not replace
OS input with performClick. Graphics now uses direct SwiftShader, and the OS immersive
tutorial is pre-confirmed. Details and historical failures: ANDROID_FOUNDATION_STATUS.md.
One green run is not repeatability, physical-device, full deletion, first-use tutorial,
TalkBack, screenshot/layout or performance acceptance. R04/R07 remain partial/open;
no additional release workstream is closed.

### Bounded repeatability evidence and deletion inventory

CI47546434619 at ee9a7e4 passed API29/35:17 regular methods per API, two extra
mandatory bilingual menu rounds (same APKs/boot, new processes, no failure retries),
three-process persistence and JVM/build. Each menu method therefore ran successfully
three times per API in this workflow, not a statistical stability certification.
Details: ANDROID_FOUNDATION_STATUS.md. DATA_DELETION_INVENTORY.md documents opt-out,
main progress, slots, session diagnostics and OS backups/logs; it does not implement
or certify delete-all. Privacy commit-failure handling, physical/device/accessibility
and release/legal gates remain open; no additional workstream closes.

### R04 privacy commit failure — implemented, bounded Android evidence

CI47550266405 at55e98b6 passed22 regular Android methods per API29/35, two extra
mandatory bilingual menu rounds, process persistence and JVM/build. Consent/clear APIs
return failures; runtime gates stay off for the session after a failed change, even if
preferences changed; opt-out still attempts deletion. Dialog warns of unconfirmed
storage/deletion and restart limits. Five controlled fault cases pass; actual disk
failure, durable rollback, fatal-handler races and the injected-failure Toast UI path
remain unproven. See ANDROID_FOUNDATION_STATUS.md and DATA_DELETION_INVENTORY.md.
R04 stays partial; no additional release workstream closes.

### R01 تفصيل أفعال الواجهة — جرد لا نجاحميزات

RELEASE_ACTION_ACCEPTANCE.md يضيف13عقدقبولأوليًا لـUI16 و9مجموعات فجوات مصدرية
فيUI14/UI15؛ release_action_inventory.jsonيجرد99+67استدعاءactثابتًا، ولا يدّعي
تغطيةالأزرارالديناميكية أو قبولها. الهدف المعتمد كل الظاهر لم يتغير، وR01غيرمغلق.
الأولوية التالية ادعاءالتوقيع/فحصالتحديث ثم تأكيد لعبةجديدة وكشففشلها؛ لاbackendتلقائي.

### Release action claim correction (not implementation)

At b58ca97, packagingReport/signRelease/checkForUpdates no longer fabricate package
counts/sizes, mutate signing/update metadata or echo untrusted aliases/versions as
verification. They explicitly report unavailable; the performance footer no longer
promises every action is measured/live. Five new JVM methods assert this contract,
including legacy metadata and Arabic. Historical flags stay serialized for compatibility,
not verification. All-visible feature target remains blocked on actual functionality.
CI47560332637: JVM/build and API35 including repeats/process protocol passed; API29
failed with no testcase failure annotation obtained, root cause not established. Do not
claim full green. RELEASE_ACTION_ACCEPTANCE.md records the updated gaps; no workstream
closes. Next bounded step is destructive New Game confirmation and failure reporting.

### New Game confirmation and error handling — bounded evidence

CI47581305268 at9501748 passed27 regular Android methods per API29/35, extra
mandatory privacy rounds, process protocol and JVM/build. Destructive reset now has
confirmation/exclusion text; clearPrefs returns success and failed clear prevents
MainActivity reset; save failure is surfaced, not declared successful. Five new methods
cover clear fault injection/isolation and bilingual dialog callback paths. Not a real
HUD-to-world-reset journey, whole-world reset proof or atomic rollback. Details:
ANDROID_FOUNDATION_STATUS.md and RELEASE_ACTION_ACCEPTANCE.md. No new workstream closes.

### Real New Game menu journey and current repeat failure

Atab95af1 the regular Android minimum is29, with two new OS-input Arabic/English
Activity-backed New Game cancel/confirm/persistence/old-slot tests. CI47586477267
passed API29 end-to-end and JVM/build; API35 reached then failed mandatory extra privacy
repetition. Not fully green, no new closure. Historical27-method full-green result stays
scoped to9501748. ANDROID_FOUNDATION_STATUS.md records exact evidence and limits, including
direct callback menu entry, selected credit/slot assertions and the unproven orientation
observation. Next preserve complete repeat failure headers before tuning input readiness.

### Current mandatory-repeat investigation (not green)

CI47633752614 at75dbc40 passed API29 and JVM/build; API35 passed baseline/round1,
then failed mandatory round2 Arabic Back/menu dismissal. Native target-window focus
readiness replaces unreliable accessibility active-window identity, with package/bounds/
input/result assertions preserved. Failure headers and landscape samples are now
retained; rotation is not established as the cause. Next trace Back delivery and native
window disappearance versus accessibility cache before cleanup. No retries/timeouts/
skips were added. ANDROID_FOUNDATION_STATUS.md records exact runs; no new closure.

### Back observation batch b5f1f54

CI47645744154: both API29/API35 jobs passed29-method baseline, two mandatory privacy
rounds and process protocol; JVM/build failed before test reports, cause unavailable
from annotation and full-log fetch EOF. Overall NOT green. Native-root detach/Back
injection/accessibility diagnostics are observation only, not a production fix or proven
root cause. Preserve repeats; inspect Gradle cause block and any future failed Back
snapshot. See current ANDROID_FOUNDATION_STATUS.md; no new acceptance closure.

### Full-green follow-up at182c9ce

CI https://github.com/djassemb00/LOTM/actions/runs/47647267608 passed JVM/build and
API29/API35, each with29 regular methods, two mandatory extra bilingual privacy rounds
and the process protocol. No automatic failure retries/skips. New Game menu journeys
now have a full-green baseline; native Back diagnostics remain observational, not an
established fix for earlier intermittent failures. No physical-device/whole-reset/atomic
acceptance or new release gate closure. Resume UI14/UI15 visible-action acceptance next,
retaining diagnostic/repeat checks instead of further expanding the save/input loop.
