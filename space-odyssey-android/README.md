# رحلة الفضاء: الأفق اللانهائي — Space Odyssey 3D (Android)

لعبة أندرويد ثلاثية الأبعاد (3D) وعالم مفتوح بأبعاد فلكية حقيقية 1:1 وحجم مجرة حلزونية كاملة (100,000 سنة ضوئية — نحو 100 مليار نجم مولّدة إجرائياً)، مبنية بلغة **Kotlin** ومحرك رسوميات مخصص بـ **OpenGL ES 3.0**.

A native Android 3D open-world outer-space game built with **Kotlin** and a custom **OpenGL ES 3.0** dual-pass floating-origin engine featuring **1:1 real astronomical scales** and a **100,000 light-year spiral Milky Way galaxy**.

---

## ✨ الأبعاد الفلكية الحقيقية والمجرة | Real Astronomical Scale & Full Galaxy

- **أبعاد فلكية حقيقية 1:1 (`Double` / 64-bit SI Meters)**:
  - **1 AU = 149,597,870,700 متر** (`Vec3d` بدقة 64-بت لمنع أي اهتزاز Floating-Point عند مئات المليارات من الكيلومترات).
  - نصف قطر الشمس الحقيقي **696,340 كم**، الأرض (**Terra Nova**) **6,371 كم** عند `1.00 AU`، والعملاق الغازي (**Aurelia**) **69,911 كم** عند `5.20 AU`.
  - محطات فضائية ضخمة بعرض `3.6 كم`، وبوابات قفز `3.2 كم`، وكويكبات حقيقية (`85 م` إلى `295 م`)، ومقاتلات فضائية بأبعاد حقيقية.
- **مجرة كاملة بقطر 100,000 سنة ضوئية (`ProceduralGalaxy`)**:
  - خريطة تفاعلية لمجرة درب التبانة ذات 4 أذرع حلزونية ونواة مجرية كثيفة (~100 مليار نجم موزعة على قطاعات `10 ly`).
  - اضغط على أي مكان في المجرة لمسح النجوم المجاورة والقفز الفائق إليها، بالإضافة إلى الأنظمة القصصية الخمسة (*Solis Prime*, *Vega Frontier*, *Nebula X-9*, *Crimson Void*, *Aether Core*).
- **محرك الطيران فوق الضوئي (`FSD / Supercruise`)**:
  - يتسارع إلى أضعاف سرعة الضوء (`60c` إلى `280c+`) لعبور المسافات الفلكية (`AU`) بين الكواكب في ثوانٍ، ويتباطأ تلقائياً وبانسيابية كلما اقتربت من آبار الجاذبية الكوكبية!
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
