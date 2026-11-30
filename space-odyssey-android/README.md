# رحلة الفضاء: الأفق اللانهائي — Space Odyssey 3D (Android)

لعبة أندرويد ثلاثية الأبعاد (3D) وعالم مفتوح بأبعاد فلكية حقيقية 1:1 وحجم مجرة حلزونية كاملة (100,000 سنة ضوئية — نحو 100 مليار نجم مولّدة إجرائياً)، مبنية بلغة **Kotlin** ومحرك رسوميات مخصص بـ **OpenGL ES 3.0**.

A native Android 3D open-world outer-space game built with **Kotlin** and a custom **OpenGL ES 3.0** dual-pass floating-origin engine featuring **1:1 real astronomical scales** and a **100,000 light-year spiral Milky Way galaxy**.

---

## ✨ الأبعاد الفلكية الحقيقية والمجرة | Real Astronomical Scale & Full Galaxy

- **23 نموذجاً ثلاثي الأبعاد حقيقياً جاهزاً من الإنترنت (`.glb` / glTF 2.0)**:
  - استبدال المجسمات البرمجية بمحرك تحميل **glTF 2.0 Binary (`GlbParser` + `ModelGpuMesh`)** نقي بلغة Kotlin مع دعم النسيج المُضمّن والألوان واللمعان:
    - **6 سفن قابلة للقيادة والشراء (`Vanguard` / `Dispatcher` / `Titan` / `Challenger` / `Phantom` / `Zenith`)** + **3 فئات لسفن القراصنة والزعماء (`Executioner` / `Scout` / `Insurgent Boss`)** + **الرفيق الآلي (`Wingman Drone`)**: نماذج **CC0 1.0** من حزم **Quaternius Ultimate Spaceships & Space Kit**.
    - **3 تصاميم للمحطات الفضائية**: **محطة الفضاء الدولية الحقيقية (`ISS`)** من **NASA 3D Resources**، ومستودع **KayKit Cargo Depot**، وقاعدة **Quaternius Biodome Outpost**.
    - **4 مجسمات لحطام إشارات الاستغاثة**: القمر الصناعي **`NASA TDRS`**، وقمر الاتصالات **`Relay Satellite`**، ومركبة الهبوط **`KayKit Lander`**، وشحنة **`KayKit Cargo`**.
    - **3 كويكبات حقيقية من ناسا وجاكسا**: **`NASA 1999 RQ36 (Bennu)`**، و**`NASA 433 Eros`**، و**`JAXA/NASA 25143 Itokawa`**.
    - **بوابات القفز، الصواريخ الموجهة (`missile.glb`)، وصناديق الغنائم (`loot_crate.glb`)**: نماذج **CC0 1.0** من **Kenney Space Kit** و **Quaternius**.
- **أبعاد فلكية حقيقية 1:1 (`Double` / 64-bit SI Meters)**:
  - **1 AU = 149,597,870,700 متر** (`Vec3d` بدقة 64-بت لمنع أي اهتزاز Floating-Point عند مئات المليارات من الكيلومترات).
  - نصف قطر الشمس الحقيقي **696,340 كم**، الأرض (**Terra Nova**) **6,371 كم** عند `1.00 AU` مع قمرها الحقيقي **Luna (`1,737 كم` على مدار `384,400 كم`)**، والعملاق الغازي (**Aurelia**) **69,911 كم** عند `5.20 AU` مع أقماره.
  - محطات فضائية ضخمة بعرض `3.6 كم`، وبوابات قفز `3.2 كم`، وكويكبات حقيقية (`85 م` إلى `295 م`)، وسفن مرافقة وحطام استغاثة قابل للإنقاذ.
- **مجرة كاملة بقطر 100,000 سنة ضوئية (`ProceduralGalaxy`)**:
  - خريطة تفاعلية لمجرة درب التبانة ذات 4 أذرع حلزونية ونواة مجرية كثيفة (~100 مليار نجم موزعة على قطاعات `10 ly`).
  - **ثقب أسود فائق الكتلة (`Sagittarius A*`)** في مركز المجرة `(0, 0, 0) ly` بقرص تراكم متوهج، بالإضافة إلى **نجوم نابضة (`Pulsars`)** وأنظمة **ثنائية النجوم (`Binary Stars`)** مولدة إجرائياً.
- **أنظمة قيادة وقتال متقدمة**:
  - **محرك السرعة فوق الضوئية (`FSD / Supercruise`)** مع **طيار آلي (`AUTO`)** يتوجه نحو الهدف المحدد تلقائياً.
  - **موزّع الطاقة التكتيكي (`PWR: BAL / SYS / ENG / WEP`)** لتوجيه الطاقة للدروع أو المحركات أو الأسلحة.
  - **حرارة السفينة وتجميع الوقود الشمسي (`Solar Fuel Scoop`)**: اقترب من أي نجم لإعادة تعبئة وقود القفز من الهيدروجين الشمسي!
  - **رفيق قتالي آلي (`Wingman Drone`)** يرافقك في التشكيل ويقاتل القراصنة، و**سجل استكشاف مجري (`Galactic Codex`)**.
- **تصيير ثلاثي الأبعاد مزدوج الممر (Dual-Pass Camera-Relative Renderer)**:
  - ممر فلكي بعيد بقياس لوغاريتمي يحافظ على الأحجام الزاوية الحقيقية للنجوم والكواكب العملاقة عبر عشرات الوحدات الفلكية.
  - ممر محلي قريب بدقة مترية 1:1 حول السفينة والمحطات والكويكبات والقتال.

---

## 🎮 عناصر التحكم | Controls

| العنصر / Action | التحكم / Input |
|---|---|
| الحركة الجانبية والأمامية / Thrust & Strafe | عصا التحكم اليسرى / Left Virtual Joystick |
| السرعة الثابتة / Cruise Throttle | شريط السرعة على اليسار / Left Throttle Bar |
| توجيه المركبة / Pitch & Yaw | السحب بالأصبع في منتصف/يمين الشاشة (أو الجيروسكوب) / Drag anywhere (or Gyro) |
| محرك السرعة الضوئية / Supercruise (`FSD`) | زر **سرعة ضوئية / SUPERCRUISE** |
| ملاحة الكواكب / System Navigation | زر **الكواكب / NAV** لاختيار كوكب أو محطة وتثبيتها |
| خريطة المجرة الكاملة / 100k ly Milky Way | زر **المجرة / GALAXY** (اضغط أي قطاع للمسح والقفز) |
| إطلاق الليزر والصاروخ / Laser & Missile | أزرار **ليزر / LASER** و**صاروخ / MISSILE** |
| التعدين ومسح الكواكب / Mine & Scan | زر **تعدين/مسح / MINE/SCAN** (ضغط مطوّل) |
| الرسو والقفز الفائق / Dock & Warp | الزر السياقي أسفل المنتصف عند الاقتراب من المحطة/البوابة |

---

## 🛠️ التحقق والبناء | Verification & APK Build

```bash
python3 space-odyssey-android/scripts/verify_project.py
cd space-odyssey-android && gradle testDebugUnitTest assembleDebug
```

يتم بناء ملف `SpaceOdyssey3D.apk` تلقائياً ونشره عبر GitHub Actions على وسْم الإصدار `space-odyssey-latest`.
