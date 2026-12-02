# اللغة واتجاه الواجهة / Language and layout direction

## العربية

- في أول تشغيل دون إعدادات محمّلة، تُختار العربية إن كانت اللغة الأساسية للجهاز عربية، وإلا تُستخدم الإنجليزية. اللغات الأخرى غير مدعومة حالياً.
- افتح قائمة اللعبة/الإيقاف المؤقت، ثم اضغط «تغيير اللغة: العربية ⇄ English». يتبدل الاختيار ويعاد بناء القائمة المفتوحة ويُطلب حفظ الإعدادات.
- الاختيار المحفوظ داخل اللعبة يتقدم على لغة الجهاز عند التشغيل التالي. تدوير الشاشة لا يغيّر اللغة المختارة.
- لا يوجد حالياً خيار مستقل «اتباع لغة النظام». يمكنك التبديل يدوياً من القائمة نفسها.
- العربية تستخدم اتجاه RTL في الحوارات التي تضبطه. هذا ليس ضماناً لصحة جميع المشاهد أو الخريطة أو الأرقام والوحدات. اختبارات الأجهزة وTalkBack والمراجعة اللغوية البشرية ما زالت مطلوبة.
- إذا تعذر تحميل الحفظ، يُستخدم اختيار لغة الجهاز الافتراضي؛ لا تُعد هذه استعادة ناجحة للاختيار السابق.

## English

- On startup without loaded settings, an Arabic primary device language selects Arabic; all other device languages fall back to English. No third language is supported.
- Open the game/pause menu, then select “Language: English ⇄ العربية”. The choice toggles, the open menu rebuilds, and saving settings is requested.
- A saved in-game choice wins over the device language on the next launch. Rotating the screen does not change the selected language.
- There is no separate “follow system language” preference. Change language manually using the same menu.
- Arabic dialog direction is set where implemented. This does not certify every scene, map, numeric/unit run or layout as correct. Device, TalkBack and human linguistic reviews remain outstanding.
- If saved settings cannot be loaded, device-language fallback applies; the previous choice has not been successfully recovered.

## وصول محدود إلى HUD / Limited HUD access

عندما يكون تركيز لوحة المفاتيح على HUD: M للقائمة، G للخريطة، N للملاحة، Q للمهام. تتوفر الأوامر نفسها كإجراءات مسماة على عقدة HUD لقارئ الشاشة، مع وصف نصي للحالة عند طلبه. هذا لا يوفر وصفاً كاملاً للمشهد أو تحكماً كاملاً بالطيران، ولم يُعتمد باختبار جهاز بعد.

When keyboard focus is on the HUD: M opens the menu, G the map, N navigation, Q missions.
The same commands are labeled screen-reader actions on the HUD root, with an on-demand
status summary. This is not a complete scene description or full flight control, and
real-device screen-reader acceptance is still pending.

## حجم النص / Text size

من شاشة استوديو الواجهة، استخدم زيادة/خفض حجم النص. حوارات OverlayDialogs الأصلية تطبق إعداد الحجم وتباعد السطور مع حجم خط النظام؛ لا ينطبق ذلك على كل نص مرسوم داخل المشهد. لم يُعتمد عدم القص في أكبر الإعدادات باختبار جهاز بعد.

Use the text-size increase/decrease controls in the UI Studio. Native OverlayDialogs
content applies that preset and line spacing in addition to system font size; this does
not cover all canvas/scene text. Largest-size clipping and focus reachability still need
device validation.

## الأرقام والوحدات / Numbers and units

مسافة سجل الاستكشاف ونسب الحالة في الوصف الوصولي العربي تستخدم أرقاماً عربية صريحة. تبقى وحدة ly لاتينية، ويُعزل العدد مع الوحدة اتجاهياً في النص العربي. لم يُحوّل كل تنسيق رقمي في اللعبة؛ بعض الحقول القديمة ما زالت تستخدم تنسيقاً مختلفاً. قراءة قارئ الشاشة والعرض على الأجهزة قيد التحقق.

Codex distance and Arabic accessible status percentages use explicit Arabic digits.
The ly unit remains Latin, and Arabic numeric/unit runs use bidi isolates. Legacy fields
elsewhere have not all been migrated. Device rendering and screen-reader pronunciation
remain unverified.
