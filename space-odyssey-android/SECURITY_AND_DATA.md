# الحفظ والمشاركة والتشخيصات / Saves, sharing and diagnostics

## العربية

- هذه النسخة محلية؛ ميزات السرب والسحابة ولوحات الصدارة محاكاة وليست خدمات متصلة.
- ملفات الحفظ ليست مشفرة. SHA-256 وCRC32 فحوص اتساق غير سرية، وليسا توقيع مصادقة؛ من يستطيع تعديل الملف يمكنه إعادة حسابهما. لا تعتمد عليهما لإثبات نزاهة نتيجة أو حماية بيانات حساسة. يقبل المحمل أيضاً تنسيق الحفظ القديم غير المغلف.
- لا تشارك حفظاً أو سجلاً يحتوي اسماً أو معلومات لا تريد كشفها. لا تضع كلمات مرور أو رموز دخول في أسماء الطيارين أو أسباب الأعطال.
- مشاركة العلامات عبر الأجهزة وتصدير سجلات الأعطال غير منفذين حالياً. لا توجد بوابة نشر أو خدمة تحميل حزم مهيأة.
- من قائمة الإيقاف افتح «الخصوصية والتشخيصات المحلية». التشخيصات معطلة افتراضياً. التفعيل يحفظ فئة آخر عطل وتوقيته محلياً لمدة 14 يوماً، مع التطهير عند التشغيل/القراءة. سجل المحرك يحتفظ بأسباب محلية جلسية بحد 20 إدخالاً، ولا يُكتب في حفظ التقدم؛ يُمسح عند تحميل حفظ أو انتهاء العملية، دون مؤقت احتفاظ زمني. في Release لا يكتب EngineLog دون الموافقة، ومعها يكتب علامات خطأ/تحذير ثابتة فقط؛ Debug قد يحتوي تفاصيل تطوير.
- التعطيل يحذف سجلات التشخيص الحالية ويطلب حفظ الحالة. لا يحذف التقدم أو الخانات/النسخ القديمة أو نسخ Android أو سجلات النظام. يمكن إدارة بيانات التطبيق من إعدادات Android؛ لا ندعي أن ذلك يمحو نسخاً خارج الجهاز أو خدمات النظام.
- النسخ الاحتياطي في Android يسمح بملفي حفظ محددين وفق قواعد التطبيق. لا يضمن ذلك استعادة سليمة على كل جهاز؛ التفضيل المحلي للموافقة ليس ضمن قائمة النسخ المسموحة.
- هذه إرشادات تقنية، لا اعتماد قانوني للخصوصية أو سياسات Google Play أو ملاءمة للأطفال. مراجعة المتجر والتراخيص والمراجعة الأمنية الشاملة ما زالت مطلوبة.

## English

- This build is local; wing, cloud and leaderboard features are prototypes, not connected services.
- Saves are not encrypted. SHA-256 and CRC32 are public, unkeyed consistency checks, not authentication signatures. An editor can recompute them. They do not prove competitive integrity or protect sensitive data. Legacy unenveloped save JSON is also accepted.
- Do not share saves/logs containing information you would not disclose. Never put passwords or access tokens in callsigns or crash reasons.
- Cross-device bookmark sharing and crash-log export are unavailable. No portal publishing or asset-download backend is configured.
- Pause menu → Privacy & local diagnostics controls optional local storage, off by default. The latest fatal category/time expires after 14 days, purged at launch/read. Engine diagnostic reasons are session-local, capped at 20, excluded from progress saves and cleared on progress load/process loss; there is no timed expiry. Release EngineLog is off without consent and emits only fixed warning/error markers with consent; debug builds may contain development details.
- Disabling clears current diagnostic records and requests save persistence. It does not erase progress, prior slots/backups, Android backups or system logs. Android app-data settings can manage local application data, not necessarily copies outside the device or OS services.
- Android backup rules allow two named save preference files. They do not guarantee recovery on every device; local diagnostic consent is outside the allowlist.
- This is technical guidance, not privacy/legal, Google Play or child-safety certification. Store, licensing and broader security review remain outstanding.

## أحداث محلية / Local events

- قائمة الأحداث وتفضيلاتها محلية، وليست إشعارات Android أو خدمة push. لا تؤكد خانة delivered تسليم نظام تشغيل؛ لا يوجد مجدول لإرسال ما فات في الساعات الهادئة.
- Event-list preferences and entries are local, not Android notifications or a push service. No OS delivery is acknowledged and no quiet-hours replay scheduler is implemented. Do not rely on these events for off-app alerts.

## حدود أسباب التشخيص / Diagnostic reason bounds

كل سبب محرك محدود إلى256 نقطة ترميز لكل لغة؛ استبدال المحارف الضابطة ليس تنقيحاً للأسماء أو الأسرار. لا حزمة تصدير؛ حقل الحجم القديم صفر بمعنى غير مقاس، لا قياس حجم ذاكرة.

Each engine reason is capped at 256 Unicode code points per language. Control-character
replacement does not redact names or secrets. No export bundle exists; the legacy size
field is zero as an unmeasured placeholder, not an actual memory-size measurement.

## جرد نطاق الحذف / Deletion scope inventory

راجع [DATA_DELETION_INVENTORY.md](DATA_DELETION_INVENTORY.md) للفصل بين تعطيل
التشخيصات ولعبة جديدة وملفات التقدم والخانات ونسخ Android. لا يوجد ادعاء حذف شامل.
See the inventory for current store/operation boundaries and remaining evidence gaps;
this is not forensic-erasure or legal approval.

## فشل حفظ الموافقة / Consent storage failure

إذا تعذر تأكيد حفظ الموافقة أو مسح السجل، تظهر رسالة وتبقى بوابة التشخيصات معطلة لهذه
الجلسة. قد تبقى الموافقة القديمة على القرص؛ تحقق من الإعداد بعد إعادة التشغيل. لا يعني
التنبيه نجاح الحذف أو التراجع عن كتابة جزئية.

If consent storage or record deletion cannot be confirmed, the dialog warns and runtime
diagnostics stay off for this session. Old persisted consent may return after restart;
check the setting again. This is not proof of successful erasure or partial-write rollback.
